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

    /**
     * Cabeçalho interno (nunca vai para o servidor): pede um limite menor, em segundos, para UMA
     * chamada. O padrão de 60 s existe por causa do Render hibernado, mas uma chamada pequena feita
     * no curral (a pesagem) não pode travar o peão tudo isso: se estourar, ela fica na fila do aparelho.
     */
    const val CABECALHO_TIMEOUT = "X-Timeout-Segundos"

    /** Os testes encurtam para não esperar 60 s em cada falha simulada. */
    @VisibleForTesting
    @Volatile
    var timeoutSegundos: Long = 60

    /**
     * @param tokenProvider devolve o token atual (ou null se não há sessão).
     * @param aoNaoAutorizado chamado quando a API responde 401 com um token enviado:
     *        sessão expirada (o token vale 30 dias e é renovado em POST /auth/renovar) -> mandar para o login.
     */
    fun criar(
        tokenProvider: () -> String?,
        aoNaoAutorizado: () -> Unit
    ): GestBovApi = criar(
        tokenProvider, aoNaoAutorizado,
        esperaSegundos = timeoutSegundos,
        // Teto da chamada inteira (conectar + enviar + esperar + ler). Sem ele, três limites de
        // 60 s separados poderiam somar vários minutos numa única chamada.
        tetoSegundos = timeoutSegundos * 2
    )

    /**
     * Só para o envio de fotos: até 10 MB em internet fraca não passam nos 2 minutos das outras
     * chamadas, e a base pode levar mais de 1 minuto para responder (acordar + tratar a imagem).
     */
    fun criarParaFotos(
        tokenProvider: () -> String?,
        aoNaoAutorizado: () -> Unit
    ): GestBovApi = criar(
        tokenProvider, aoNaoAutorizado,
        esperaSegundos = timeoutSegundos * 2,
        tetoSegundos = timeoutSegundos * 8
    )

    private fun criar(
        tokenProvider: () -> String?,
        aoNaoAutorizado: () -> Unit,
        esperaSegundos: Long,
        tetoSegundos: Long
    ): GestBovApi {
        val client = OkHttpClient.Builder()
            // O Render hiberna: a 1ª chamada do dia pode levar ~30–50s.
            .connectTimeout(timeoutSegundos, TimeUnit.SECONDS)
            .readTimeout(esperaSegundos, TimeUnit.SECONDS)
            .writeTimeout(timeoutSegundos, TimeUnit.SECONDS)
            .callTimeout(tetoSegundos, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = tokenProvider()
                // o token só vai para o servidor da API, nunca para outro host
                val hostDaApi = urlBase.toHttpUrlOrNull()?.host
                var pedido = chain.request()
                // limite próprio da chamada (nunca maior que o padrão); o cabeçalho não segue adiante
                val limite = pedido.header(CABECALHO_TIMEOUT)?.toLongOrNull()
                    ?.coerceIn(1L, timeoutSegundos)
                if (limite != null) pedido = pedido.newBuilder().removeHeader(CABECALHO_TIMEOUT).build()
                val request = if (token != null && pedido.url.host == hostDaApi) {
                    pedido.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    pedido
                }
                val cadeia = if (limite != null) {
                    chain.withConnectTimeout(limite.toInt(), TimeUnit.SECONDS)
                        .withReadTimeout(limite.toInt(), TimeUnit.SECONDS)
                        .withWriteTimeout(limite.toInt(), TimeUnit.SECONDS)
                } else chain
                val response = cadeia.proceed(request)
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
