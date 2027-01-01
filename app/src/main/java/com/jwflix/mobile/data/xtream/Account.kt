package com.jwflix.mobile.data.xtream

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
    private val address = Regex("""(?i)^(https?)://(\[[0-9a-f:.]+]|[^/:?#\s@]+)(?::(\d{1,5}))?([^?#\s]*)(?:\?([^#\s]*))?""")
    private val invisible = Regex("""[\u200B-\u200F\u2060\uFEFF\u00A0]""")

    private class Address(val scheme: String, val host: String, val port: String, val path: String, val query: String) {
        val root: String get() = "$scheme://$host$port"
    }

    private fun parse(text: String): Address? {
        // "http://http://servidor" acontece quando se cola um link em um campo que já tinha o começo.
        val start = text.lowercase().let { maxOf(it.lastIndexOf("http://"), it.lastIndexOf("https://")) }
        val match = address.find(if (start > 0 && '?' !in text.take(start)) text.substring(start) else text) ?: return null
        val (scheme, host, port, path, query) = match.destructured
        return Address(scheme.lowercase(), host.lowercase(), if (port.isEmpty()) "" else ":$port", path.trimEnd('/'), query)
    }

    /**
     * Endereços a tentar para o que a pessoa digitou. Sem protocolo, tenta https antes de http,
     * para só mandar a senha sem criptografia quando o servidor não oferece outra opção.
     */
    fun serverCandidates(input: String): List<String> {
        val text = input.replace(invisible, "").trim().trimEnd('/')
        if (text.isEmpty() || ' ' in text) return emptyList()
        val hasScheme = text.startsWith("http://", true) || text.startsWith("https://", true)
        if (!hasScheme && text.contains("://")) return emptyList()
        val guesses = if (hasScheme) listOf(text) else listOf("https://$text", "http://$text")
        return guesses.mapNotNull(::parse).flatMap { found ->
            var path = found.path
            endpoints.firstOrNull { path.endsWith(it, ignoreCase = true) }?.let { path = path.dropLast(it.length) }
            // Com um caminho que não é dos conhecidos, a raiz do servidor também vale a tentativa.
            listOf(found.root + path.trimEnd('/'), found.root)
        }.distinct()
    }

    /**
     * Acha a conta em um link de lista ou em uma mensagem colada do provedor. Entende:
     * get.php?username=…&password=…, /playlist/usuário/senha/…, /live/usuário/senha/123.ts
     * e textos com "Usuário: … Senha: …" ao lado do endereço.
     */
    fun fromPlaylistLink(input: String): Account? {
        val text = input.replace(invisible, " ").trim()
        val link = Regex("""(?i)https?://\S+""").find(text)?.value ?: return null
        val found = parse(link) ?: return null

        val query = found.query.split('&').associate { it.substringBefore('=').lowercase() to decode(it.substringAfter('=', "")) }
        account(found, found.path.substringBeforeLast('/', ""), query["username"], query["password"])?.let { return it }

        val parts = found.path.split('/').filter { it.isNotEmpty() }
        val folder = parts.indexOfFirst { it.lowercase() in setOf("playlist", "live", "movie", "series") }
        if (folder >= 0 && parts.size > folder + 2) {
            val before = parts.take(folder).joinToString("") { "/$it" }
            return account(found, before, decode(parts[folder + 1]), decode(parts[folder + 2]))
        }

        fun labeled(names: String) = Regex("""(?i)(?:^|[^\p{L}])(?:$names)\s*[:=]\s*(\S+)""").find(text.replace(link, " "))?.groupValues?.get(1)
        return account(found, "", labeled("usu[aá]rio|username|user|login"), labeled("senha|password|pass"))
    }

    private fun account(found: Address, path: String, user: String?, pass: String?): Account? =
        if (user.isNullOrBlank() || pass.isNullOrBlank()) null else Account(found.root + path, user, pass)

    /** Só servidor e porta, para mostrar em mensagens: nunca leva usuário nem senha. */
    fun hostOf(server: String): String? = serverCandidates(server).lastOrNull()?.let(::parse)?.let { it.host + it.port }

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
