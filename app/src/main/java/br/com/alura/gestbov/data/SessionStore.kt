package br.com.alura.gestbov.data

import android.content.Context
import android.util.Base64
import br.com.alura.gestbov.api.UsuarioDto
import com.google.gson.Gson

data class Sessao(
    val token: String,
    val usuario: UsuarioDto
) {
    /** Identifica a fazenda dona dos dados locais. */
    val fazendaId: String get() = usuario.fazenda?.id ?: usuario.id
}

/**
 * Guarda a sessão no aparelho quando o usuário marca "Manter conectado".
 *
 * Atenção: SharedPreferences comum não é criptografado. Para produção, guarde o token
 * com EncryptedSharedPreferences ou DataStore + Android Keystore.
 */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("gestbov_sessao", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun salvar(sessao: Sessao) {
        prefs.edit()
            .putString(K_TOKEN, sessao.token)
            .putString(K_USUARIO, gson.toJson(sessao.usuario))
            .apply()
    }

    /** Devolve a sessão salva, ou null se não há nenhuma ou se o token já expirou. */
    fun carregar(): Sessao? {
        val token = prefs.getString(K_TOKEN, null) ?: return null
        val json = prefs.getString(K_USUARIO, null) ?: return null
        val usuario = runCatching { gson.fromJson(json, UsuarioDto::class.java) }.getOrNull()
        if (usuario == null || tokenExpirado(token)) {
            limpar()
            return null
        }
        return Sessao(token, usuario)
    }

    fun limpar() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val K_TOKEN = "access_token"
        const val K_USUARIO = "usuario"
    }
}

/** Lê o campo `exp` do JWT. Se não conseguir ler ou o formato for inválido, considera expirado. */
private fun tokenExpirado(token: String): Boolean {
    // O JWT deve ter 3 partes separadas por ponto: header.payload.signature
    val partes = token.split(".")
    if (partes.size != 3) return true

    return try {
        val payload = partes[1]
        // Adiciona padding necessário para Base64
        val payloadComPadding = payload + "=".repeat((4 - payload.length % 4) % 4)
        val json = String(
            Base64.decode(payloadComPadding, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP),
            Charsets.UTF_8
        )
        val exp = Regex("\"exp\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLong()
        exp != null && exp * 1000 <= System.currentTimeMillis()
    } catch (_: Exception) {
        true
    }
}
