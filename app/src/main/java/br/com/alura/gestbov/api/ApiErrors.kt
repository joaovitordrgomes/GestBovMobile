package br.com.alura.gestbov.api

import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

private fun HttpException.codigoApi(): String? = try {
    val corpo = response()?.errorBody()?.string()
    if (corpo.isNullOrBlank()) null
    else Gson().fromJson(corpo, ApiErrorBody::class.java)?.code
} catch (_: Exception) {
    null
}

/**
 * Mensagem amigável da base para erros de escrita (422 validação, 409
 * duplicado...). `detail` pode ser texto simples OU lista de erros (FastAPI).
 */
fun Throwable.mensagemDaApi(): String? {
    if (this !is HttpException) return null
    return try {
        val corpo = response()?.errorBody()?.string()
        if (corpo.isNullOrBlank()) return "A base recusou a operação (erro ${code()})."
        val erro = Gson().fromJson(corpo, ApiErrorBody::class.java) ?: return null
        val detalhe = erro.detail ?: return "A base recusou a operação (erro ${code()})."
        when {
            detalhe.isJsonPrimitive -> detalhe.asString
            detalhe.isJsonArray -> detalhe.asJsonArray
                .mapNotNull { item ->
                    if (item.isJsonObject) {
                        val obj = item.asJsonObject
                        obj.get("msg")?.asString ?: obj.get("detail")?.asString
                    } else if (item.isJsonPrimitive) item.asString else null
                }
                .joinToString("; ")
                .ifEmpty { null }
            else -> null
        } ?: "A base recusou a operação (erro ${code()})."
    } catch (_: Exception) {
        "A base recusou a operação (erro ${code()})."
    }
}

fun Throwable.mensagemDeLogin(): String = when (this) {
    is HttpException -> when (codigoApi()) {
        "credenciais_invalidas" -> "E-mail ou senha incorretos."
        "usuario_desativado" -> "Seu usuário está desativado. Fale com o administrador."
        "sem_acesso_fazenda" -> "Seu usuário não tem acesso a nenhuma fazenda."
        "senha_longa" -> "A senha é muito longa (máximo de 72 caracteres)."
        "validacao" -> "Confira se o e-mail e a senha foram preenchidos corretamente."
        else -> "Não foi possível entrar (erro ${code()}). Tente novamente."
    }
    is SocketTimeoutException ->
        "O servidor demorou para responder. Ele pode estar iniciando; tente de novo em instantes."
    is IOException ->
        "Sem conexão com o servidor. Verifique sua internet e tente novamente."
    else -> "Não foi possível entrar. Tente novamente."
}
