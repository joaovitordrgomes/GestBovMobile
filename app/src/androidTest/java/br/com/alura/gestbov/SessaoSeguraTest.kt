package br.com.alura.gestbov

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.api.FazendaDto
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.data.Sessao
import br.com.alura.gestbov.data.SessionStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Sessão salva no aparelho: cifrada, migrada da versão antiga e validada pelo `exp`. */
@RunWith(AndroidJUnit4::class)
class SessaoSeguraTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val prefs get() = ctx.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)

    private val usuario = UsuarioDto(
        id = "u1", email = "teste@gestbov.test", name = "Teste",
        telefone = "(11) 90000-0000", avatarUrl = "https://exemplo.test/foto.png",
        fazenda = FazendaDto("faz-1", "Fazenda Teste"), cargo = "operador"
    )

    private fun b64(s: String) =
        Base64.encodeToString(s.toByteArray(), Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    private fun jwt(payload: String) = b64("""{"alg":"HS256"}""") + "." + b64(payload) + ".assinatura"
    private val tokenValido = jwt("""{"sub":"u1","exp":4102444800}""")

    @Before
    fun preparar() {
        SessionStore.arquivo = ARQUIVO
        prefs.edit().clear().commit()
    }

    @After
    fun limpar() {
        prefs.edit().clear().commit()
        SessionStore.arquivo = "gestbov_sessao"
    }

    private fun conteudoDoArquivo(): String = prefs.all.values.joinToString(" ")

    @Test
    fun tokenEDadosFicamCifradosNoDisco() {
        SessionStore(ctx).salvar(Sessao(tokenValido, usuario))
        val disco = conteudoDoArquivo()
        assertFalse("token em texto puro no disco", disco.contains(tokenValido))
        assertFalse("e-mail em texto puro no disco", disco.contains("teste@gestbov.test"))

        val lida = SessionStore(ctx).carregar()
        assertNotNull(lida)
        assertEquals(tokenValido, lida!!.token)
        assertEquals("faz-1", lida.fazendaId)
        assertEquals("operador", lida.usuario.cargo)
    }

    @Test
    fun telefoneEFotoNaoSaoGuardados() {
        SessionStore(ctx).salvar(Sessao(tokenValido, usuario))
        val lida = SessionStore(ctx).carregar()!!
        assertNull(lida.usuario.telefone)
        assertNull(lida.usuario.avatarUrl)
    }

    @Test
    fun sessaoAntigaEmTextoPuro_eMigradaECifrada() {
        prefs.edit()
            .putString("access_token", tokenValido)
            .putString("usuario", """{"id":"u1","email":"teste@gestbov.test","fazenda":{"id":"faz-1","nome":"F"}}""")
            .commit()
        val lida = SessionStore(ctx).carregar()
        assertEquals(tokenValido, lida?.token)
        assertFalse("depois de migrar não sobra texto puro", conteudoDoArquivo().contains(tokenValido))
        assertEquals(tokenValido, SessionStore(ctx).carregar()?.token)
    }

    @Test
    fun conteudoCifradoAdulterado_naoAbreSessao() {
        SessionStore(ctx).salvar(Sessao(tokenValido, usuario))
        val chave = prefs.all.keys.single()
        val adulterado = (prefs.getString(chave, "") ?: "").let { it.dropLast(4) + "AAAA" }
        prefs.edit().putString(chave, adulterado).commit()
        assertNull(SessionStore(ctx).carregar())
        assertTrue("o lixo é apagado", prefs.all.isEmpty())
    }

    @Test
    fun tokensInvalidosOuSemValidade_naoAbremSessao() {
        val casos = mapOf(
            "vencido" to jwt("""{"sub":"u1","exp":1577836800}"""),
            "sem exp" to jwt("""{"sub":"u1"}"""),
            "exp em texto" to jwt("""{"sub":"u1","exp":"amanha"}"""),
            "payload ilegível" to b64("""{"alg":"none"}""") + ".%%%%.x",
            "duas partes" to b64("""{"alg":"none"}""") + "." + b64("""{"exp":4102444800}"""),
            "lixo" to "naoeumjwt"
        )
        for ((nome, token) in casos) {
            SessionStore(ctx).salvar(Sessao(token, usuario))
            assertNull("token '$nome' não pode abrir sessão", SessionStore(ctx).carregar())
        }
    }

    private companion object {
        const val ARQUIVO = "teste_sessao_segura"
    }
}
