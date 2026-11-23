package br.com.alura.gestbov.api

import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** Lê o `code` do corpo de erro da API (a decisão é sempre pelo code, nunca pelo texto). */
private fun HttpException.codigoApi(): String? = try {
    val corpo = response()?.errorBody()?.string()
    if (corpo.isNullOrBlank()) null
    else Gson().fromJson(corpo, ApiErrorBody::class.java)?.code
} catch (_: Exception) {
    null
}

/** Traduz qualquer falha do login para uma mensagem amigável. */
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
