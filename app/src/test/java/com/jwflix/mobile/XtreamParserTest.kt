package com.jwflix.mobile

import com.jwflix.mobile.data.Category
import com.jwflix.mobile.data.Kind
import com.jwflix.mobile.data.xtream.LoginRejected
import com.jwflix.mobile.data.xtream.NotXtream
import com.jwflix.mobile.data.xtream.XtreamParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamParserTest {
    private fun stream(text: String): InputStream = ByteArrayInputStream(text.trimIndent().toByteArray())

    @Test
    fun contaAtiva() {
        val info = XtreamParser.account(
            stream("""{"user_info":{"auth":1,"status":"Active","exp_date":"1798761600","active_cons":"1","max_connections":2,
                "allowed_output_formats":["m3u8","ts"]},"server_info":{}}"""),
        )
        assertEquals(1798761600L, info.expiresAtSec)
        assertEquals(1, info.activeConnections)
        assertEquals(2, info.maxConnections)
        assertEquals(listOf("m3u8", "ts"), info.formats)
    }

    @Test
    fun contaSemValidadeNaoQuebra() {
        assertNull(XtreamParser.account(stream("""{"user_info":{"auth":"1","status":"Active","exp_date":null}}""")).expiresAtSec)
    }

    @Test(expected = LoginRejected::class)
    fun loginErrado() {
        XtreamParser.account(stream("""{"user_info":{"auth":0}}"""))
    }

    @Test
    fun contaVencida() {
        val error = runCatching { XtreamParser.account(stream("""{"user_info":{"auth":1,"status":"Expired"}}""")) }.exceptionOrNull()
        assertEquals("Expired", (error as LoginRejected).status)
    }

    @Test(expected = NotXtream::class)
    fun paginaHtmlNaoEXtream() {
        XtreamParser.account(stream("<html><body>404</body></html>"))
    }

    @Test
    fun categorias() {
        assertEquals(
            listOf(Category("1", "Notícias"), Category("2", "Sem nome")),
            XtreamParser.categories(stream("""[{"category_id":"1","category_name":"Notícias"},{"category_id":2,"category_name":""}]""")),
        )
        assertTrue(XtreamParser.categories(stream("[]")).isEmpty())
    }

    @Test
    fun filmesComTiposMisturados() {
        val items = XtreamParser.titles(
            Kind.MOVIE,
            stream(
                """[
                {"num":1,"name":"Filme Um (2021)","stream_id":10,"stream_icon":"http://img.example/1.jpg","rating":"7.4","added":"1700000000","category_id":"5","container_extension":"mkv"},
                {"num":"2","name":"Filme Dois","stream_id":"11","stream_icon":"","rating":null,"rating_5based":4.5,"added":1700000001,"category_id":5},
                {"name":"Sem id"},
                null
                ]""",
            ),
        )
        assertEquals(2, items.size)
        assertEquals("2021", items[0].year)
        assertEquals("mkv", items[0].ext)
        assertEquals(7.4f, items[0].rating, 0.001f)
        assertEquals(11, items[1].id)
        assertNull(items[1].image)
        assertEquals(9f, items[1].rating, 0.001f)
        assertEquals("5", items[1].categoryId)
        assertEquals(1700000001L, items[1].added)
    }

    @Test
    fun listaEmFormaDeObjeto() {
        val items = XtreamParser.titles(Kind.LIVE, stream("""{"1":{"stream_id":1,"name":"A"},"2":{"stream_id":2,"name":"B"}}"""))
        assertEquals(listOf("A", "B"), items.map { it.name })
    }

    @Test
    fun statusComNomeDiferenteEntra() {
        assertEquals("Ativo", XtreamParser.account(stream("""{"user_info":{"auth":1,"status":"Ativo"}}""")).status)
    }

    @Test
    fun itemRepetidoEntraUmaVezSo() {
        val items = XtreamParser.titles(Kind.LIVE, stream("""[{"stream_id":1,"name":"A"},{"stream_id":"1","name":"A de novo"},{"stream_id":2,"name":"B"}]"""))
        assertEquals(listOf("A", "B"), items.map { it.name })
        assertEquals(1, XtreamParser.categories(stream("""[{"category_id":1,"category_name":"X"},{"category_id":"1","category_name":"Y"}]""")).size)
    }

    @Test
    fun objetoDeErroNoLugarDaListaDaVazio() {
        assertTrue(XtreamParser.titles(Kind.LIVE, stream("""{"error":"x"}""")).isEmpty())
    }

    @Test(expected = NotXtream::class)
    fun listaCortadaNoMeioEErro() {
        XtreamParser.titles(Kind.LIVE, stream("""[{"stream_id":1,"name":"a"},{"stream_id":2,"na"""))
    }

    @Test
    fun serieComTemporadasEmObjeto() {
        val detail = XtreamParser.series(
            stream(
                """{"info":{"plot":"Uma série.","backdrop_path":["http://img.example/f.jpg"],"releaseDate":"2019-03-01"},
                "episodes":{"2":[{"id":"21","episode_num":1,"title":"Série - S02E01 - Volta","season":2,"info":[]}],
                "1":[{"id":"12","episode_num":"2","title":"Série S01E02","info":{"duration":"00:42:10"}},
                {"id":"11","episode_num":1,"title":"Série - S01E01 - O Começo","container_extension":"mkv","info":{"duration_secs":2500}}]}}""",
            ),
        )
        assertEquals(listOf(1, 2), detail.seasons)
        assertEquals(listOf("11", "12", "21"), detail.episodes.map { it.id })
        assertEquals("O Começo", detail.episodes[0].title)
        assertEquals("Episódio 2", detail.episodes[1].title)
        assertEquals(2530L, detail.episodes[1].durationSec)
        assertEquals("2019", detail.year)
        assertEquals("http://img.example/f.jpg", detail.backdrop)
    }

    @Test
    fun serieComTemporadasEmLista() {
        val detail = XtreamParser.series(stream("""{"info":[],"episodes":[[{"id":1,"episode_num":1,"title":"A","season":1}],[{"id":2,"episode_num":1,"title":"B","season":2}]]}"""))
        assertEquals(listOf(1, 2), detail.seasons)
        assertTrue(XtreamParser.series(stream("""{"episodes":[]}""")).episodes.isEmpty())
    }

    @Test
    fun detalheDeFilmeVazio() {
        val detail = XtreamParser.movie(stream("""{"info":[],"movie_data":{"stream_id":1,"container_extension":"mp4"}}"""))
        assertEquals("mp4", detail.ext)
        assertNull(detail.plot)
    }

    @Test
    fun programacaoEmBase64EEmTextoPuro() {
        val title = Base64.getEncoder().encodeToString("Jornal da Manhã".toByteArray())
        val items = XtreamParser.epg(
            stream(
                """{"epg_listings":[{"title":"Previsão!","start_timestamp":"200","stop_timestamp":"300"},
                {"title":"$title","description":"","start_timestamp":100,"stop_timestamp":"200"}]}""",
            ),
        )
        assertEquals(listOf("Jornal da Manhã", "Previsão!"), items.map { it.title })
        assertEquals(0.5f, items[0].progress(150), 0.001f)
    }
}
