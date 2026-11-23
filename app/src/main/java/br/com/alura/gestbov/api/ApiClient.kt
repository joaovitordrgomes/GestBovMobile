package br.com.alura.gestbov.api

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    const val BASE_URL = "https://trackbov-backend.onrender.com/"

    /**
     * @param tokenProvider devolve o token atual (ou null se não há sessão).
     * @param aoNaoAutorizado chamado quando a API responde 401 com um token enviado:
     *        sessão expirada (o token vale 8h e não tem refresh) -> mandar para o login.
     */
    fun criar(
        tokenProvider: () -> String?,
        aoNaoAutorizado: () -> Unit
    ): GestBovApi {
        val client = OkHttpClient.Builder()
            // O Render hiberna: a 1ª chamada do dia pode levar ~30–50s.
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = tokenProvider()
                val request = if (token != null) {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    chain.request()
                }
                val response = chain.proceed(request)
                if (response.code == 401 && token != null) aoNaoAutorizado()
                response
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GestBovApi::class.java)
    }
}
