package com.jwflix.mobile.player

import com.jwflix.mobile.data.Episode
import com.jwflix.mobile.data.Title

/** O que o player precisa saber para tocar um item. Não leva a URL: ela tem a senha e é montada na hora. */
data class Playable(val title: Title, val episode: Episode? = null) {
    val key: String get() = episode?.key ?: title.key
}

/** Lista que o player percorre: canais da categoria aberta ou episódios da série. */
class PlayQueue {
    var items: List<Playable> = emptyList()
        private set
    var index: Int = 0
        private set

    fun set(list: List<Playable>, start: Int) {
        items = list
        index = start.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    }

    fun clear() = set(emptyList(), 0)
}
