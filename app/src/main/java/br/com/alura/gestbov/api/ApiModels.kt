package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val email: String,
    val password: String
)

data class FazendaDto(
    val id: String,
    val nome: String
)

/** Mesmo objeto devolvido em POST /auth/login ("usuario") e em GET /users/me. */
data class UsuarioDto(
    val id: String,
    val email: String,
    val name: String? = null,
    val telefone: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    val fazenda: FazendaDto? = null,
    val cargo: String? = null // admin | gerente | veterinario | pecuarista | operador
)

data class LoginResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("token_type") val tokenType: String? = null,
    val usuario: UsuarioDto
)

/** Formato padrão de erro da API. `detail` pode ser String OU lista (422 validacao). */
data class ApiErrorBody(
    val detail: JsonElement? = null,
    val code: String? = null,
    val field: String? = null
)
