package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface GestBovApi {

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("users/me")
    suspend fun me(): UsuarioDto

    // ------------------------------------------------------------------ rebanho
    // A base devolve só os animais da fazenda dona do token.

    @GET("animais")
    suspend fun listarAnimais(
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 200
    ): AnimaisResposta

    /** Busca exata por RFID, brinco ou SISBOV. Lista vazia quando não acha. */
    @GET("animais/codigo/{codigo}")
    suspend fun buscarPorCodigo(@Path("codigo") codigo: String): List<AnimalDto>

    /**
     * Cadastra o animal na fazenda do token. A resposta pode vir em formato
     * inesperado, então o criador confirma depois com [buscarPorCodigo].
     */
    @POST("animais")
    suspend fun criarAnimal(@Body body: CriarAnimalRequest): Response<JsonElement>

    @PATCH("animais/{animal_id}")
    suspend fun atualizarAnimal(
        @Path("animal_id") animalId: String,
        @Body body: AtualizarAnimalRequest
    ): Response<JsonElement>

    @DELETE("animais/{animal_id}")
    suspend fun excluirAnimalRemoto(@Path("animal_id") animalId: String): Response<JsonElement>

    @POST("animais/{animal_id}/pesagens")
    suspend fun registrarPesagem(
        @Path("animal_id") animalId: String,
        @Body body: CriarPesagemRequest
    ): Response<JsonElement>

    // ------------------------------------------------- lotes, pastos e raças

    @GET("lotes")
    suspend fun listarLotes(): List<LoteDto>

    @POST("lotes")
    suspend fun criarLote(@Body body: LoteCriarRequest): Response<JsonElement>

    @GET("pastos")
    suspend fun listarPastos(): List<PastoDto>

    @POST("pastos")
    suspend fun criarPasto(@Body body: PastoCriarRequest): Response<JsonElement>
}
