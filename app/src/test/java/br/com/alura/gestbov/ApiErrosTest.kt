package br.com.alura.gestbov

import br.com.alura.gestbov.api.mensagemDaApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiErrosTest {

    private fun erro(codigo: Int, corpo: String) = HttpException(
        Response.error<Any>(codigo, corpo.toResponseBody("application/json".toMediaType()))
    )

    /** O corpo do erro é um stream: a 2ª leitura não pode cair na mensagem genérica. */
    @Test
    fun mensagemPodeSerLidaVariasVezes() {
        val e = erro(422, """{"detail":[{"msg":"peso_entrada fora do permitido"}]}""")
        repeat(3) { assertEquals("peso_entrada fora do permitido", e.mensagemDaApi()) }
    }

    @Test
    fun detalheEmTextoSimples() =
        assertEquals("Já existe", erro(409, """{"detail":"Já existe"}""").mensagemDaApi())

    @Test
    fun corpoVazioOuInvalido() {
        assertEquals("A base recusou a operação (erro 500).", erro(500, "").mensagemDaApi())
        assertEquals("A base recusou a operação (erro 502).", erro(502, "<html>Bad Gateway</html>").mensagemDaApi())
    }
}
