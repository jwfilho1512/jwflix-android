@file:OptIn(UnstableApi::class)

package com.jwflix.mobile.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.jwflix.mobile.Session
import com.jwflix.mobile.data.EpgEntry
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.Progress
import com.jwflix.mobile.data.xtream.HttpError
import com.jwflix.mobile.data.xtream.XtreamUrls
import com.jwflix.mobile.friendlyError
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Uma faixa de áudio ou legenda que dá para escolher. */
class TrackOption(val label: String, val selected: Boolean, val apply: () -> Unit)

/** Liga a fila ao ExoPlayer e guarda o estado que a tela do player desenha. */
@Stable
class PlayerController(
    private val session: Session,
    val player: ExoPlayer,
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit,
) : Player.Listener {
    var items: List<Playable> by mutableStateOf(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var positionMs by mutableLongStateOf(0)
        private set
    var bufferedMs by mutableLongStateOf(0)
        private set
    var durationMs by mutableLongStateOf(0)
        private set
    var videoSize by mutableStateOf(VideoSize.UNKNOWN)
        private set
    var audio: List<TrackOption> by mutableStateOf(emptyList())
        private set
    var subtitles: List<TrackOption> by mutableStateOf(emptyList())
        private set
    var guide: List<EpgEntry> by mutableStateOf(emptyList())
        private set

    /** Segundos até o próximo episódio começar sozinho, ou null fora do fim de um episódio. */
    var countdown by mutableStateOf<Int?>(null)
        private set

    private var sources: List<String> = emptyList()
    private var source = 0
    private var round = 0
    private var readySince = 0L
    private var registered = false
    private var opening: Job? = null
    private var ending: Job? = null

    val current: Playable? get() = items.getOrNull(index)
    val isLive: Boolean get() = current?.title?.kind == Kind.LIVE
    val hasNext: Boolean get() = items.size > 1 && (isLive || index < items.lastIndex)
    val hasPrevious: Boolean get() = items.size > 1 && (isLive || index > 0)

    init {
        player.addListener(this)
        scope.launch {
            var tick = 0
            while (isActive) {
                delay(500)
                refreshPosition()
                if (++tick % 10 == 0) saveProgress()
                // Tocando direto há um tempo: as tentativas voltam a valer para uma queda futura.
                if (playing && System.currentTimeMillis() - readySince > 20_000) round = 0
            }
        }
    }

    fun load(queue: PlayQueue) {
        saveProgress()
        items = queue.items
        open(queue.index)
    }

    fun open(target: Int) {
        if (items.isEmpty()) return
        saveProgress()
        index = target.mod(items.size)
        cancelCountdown()
        error = null
        buffering = true
        positionMs = 0
        durationMs = 0
        guide = emptyList()
        registered = false
        round = 0
        source = 0
        opening?.cancel()
        player.stop()
        opening = scope.launch {
            val item = current ?: return@launch
            sources = sourcesFor(item)
            start(resume = true)
            if (isLive) loadGuide(item)
        }
    }

    fun next() {
        if (hasNext) open(index + 1)
    }

    fun previous() {
        if (hasPrevious) open(index - 1)
    }

    fun togglePlay() {
        if (error != null) {
            retry()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            // Canal pausado volta para o que está no ar, e não para onde a imagem congelou.
            if (isLive) player.seekToDefaultPosition()
            player.play()
        }
    }

    fun retry() {
        error = null
        buffering = true
        round = 0
        source = 0
        opening?.cancel()
        opening = scope.launch { start(resume = true) }
    }

    fun seekTo(ms: Long) {
        val end = durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = ms.coerceIn(0, end)
        positionMs = target
        player.seekTo(target)
    }

    fun seekBy(ms: Long) {
        if (!isLive) seekTo(player.currentPosition + ms)
    }

    fun cancelCountdown() {
        ending?.cancel()
        countdown = null
    }

    fun saveProgress() {
        val item = current ?: return
        if (isLive || !registered) return
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0) return
        session.library.progress(item.key, Progress(player.currentPosition.coerceIn(0, duration), duration))
    }

    fun release() {
        saveProgress()
        player.removeListener(this)
        player.release()
    }

    // ---------- Abertura ----------

    private suspend fun sourcesFor(item: Playable): List<String> {
        val account = session.account
        val episode = item.episode
        return when {
            episode != null -> listOf(XtreamUrls.episode(account, episode.id, episode.ext))
            item.title.kind == Kind.LIVE -> {
                // HLS aguenta melhor oscilação de rede; o .ts entra quando o servidor não oferece HLS.
                val formats = session.info.value?.formats.orEmpty()
                val order = if (formats.isEmpty() || "m3u8" in formats) listOf("m3u8", "ts") else listOf("ts", "m3u8")
                order.map { XtreamUrls.live(account, "${item.title.id}", it) }
            }
            else -> {
                val ext = item.title.ext ?: try {
                    session.catalog.movie(item.title.id).ext
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                listOf(XtreamUrls.movie(account, "${item.title.id}", ext))
            }
        }
    }

    private fun start(resume: Boolean) {
        val item = current ?: return
        val url = sources.getOrNull(source) ?: return
        val media = MediaItem.Builder()
            .setUri(url)
            .setMimeType(if (url.endsWith(".m3u8")) MimeTypes.APPLICATION_M3U8 else null)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.episode?.title ?: item.title.name)
                    .setArtist(if (item.episode != null) item.title.name else null)
                    .build(),
            )
            .build()
        val at = if (resume && !isLive) {
            maxOf(positionMs, session.library.state.value.progress[item.key]?.resumeAtMs ?: 0)
        } else {
            0L
        }
        if (at > 0) player.setMediaItem(media, at) else player.setMediaItem(media)
        player.prepare()
        player.play()
    }

    private suspend fun loadGuide(item: Playable) {
        try {
            guide = session.catalog.epg(item.title.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Muitos servidores não têm grade. O canal toca do mesmo jeito.
        }
    }

    private fun refreshPosition() {
        if (isLive || player.playbackState == Player.STATE_IDLE) return
        positionMs = player.currentPosition.coerceAtLeast(0)
        bufferedMs = player.bufferedPosition.coerceAtLeast(0)
        durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0
    }

    // ---------- Eventos do ExoPlayer ----------

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        playing = isPlaying
        if (isPlaying) readySince = System.currentTimeMillis()
    }

    override fun onPlaybackStateChanged(state: Int) {
        buffering = state == Player.STATE_BUFFERING
        when (state) {
            Player.STATE_READY -> {
                refreshPosition()
                val item = current
                if (!registered && item != null) {
                    registered = true
                    session.library.played(item.title, item.episode)
                }
            }
            Player.STATE_ENDED -> ended()
            else -> Unit
        }
    }

    private fun ended() {
        if (isLive) {
            // Canal não termina: o servidor encerrou a conexão.
            recover(null)
            return
        }
        saveProgress()
        if (!hasNext) {
            onFinished()
            return
        }
        ending = scope.launch {
            for (left in 8 downTo 1) {
                countdown = left
                delay(1000)
            }
            next()
        }
    }

    override fun onPlayerError(problem: PlaybackException) {
        if (problem.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            player.seekToDefaultPosition()
            player.prepare()
            return
        }
        recover(problem)
    }

    /** Tenta o outro formato do canal e, depois, reconecta algumas vezes antes de mostrar o erro. */
    private fun recover(problem: PlaybackException?) {
        if (source < sources.lastIndex) {
            source++
            start(resume = true)
            return
        }
        val refused = httpCode(problem)?.let { it in 400..499 } == true
        if (isLive && round < 2 && !refused) {
            round++
            source = 0
            buffering = true
            opening = scope.launch {
                delay(1500L * round)
                start(resume = false)
            }
            return
        }
        buffering = false
        error = explain(problem)
    }

    private fun httpCode(problem: Throwable?): Int? =
        generateSequence(problem) { it.cause }.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode

    private fun explain(problem: PlaybackException?): String {
        httpCode(problem)?.let { return friendlyError(HttpError(it)) }
        return when (problem?.errorCode) {
            null -> "O servidor encerrou a transmissão."
            in 2000..2999 -> "A conexão com o servidor caiu. Confira a sua internet."
            in 3000..3999 -> if (isLive) "Este canal não está transmitindo agora." else "O arquivo está com problema no servidor."
            in 4000..4999 -> "Este aparelho não consegue tocar o formato deste vídeo."
            else -> "Não deu para tocar. Tente de novo."
        }
    }

    override fun onVideoSizeChanged(size: VideoSize) {
        videoSize = size
    }

    override fun onTracksChanged(tracks: Tracks) {
        audio = options(tracks, C.TRACK_TYPE_AUDIO, "Áudio")
        val texts = options(tracks, C.TRACK_TYPE_TEXT, "Legenda")
        subtitles = if (texts.isEmpty()) emptyList() else {
            listOf(TrackOption("Desligada", texts.none { it.selected }) { disableSubtitles() }) + texts
        }
    }

    private fun options(tracks: Tracks, type: Int, fallback: String): List<TrackOption> {
        var number = 0
        return tracks.groups.filter { it.type == type }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { track ->
                number++
                val format = group.getTrackFormat(track)
                val language = format.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }?.let {
                    Locale.forLanguageTag(it).getDisplayLanguage(Locale("pt", "BR")).replaceFirstChar(Char::uppercase)
                }
                val label = listOfNotNull(language, format.label?.takeIf { it != language }).joinToString(", ").ifEmpty { "$fallback $number" }
                TrackOption(label, group.isTrackSelected(track)) {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(type, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track))
                        .build()
                }
            }
        }
    }

    private fun disableSubtitles() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }
}
