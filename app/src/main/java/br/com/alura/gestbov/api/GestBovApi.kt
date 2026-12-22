package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface GestBovApi {

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("users/me")
    suspend fun me(): UsuarioDto

    /**
     * Renova o login: devolve um token novo, de novo com 30 dias. Assim o usuário só sai da
     * conta se ficar 30 dias sem abrir o app. Formato lido com folga em [tokenDaRenovacao].
     */
    @POST("auth/renovar")
    suspend fun renovarToken(): Response<JsonElement>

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

    // ---------------------------------------------------------------- ficha
    // JsonElement (e não DTO fixo): o mapeador em Sanitario.kt aceita lista OU
    // {items: [...]} e nomes de campo alternativos, então uma mudança pequena
    // na base não quebra a ficha.

    @GET("animais/{animal_id}")
    suspend fun detalheAnimal(@Path("animal_id") animalId: String): JsonElement

    @GET("animais/{animal_id}/aplicacoes")
    suspend fun listarAplicacoes(@Path("animal_id") animalId: String): JsonElement

    /** Aplicação sanitária: a base dá baixa no estoque e calcula a carência (gatilhos). */
    @POST("animais/{animal_id}/aplicacoes")
    suspend fun criarAplicacao(
        @Path("animal_id") animalId: String,
        @Body body: CriarAplicacaoRequest,
        /** Se a base passar a aceitar, repetir a mesma chave não duplica. Hoje é ignorado por ela. */
        @Header("Idempotency-Key") chave: String? = null
    ): Response<JsonElement>

    @GET("estoque/itens")
    suspend fun listarItensEstoque(
        @Query("page_size") pageSize: Int = 200
    ): JsonElement

    /**
     * Limite de 20 s (e não os 60 s padrão): vem da fila do aparelho, que repete o envio depois;
     * esperar mais só atrasaria o envio das próximas pesagens.
     */
    @Headers("X-Timeout-Segundos: 20")
    @POST("animais/{animal_id}/pesagens")
    suspend fun registrarPesagem(
        @Path("animal_id") animalId: String,
        @Body body: CriarPesagemRequest,
        @Header("Idempotency-Key") chave: String? = null
    ): Response<JsonElement>

    /**
     * Foto da pesagem. Contrato em docs/fotos.md do backend. Campo null não é enviado. Use a API de
     * [ApiClient.criarParaFotos]: o limite de tempo normal é curto para o tamanho do arquivo.
     */
    @Multipart
    @POST("animais/{animal_id}/fotos")
    suspend fun enviarFoto(
        @Path("animal_id") animalId: String,
        /** Gerada na hora da foto, a mesma em todo reenvio. */
        @Header("Idempotency-Key") chave: String,
        @Part arquivo: MultipartBody.Part,
        /** null = foto sem posição (app novo). Só a API da migration 044 em diante aceita. */
        @Part("posicao") posicao: RequestBody?,
        @Part("tirada_em") tiradaEm: RequestBody,
        @Part("peso_kg") pesoKg: RequestBody?,
        @Part("pesagem_id") pesagemId: RequestBody?,
        /** Como o celular estava no clique. A API de antes da migration 042 ignora os dois, sem erro. */
        @Part("inclinacao_graus") inclinacao: RequestBody?,
        @Part("rotacao_graus") rotacao: RequestBody?
    ): Response<JsonElement>

    /** Fotos sem posição da fazenda, para a tela de classificar (só admin e dev na base). */
    @GET("animais/fotos/sem-posicao")
    suspend fun fotosSemPosicao(@Query("limite") limite: Int = 30): FotosSemPosicaoResponse

    /** Marca o lado de uma foto, olhando a imagem. A base grava quem marcou e quando. */
    @PATCH("animais/{animal_id}/fotos/{foto_id}")
    suspend fun marcarPosicaoFoto(
        @Path("animal_id") animalId: String,
        @Path("foto_id") fotoId: String,
        @Body body: MarcarPosicaoRequest
    ): Response<JsonElement>

    // ------------------------------------------------------- anotações de campo

    /**
     * Anotação do peão (animal doente, bicheira...). Repetir a mesma Idempotency-Key não pode
     * duplicar: a base devolve 409 (ou o mesmo registro) e o app marca como enviada.
     */
    @Headers("X-Timeout-Segundos: 20")
    @POST("anotacoes-campo")
    suspend fun criarAnotacaoCampo(
        @Body body: CriarAnotacaoCampoRequest,
        @Header("Idempotency-Key") chave: String? = null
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

    // ------------------------------------------------------------ protocolos

    /** Protocolos sanitários da fazenda (tolerante: lista pura ou {items: [...]}). */
    @GET("protocolos")
    suspend fun listarProtocolos(): JsonElement

    @POST("protocolos")
    suspend fun criarProtocolo(@Body body: ProtocoloCriarRequest): Response<JsonElement>

    // ------------------------------------------------------------ fornecedores

    /** Fornecedores (parceiros) da fazenda: os mesmos cadastrados no site. */
    /**
     * Compras da fazenda (site > Compras). Cada uma traz numero, data, fornecedor, forma_preco,
     * quantidade_prevista e quantidade_animais (já cadastrados, de qualquer lugar). Operador
     * recebe 403. Valores em R$ vêm null para quem não é admin/gerente; o app não usa valores.
     */
    @GET("compras")
    suspend fun listarCompras(
        @Query("q") busca: String? = null,
        @Query("page_size") pageSize: Int = 100
    ): JsonElement

    @GET("parceiros")
    suspend fun listarParceiros(
        @Query("tipo") tipo: String? = "fornecedor",
        @Query("page_size") pageSize: Int = 200
    ): JsonElement

    @POST("parceiros")
    suspend fun criarParceiro(@Body body: ParceiroCriarRequest): Response<JsonElement>

    // ------------------------------------------------------------ histórico

    /** Linha do tempo da fazenda (todos os clientes). Janela máx. 366 dias; cursor opaco. */
    @GET("movimentacoes")
    suspend fun listarMovimentacoes(
        @Query("de") de: String? = null,
        @Query("ate") ate: String? = null,
        @Query("tipos") tipos: String? = null,
        @Query("limite") limite: Int = 200,
        @Query("cursor") cursor: String? = null
    ): MovimentacoesResposta
}
