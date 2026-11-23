package br.com.alura.gestbov.api

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface GestBovApi {

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("users/me")
    suspend fun me(): UsuarioDto
}
