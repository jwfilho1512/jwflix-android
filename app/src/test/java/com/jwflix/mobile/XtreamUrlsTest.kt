package com.jwflix.mobile

import com.jwflix.mobile.data.xtream.Account
import com.jwflix.mobile.data.xtream.XtreamUrls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class XtreamUrlsTest {
    @Test
    fun semProtocoloTentaHttpsAntes() {
        assertEquals(
            listOf("https://tv.example:8080", "http://tv.example:8080"),
            XtreamUrls.serverCandidates(" tv.example:8080/ "),
        )
    }

    @Test
    fun comProtocoloRespeitaOQueFoiDigitado() {
        assertEquals(listOf("http://tv.example"), XtreamUrls.serverCandidates("http://tv.example/player_api.php?username=a"))
        assertEquals(listOf("http://tv.example/painel"), XtreamUrls.serverCandidates("HTTP://tv.example/painel/get.php"))
    }

    @Test
    fun enderecoInvalidoNaoViraServidor() {
        assertEquals(emptyList<String>(), XtreamUrls.serverCandidates("   "))
        assertEquals(emptyList<String>(), XtreamUrls.serverCandidates("ftp://tv.example"))
        assertEquals(emptyList<String>(), XtreamUrls.serverCandidates("http://com espaço"))
    }

    @Test
    fun leContaDoLinkDaLista() {
        val account = XtreamUrls.fromPlaylistLink("http://tv.example:80/get.php?username=ana&password=a%26b%2Bc&type=m3u_plus&output=ts")
        assertEquals(Account("http://tv.example:80", "ana", "a&b+c"), account)
        assertNull(XtreamUrls.fromPlaylistLink("http://tv.example/lista.m3u"))
        assertNull(XtreamUrls.fromPlaylistLink("http://tv.example/get.php?username=ana"))
    }

    @Test
    fun codificaUsuarioESenhaNosEnderecos() {
        val account = Account("http://tv.example", "ana maria", "a/b?c")
        assertEquals(
            "http://tv.example/player_api.php?username=ana%20maria&password=a%2Fb%3Fc&action=get_vod_info&vod_id=7",
            XtreamUrls.api(account, "get_vod_info", mapOf("vod_id" to "7")),
        )
        assertEquals("http://tv.example/live/ana%20maria/a%2Fb%3Fc/12.m3u8", XtreamUrls.live(account, "12", "m3u8"))
        assertEquals("http://tv.example/movie/ana%20maria/a%2Fb%3Fc/7.mkv", XtreamUrls.movie(account, "7", "mkv"))
        assertEquals("http://tv.example/series/ana%20maria/a%2Fb%3Fc/9.mp4", XtreamUrls.episode(account, "9", null))
    }

    @Test
    fun contaNuncaImprimeASenha() {
        val text = Account("http://tv.example", "ana", "segredo").toString()
        assertFalse(text.contains("segredo"))
        assertFalse(text.contains("ana"))
    }
}
