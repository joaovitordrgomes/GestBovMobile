package br.com.alura.gestbov.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import br.com.alura.gestbov.api.UsuarioDto
import com.google.gson.Gson
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Sessao(
    val token: String,
    val usuario: UsuarioDto,
    /**
     * Até quando a base disse que o login vale (millis), na última renovação. A base renova o
     * MESMO token: o "exp" escrito dentro dele não muda, então vale o que ela informou aqui.
     */
    val expiraEm: Long? = null
) {
    /** Identifica a fazenda dona dos dados locais. */
    val fazendaId: String get() = usuario.fazenda?.id ?: usuario.id

    /** Nunca imprime o token (o toString gerado do data class mostraria "token=..."). */
    override fun toString(): String = "Sessao(usuario=${usuario.id}, token=***)"
}

/** O que vai (cifrado) para o disco. */
private data class SessaoSalva(val token: String, val usuario: UsuarioDto, val expiraEm: Long? = null) {
    override fun toString(): String = "SessaoSalva(token=***)"
}

/**
 * Guarda a sessão no aparelho quando o usuário marca "Manter conectado".
 *
 * Token e dados do usuário ficam cifrados (AES-256-GCM) com uma chave do Android
 * Keystore, que não sai do aparelho: copiar o arquivo de preferências (backup, root,
 * celular roubado) não entrega o token. Sessões antigas, salvas em texto puro, são
 * migradas na primeira leitura.
 */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(arquivo, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun salvar(sessao: Sessao) {
        // minimização: telefone e foto não são usados pelo app, então não ficam no aparelho
        val usuario = sessao.usuario.copy(telefone = null, avatarUrl = null)
        val cifrado = CofreDaSessao.cifrar(gson.toJson(SessaoSalva(sessao.token, usuario, sessao.expiraEm)))
        if (cifrado == null) {
            // sem Keystore utilizável: melhor não guardar do que guardar em texto puro
            Log.w(TAG, "Keystore indisponível: a sessão não será lembrada")
            limpar()
            return
        }
        prefs.edit().clear().putString(K_SESSAO, cifrado).apply()
    }

    /** Devolve a sessão salva, ou null se não há nenhuma, se não deu para ler ou se o token expirou. */
    fun carregar(): Sessao? {
        val salva = lerCifrada() ?: lerAntigaEmTextoPuro() ?: run {
            if (prefs.all.isNotEmpty()) limpar() // restos ilegíveis
            return null
        }
        // renovado pela base (expiraEm no futuro) vale mesmo se o "exp" do token já passou
        val renovadoValido = salva.expiraEm?.let { it > System.currentTimeMillis() } == true
        if (!renovadoValido && tokenExpirado(salva.token)) {
            limpar()
            return null
        }
        return Sessao(salva.token, salva.usuario, salva.expiraEm)
    }

    fun limpar() {
        prefs.edit().clear().apply()
    }

    private fun lerCifrada(): SessaoSalva? {
        val texto = prefs.getString(K_SESSAO, null) ?: return null
        val json = CofreDaSessao.decifrar(texto) ?: return null
        return runCatching { gson.fromJson(json, SessaoSalva::class.java) }.getOrNull()
            ?.takeIf { it.token.isNotBlank() }
    }

    /** Versões antigas do app gravavam token e usuário em texto puro: lê uma vez e regrava cifrado. */
    private fun lerAntigaEmTextoPuro(): SessaoSalva? {
        val token = prefs.getString(K_TOKEN_ANTIGO, null) ?: return null
        val json = prefs.getString(K_USUARIO_ANTIGO, null) ?: return null
        val usuario = runCatching { gson.fromJson(json, UsuarioDto::class.java) }.getOrNull() ?: return null
        if (!tokenExpirado(token)) salvar(Sessao(token, usuario)) else limpar()
        return SessaoSalva(token, usuario)
    }

    companion object {
        /** Só os testes trocam, para não mexer na sessão real do aparelho. */
        @androidx.annotation.VisibleForTesting
        @Volatile
        var arquivo: String = "gestbov_sessao"

        private const val TAG = "SessionStore"
        private const val K_SESSAO = "sessao_cifrada"
        private const val K_TOKEN_ANTIGO = "access_token"
        private const val K_USUARIO_ANTIGO = "usuario"
    }
}

/** AES-256-GCM com chave guardada no Android Keystore (não exportável). */
private object CofreDaSessao {
    private const val ALIAS = "gestbov_sessao_v1"
    private const val TRANSFORMACAO = "AES/GCM/NoPadding"

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gerador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gerador.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gerador.generateKey()
    }

    /** "iv:cifrado" em Base64, ou null se o Keystore falhar. */
    fun cifrar(texto: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMACAO).apply { init(Cipher.ENCRYPT_MODE, chave()) }
        val cifrado = cipher.doFinal(texto.toByteArray(Charsets.UTF_8))
        b64(cipher.iv) + ":" + b64(cifrado)
    }.getOrNull()

    /** null se o texto foi adulterado ou a chave não existe mais (ex.: dados copiados de outro aparelho). */
    fun decifrar(salvo: String): String? = runCatching {
        val (iv, cifrado) = salvo.split(":").also { require(it.size == 2) }
        val cipher = Cipher.getInstance(TRANSFORMACAO).apply {
            init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, deB64(iv)))
        }
        String(cipher.doFinal(deB64(cifrado)), Charsets.UTF_8)
    }.getOrNull()

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun deB64(s: String) = Base64.decode(s, Base64.NO_WRAP)
}

/**
 * Lê o campo `exp` do JWT. Se não conseguir ler, se o formato for inválido ou se não
 * houver `exp`, considera expirado (o servidor sempre manda a validade).
 */
private fun tokenExpirado(token: String): Boolean {
    val exp = expiracaoDoToken(token) ?: return true
    return exp <= System.currentTimeMillis()
}

/** Até quando vale o login, para mostrar ao usuário: o que a base informou ou o "exp" do token. */
fun validadeDoLogin(sessao: Sessao): Long? = sessao.expiraEm ?: expiracaoDoToken(sessao.token)

/** O "exp" do JWT em millis, ou null se não deu para ler. */
private fun expiracaoDoToken(token: String): Long? {
    // O JWT deve ter 3 partes separadas por ponto: header.payload.signature
    val partes = token.split(".")
    if (partes.size != 3) return null

    return try {
        val payload = partes[1]
        // Adiciona padding necessário para Base64
        val payloadComPadding = payload + "=".repeat((4 - payload.length % 4) % 4)
        val json = String(
            Base64.decode(payloadComPadding, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP),
            Charsets.UTF_8
        )
        Regex("\"exp\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLong()?.let { it * 1000 }
    } catch (_: Exception) {
        null
    }
}
