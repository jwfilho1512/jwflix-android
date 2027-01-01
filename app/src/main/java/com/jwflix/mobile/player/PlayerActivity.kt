@file:OptIn(UnstableApi::class)

package com.jwflix.mobile.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import com.jwflix.mobile.BuildConfig
import com.jwflix.mobile.JWFlixApp
import com.jwflix.mobile.ui.theme.JWFlixTheme
import java.util.concurrent.TimeUnit

class PlayerActivity : ComponentActivity() {
    private var controller: PlayerController? = null
    private var mediaSession: MediaSession? = null
    private var inPip by mutableStateOf(false)
    private var resumeOnStart = false

    private val canPip by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = (application as JWFlixApp).graph
        val session = graph.session.value
        // O sistema pode recriar esta tela depois de fechar o app; sem a fila, não há o que tocar.
        if (session == null || graph.queue.items.isEmpty()) {
            finish()
            return
        }
        // As mensagens do ExoPlayer podem citar o endereço do vídeo, que leva a senha.
        if (!BuildConfig.DEBUG) Log.setLogLevel(Log.LOG_LEVEL_OFF)

        val http = graph.http.newBuilder().readTimeout(20, TimeUnit.SECONDS).build()
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, OkHttpDataSource.Factory(http))))
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 60_000, 1_500, 3_000).build())
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguages("pt-BR", "pt")
            .build()
        val control = PlayerController(session, player, lifecycleScope) { finish() }
        controller = control
        // Dá os controles de tocar e pausar à janela flutuante, ao fone e à tela de bloqueio.
        mediaSession = MediaSession.Builder(this, player).build()
        control.load(graph.queue)

        immersive()
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setContent {
            JWFlixTheme(graph.settings.theme.value) {
                LaunchedEffect(control.playing, control.videoSize) {
                    keepScreenOn(control.playing)
                    updatePip()
                }
                PlayerScreen(
                    controller = control,
                    compact = inPip,
                    onBack = { finish() },
                    onFloat = if (canPip) ::enterFloat else null,
                    brightness = { change -> adjustBrightness(change) },
                    volume = { change -> adjustVolume(audio, change) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        controller?.load((application as JWFlixApp).graph.queue)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onStart() {
        super.onStart()
        if (resumeOnStart) controller?.togglePlay()
        resumeOnStart = false
    }

    override fun onStop() {
        super.onStop()
        val control = controller ?: return
        control.saveProgress()
        resumeOnStart = control.player.isPlaying
        control.player.pause()
    }

    override fun onDestroy() {
        mediaSession?.release()
        controller?.release()
        super.onDestroy()
    }

    // ---------- Janela flutuante ----------

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Do Android 12 em diante o próprio sistema entra, pelo setAutoEnterEnabled.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && canPip && controller?.playing == true) enterFloat()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        // Saiu da janela flutuante pelo "x": o app não está visível, então o vídeo acaba aqui.
        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) finish()
    }

    private fun enterFloat() {
        runCatching { enterPictureInPictureMode(pipParams()) }
    }

    private fun updatePip() {
        if (canPip) runCatching { setPictureInPictureParams(pipParams()) }
    }

    private fun pipParams(): PictureInPictureParams {
        val size = controller?.videoSize
        val ratio = if (size == null || size.width == 0 || size.height == 0) 16f / 9f else size.width.toFloat() / size.height
        // Fora desta faixa o Android recusa a janela.
        val safe = ratio.coerceIn(0.42f, 2.38f)
        val builder = PictureInPictureParams.Builder().setAspectRatio(Rational((safe * 1000).toInt(), 1000))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(controller?.playing == true)
        return builder.build()
    }

    // ---------- Tela ----------

    private fun immersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun adjustBrightness(change: Float): Float {
        val now = window.attributes.screenBrightness.takeIf { it >= 0f } ?: 0.5f
        val value = (now + change).coerceIn(0.02f, 1f)
        window.attributes = window.attributes.apply { screenBrightness = value }
        return value
    }

    // O volume do aparelho anda em poucos degraus; a sobra do gesto fica guardada até completar um.
    private var volumeRest = 0f

    private fun adjustVolume(audio: AudioManager, change: Float): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumeRest += change * max
        val steps = volumeRest.toInt()
        if (steps != 0) {
            volumeRest -= steps
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (now + steps).coerceIn(0, max), 0) }
        }
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    companion object {
        fun intent(context: Context) = Intent(context, PlayerActivity::class.java)
    }
}
