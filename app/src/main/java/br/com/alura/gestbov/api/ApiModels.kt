package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val email: String,
    val password: String,
    /** true = login de 30 dias que se renova (POST /auth/renovar); false = sessão curta. */
    @SerializedName("manter_conectado") val manterConectado: Boolean = false
) {
    /** Nunca imprime a senha (o toString gerado do data class mostraria "password=..."). */
    override fun toString(): String = "LoginRequest(email=$email, password=***)"
}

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

// ===================================================================== animais

/** Resposta de GET /animais (página de animais da fazenda do token). */
data class AnimaisResposta(
    val items: List<AnimalDto> = emptyList(),
    val total: Int? = null,
    val page: Int? = null,
    @SerializedName("page_size") val pageSize: Int? = null
)

/** Animal como o banco devolve. Tudo anulável: a base pode mudar de forma. */
data class AnimalDto(
    val id: String? = null,
    val brinco: String? = null,
    val rfid: String? = null,
    val sisbov: String? = null,
    val nome: String? = null,
    val sexo: String? = null,          // "macho" | "femea"
    val raca: String? = null,
    @SerializedName("data_nascimento") val dataNascimento: String? = null, // yyyy-MM-dd
    @SerializedName("nascimento_estimado") val nascimentoEstimado: Boolean? = null,
    val categoria: String? = null,
    @SerializedName("lote_id") val loteId: String? = null,
    @SerializedName("lote_nome") val loteNome: String? = null,
    @SerializedName("pasto_id") val pastoId: String? = null,
    @SerializedName("pasto_nome") val pastoNome: String? = null,
    @SerializedName("mae_id") val maeId: String? = null,
    @SerializedName("mae_brinco") val maeBrinco: String? = null,
    @SerializedName("pai_id") val paiId: String? = null,
    @SerializedName("pai_brinco") val paiBrinco: String? = null,
    val origem: String? = null,
    @SerializedName("data_entrada") val dataEntrada: String? = null,
    @SerializedName("peso_entrada") val pesoEntrada: Double? = null,
    @SerializedName("peso_atual") val pesoAtual: Double? = null,
    val status: String? = null,         // ativo | vendido | morto | ...
    @SerializedName("em_carencia") val emCarencia: Boolean? = null,
    @SerializedName("carencia_ate") val carenciaAte: String? = null, // yyyy-MM-dd
    val observacao: String? = null,
    @SerializedName("created_at") val criadoEm: String? = null,
    @SerializedName("compra_id") val compraId: String? = null
)

/** POST /animais — só brinco e sexo são obrigatórios lá na base. */
data class CriarAnimalRequest(
    val brinco: String,
    val sexo: String,
    val rfid: String? = null,
    val sisbov: String? = null,
    val nome: String? = null,
    val raca: String? = null,
    @SerializedName("data_nascimento") val dataNascimento: String? = null,
    val categoria: String? = null,
    @SerializedName("lote_id") val loteId: String? = null,
    @SerializedName("pasto_id") val pastoId: String? = null,
    @SerializedName("mae_id") val maeId: String? = null,
    @SerializedName("pai_id") val paiId: String? = null,
    val origem: String? = null,
    @SerializedName("data_entrada") val dataEntrada: String? = null,
    @SerializedName("peso_entrada") val pesoEntrada: Double? = null,
    val observacao: String? = null,
    /**
     * Protocolo de entrada (id na base). Com ele a base aplica os produtos do protocolo e
     * dá baixa no estoque na mesma transação; sem saldo, recusa o animal inteiro.
     */
    @SerializedName("protocolo_id") val protocoloId: String? = null,
    /**
     * Compra do site (dez/2026). Com ela a base tira a origem, o fornecedor e o custo da
     * compra: nesse caso o app não manda origem nem valor de compra.
     */
    @SerializedName("compra_id") val compraId: String? = null
)

/** PATCH /animais/{id} — null = não mexe naquele campo. */
data class AtualizarAnimalRequest(
    val brinco: String? = null,
    val rfid: String? = null,
    val sisbov: String? = null,
    val nome: String? = null,
    val sexo: String? = null,
    val raca: String? = null,
    @SerializedName("data_nascimento") val dataNascimento: String? = null,
    val categoria: String? = null,
    @SerializedName("lote_id") val loteId: String? = null,
    @SerializedName("pasto_id") val pastoId: String? = null,
    @SerializedName("mae_id") val maeId: String? = null,
    @SerializedName("pai_id") val paiId: String? = null,
    val origem: String? = null,
    @SerializedName("data_entrada") val dataEntrada: String? = null,
    @SerializedName("peso_entrada") val pesoEntrada: Double? = null,
    val observacao: String? = null
)

/** POST /animais/{id}/pesagens — é assim que o peso atual anda na base. */
data class CriarPesagemRequest(
    val data: String,   // yyyy-MM-dd
    val peso: Double,
    val observacao: String? = null
)

// ================================================================ anotações de campo

/**
 * POST /anotacoes-campo — o que o peão viu no campo (animal doente, bicheira...).
 * A base grava para a fazenda do token e o dashboard do site lê daqui.
 * [animalId] e [brinco] são opcionais: anotação sem animal vale (ex.: problema no pasto).
 */
data class CriarAnotacaoCampoRequest(
    /** Um de: doente | bicheira | machucado | magro | outro. */
    val tipo: String,
    val urgente: Boolean = false,
    val observacao: String? = null,
    @SerializedName("animal_id") val animalId: String? = null,
    val brinco: String? = null,
    /** Dia em que o peão viu o animal (yyyy-MM-dd). */
    val data: String,
    /** Momento exato da anotação, ISO-8601 com o fuso do aparelho (ex.: 2026-12-11T08:30:00-03:00). */
    @SerializedName("registrado_em") val registradoEm: String
)

// ======================================================= lotes, pastos, raças

data class LoteDto(
    val id: String? = null,
    val nome: String? = null,
    val ativo: Boolean? = null,
    @SerializedName("pasto_id") val pastoId: String? = null,
    @SerializedName("pasto_nome") val pastoNome: String? = null,
    /** Número do estágio (1, 2, 3...). */
    val estagio: Int? = null,
    /** Faixa de peso do estágio (kg): o cadastro sugere o estágio pelo peso de entrada. */
    @SerializedName("peso_min") val pesoMin: Double? = null,
    @SerializedName("peso_max") val pesoMax: Double? = null,
    @SerializedName("peso_meta") val pesoMeta: Double? = null
)

data class PastoDto(
    val id: String? = null,
    val nome: String? = null,
    val ativo: Boolean? = null
)

/** Um produto do estoque dentro do protocolo (dose na unidade de aplicação do produto). */
data class ProtocoloItemRequest(
    @SerializedName("item_id") val itemId: String,
    val dose: Double
)

/** POST /protocolos — a base exige o nome e pelo menos um item com dose. */
data class ProtocoloCriarRequest(
    val nome: String,
    val itens: List<ProtocoloItemRequest>,
    val observacao: String? = null
)

/**
 * POST /parceiros — fornecedor só com o nome (o resto se completa no site).
 * A tabela exige tipo e pessoa (NOT NULL); [pessoa] vai com um padrão até
 * confirmarmos os valores aceitos pela base.
 */
data class ParceiroCriarRequest(
    val nome: String,
    val tipo: String = "fornecedor",
    val pessoa: String = "fisica"
)

/** POST /lotes — só o nome. */
data class LoteCriarRequest(val nome: String)

/** POST /pastos — só o nome. */
data class PastoCriarRequest(val nome: String)

// =================================================================== sanitário

/** POST /animais/{id}/aplicacoes — dose na unidade de aplicação do item (ex.: ml). */
data class CriarAplicacaoRequest(
    @SerializedName("item_id") val itemId: String,
    val dose: Double,
    val data: String,            // yyyy-MM-dd
    val observacao: String? = null
)

// ============================================================ movimentações

data class RefDto(val id: String? = null, val nome: String? = null)

data class AnimalRefDto(
    val id: String? = null,
    val brinco: String? = null,
    val nome: String? = null
)

/** `resumo` muda com o tipo: um objeto só, tudo anulável, cobre os três formatos. */
data class ResumoMovDto(
    val peso: Double? = null,
    @SerializedName("item_id") val itemId: String? = null,
    @SerializedName("item_nome") val itemNome: String? = null,
    val dose: Double? = null,
    val unidade: String? = null,
    @SerializedName("lote_origem") val loteOrigem: RefDto? = null,
    @SerializedName("lote_destino") val loteDestino: RefDto? = null,
    val valor: Double? = null,
    val parceiro: RefDto? = null
)

data class MovimentacaoDto(
    val tipo: String? = null,
    val id: String? = null,
    val data: String? = null, // yyyy-MM-dd
    @SerializedName("created_at") val criadoEm: String? = null,
    val animal: AnimalRefDto? = null,
    val resumo: ResumoMovDto? = null,
    @SerializedName("registrado_por_nome") val registradoPorNome: String? = null,
    @SerializedName("curral_sessao_id") val curralSessaoId: String? = null
)

data class MovimentacoesResposta(
    val items: List<MovimentacaoDto> = emptyList(),
    @SerializedName("proximo_cursor") val proximoCursor: String? = null
)

// ------------------------------------------------ classificar fotos (só dev)

/** Uma foto sem posição, de GET /animais/fotos/sem-posicao (docs/fotos.md do backend). */
data class FotoParaClassificarDto(
    val id: String,
    @SerializedName("animal_id") val animalId: String,
    val brinco: String? = null,
    @SerializedName("peso_kg") val pesoKg: Double? = null,
    @SerializedName("tirada_em") val tiradaEm: String? = null,
    /** Miniatura assinada (até 400 px). */
    @SerializedName("miniatura_url") val miniaturaUrl: String? = null,
    @SerializedName("inclinacao_graus") val inclinacao: Double? = null,
    @SerializedName("rotacao_graus") val rotacao: Double? = null
)

data class FotosSemPosicaoResponse(
    /** Quantas faltam ao todo na fazenda (pode passar do tamanho de [itens]). */
    val total: Int = 0,
    val itens: List<FotoParaClassificarDto> = emptyList()
)

/** Body do PATCH: um dos códigos de [br.com.alura.gestbov.data.PosicaoFoto]. */
data class MarcarPosicaoRequest(val posicao: String)
