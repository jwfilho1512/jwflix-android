package com.jwflix.mobile.data.xtream

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Conta Xtream Codes. [base] não termina em barra. */
data class Account(val base: String, val user: String, val pass: String) {
    /** O padrão de data class imprimiria a senha; aqui ela nunca vai para texto. */
    override fun toString(): String = "Account(***)"

    val isEncrypted: Boolean get() = base.startsWith("https://")
}

object XtreamUrls {
    private val endpoints = listOf("/player_api.php", "/get.php", "/xmltv.php", "/panel_api.php", "/c")

    /**
     * Endereços a tentar para o que a pessoa digitou. Sem protocolo, tenta https antes de http,
     * para só mandar a senha sem criptografia quando o servidor não oferece outra opção.
     */
    fun serverCandidates(input: String): List<String> {
        val text = input.trim().trimEnd('/')
        if (text.isEmpty()) return emptyList()
        val hasScheme = text.startsWith("http://", true) || text.startsWith("https://", true)
        if (!hasScheme && text.contains("://")) return emptyList()
        val guesses = if (hasScheme) listOf(text) else listOf("https://$text", "http://$text")
        return guesses.mapNotNull(::cleanBase).distinct()
    }

    private fun cleanBase(url: String): String? {
        val uri = runCatching { URI(url.substringBefore('?').substringBefore('#')) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val scheme = uri.scheme.lowercase()
        var path = uri.rawPath.orEmpty().trimEnd('/')
        endpoints.firstOrNull { path.endsWith(it, ignoreCase = true) }?.let { path = path.dropLast(it.length) }
        val port = if (uri.port > 0) ":${uri.port}" else ""
        return "$scheme://$host$port${path.trimEnd('/')}"
    }

    /** Lê um link de lista (get.php?username=…&password=…) e devolve a conta que está nele. */
    fun fromPlaylistLink(input: String): Account? {
        val text = input.trim()
        if (!text.startsWith("http", true) || !text.contains('?')) return null
        val query = text.substringAfter('?').substringBefore('#').split('&').mapNotNull {
            val name = it.substringBefore('=', "")
            if (name.isEmpty()) null else name.lowercase() to decode(it.substringAfter('='))
        }.toMap()
        val user = query["username"]?.takeIf { it.isNotBlank() } ?: return null
        val pass = query["password"]?.takeIf { it.isNotBlank() } ?: return null
        val base = cleanBase(text) ?: return null
        return Account(base, user, pass)
    }

    fun api(account: Account, action: String? = null, params: Map<String, String> = emptyMap()): String = buildString {
        append(account.base).append("/player_api.php?username=").append(encode(account.user))
        append("&password=").append(encode(account.pass))
        if (action != null) append("&action=").append(encode(action))
        params.forEach { (name, value) -> append('&').append(encode(name)).append('=').append(encode(value)) }
    }

    fun live(account: Account, id: String, ext: String): String = stream(account, "live", id, ext)
    fun movie(account: Account, id: String, ext: String?): String = stream(account, "movie", id, ext ?: "mp4")
    fun episode(account: Account, id: String, ext: String?): String = stream(account, "series", id, ext ?: "mp4")

    private fun stream(account: Account, folder: String, id: String, ext: String) =
        "${account.base}/$folder/${encode(account.user)}/${encode(account.pass)}/${encode(id)}.${encode(ext)}"

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    private fun decode(text: String): String = runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)
}
