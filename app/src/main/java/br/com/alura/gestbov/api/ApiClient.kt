package br.com.alura.gestbov.api

import androidx.annotation.VisibleForTesting
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    const val BASE_URL = "https://trackbov-backend.onrender.com/"

    /** Só os testes trocam: apontam para um servidor falso local (MockWebServer). */
    @VisibleForTesting
    @Volatile
    internal var urlBase: String = BASE_URL

    /** Os testes encurtam para não esperar 60 s em cada falha simulada. */
    @VisibleForTesting
    @Volatile
    var timeoutSegundos: Long = 60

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
            .connectTimeout(timeoutSegundos, TimeUnit.SECONDS)
            .readTimeout(timeoutSegundos, TimeUnit.SECONDS)
            .writeTimeout(timeoutSegundos, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = tokenProvider()
                // o token só vai para o servidor da API, nunca para outro host
                val hostDaApi = urlBase.toHttpUrlOrNull()?.host
                val request = if (token != null && chain.request().url.host == hostDaApi) {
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
            .baseUrl(urlBase)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GestBovApi::class.java)
    }
}
