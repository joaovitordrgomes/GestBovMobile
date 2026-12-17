package br.com.alura.gestbov.api

import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Sexo
import com.google.gson.JsonElement
import retrofit2.HttpException
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================== valores da base

/** Única categoria que a base aceita (enum do banco). */
private val CATEGORIAS_API = setOf(
    "bezerro", "bezerra", "garrote", "novilha", "boi", "vaca", "touro"
)

/** Única origem que a base aceita (enum do banco). */
private val ORIGENS_API = setOf("nascimento", "compra", "transferencia")

/**
 * "Touro" / "touro " -> "touro". Valor fora da lista -> null (a base recusa
 * com 422); o texto continua guardado só no aparelho.
 */
fun categoriaParaApi(categoriaLocal: String?): String? =
    categoriaLocal?.trim()?.lowercase()?.takeIf { it in CATEGORIAS_API }

/**
 * A base só aceita nascimento | compra | transferencia. Texto livre do app
 * (ex.: "Fazenda Boa Vista") não é enviado — ele continua no aparelho.
 */
fun origemParaApi(origemLocal: String?): String? {
    val texto = origemLocal?.trim()?.lowercase().orEmpty()
    return when {
        texto.isEmpty() -> null
        texto in ORIGENS_API -> texto
        texto.startsWith("nasc") -> "nascimento"
        texto.startsWith("comp") -> "compra"
        texto.startsWith("transf") -> "transferencia"
        else -> null
    }
}

/**
 * Os endpoints de escrita devolvem [Response] em vez de lançar erro — sem
 * essa checagem a base recusando (422, 409...) passaria como sucesso.
 */
fun Response<JsonElement>.garantirSucesso(): Response<JsonElement> {
    if (!isSuccessful) throw HttpException(this)
    return this
}

// ==================================================================== datas

/** epoch millis -> "yyyy-MM-dd" (o formato que a base aceita). */
fun Long.paraDataApi(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(this))

/**
 * epoch millis -> "2026-12-11T08:30:00-03:00": ISO-8601 sempre com o fuso do aparelho (a base
 * exige o deslocamento). Em hora local, o dia daqui bate com o de [paraDataApi]; em UTC uma
 * anotação das 22h sairia com a data do dia seguinte.
 */
fun Long.paraInstanteApi(): String {
    val fuso = java.util.TimeZone.getDefault()
    val minutos = fuso.getOffset(this) / 60_000
    val sinal = if (minutos < 0) '-' else '+'
    val absoluto = kotlin.math.abs(minutos)
    val hora = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        .apply { timeZone = fuso }
        .format(Date(this))
    return hora + sinal + String.format(Locale.US, "%02d:%02d", absoluto / 60, absoluto % 60)
}

/** "yyyy-MM-dd" -> epoch millis (meia-noite local). Null se não entender. */
fun String.deDataParaMillis(): Long? = try {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).let { formato ->
        formato.isLenient = false
        formato.parse(this)?.time
    }
} catch (_: Exception) {
    null
}

// ==================================================================== sexo

/** "M"/"F" do aparelho -> "macho"/"femea" da base. */
fun sexoParaApi(sexoLocal: String): String =
    if (sexoLocal == Sexo.FEMEA) "femea" else "macho"

/** "macho"/"femea" da base -> "M"/"F" do aparelho. Null se vier outro valor. */
fun sexoLocalDe(sexoApi: String?): String? = when (sexoApi?.trim()?.lowercase()) {
    "macho", "m" -> Sexo.MACHO
    "femea", "f" -> Sexo.FEMEA
    else -> null
}

// ============================================================ banco -> aparelho

/**
 * Guarda o animal da base no aparelho. [base] é a linha que já existe no
 * SQLite (mesmo brinco ou mesmo id): aproveita a id local e os campos que só
 * existem no aparelho (RGD, RGN e protocolo de entrada). O resto é a base
 * que manda — ela é a fonte de verdade do rebanho da fazenda.
 */
fun AnimalDto.paraAnimalLocal(fazendaId: String, base: Animal?): Animal = Animal(
    id = base?.id ?: 0L,
    fazendaId = fazendaId,
    brinco = brinco?.trim()?.takeIf { it.isNotEmpty() } ?: base?.brinco ?: "",
    raca = raca?.trim().orEmpty(),
    sexo = sexoLocalDe(sexo) ?: base?.sexo ?: Sexo.MACHO,
    // categoria/origem podem ter ficado só no aparelho (texto que a base não
    // aceita): se a base não devolveu, preserva o que já estava salvo localmente.
    categoria = categoria ?: base?.categoria ?: "",
    lote = loteNome?.trim().orEmpty(),
    pesoAtual = pesoAtual ?: pesoEntrada,
    origem = origem ?: base?.origem,
    fornecedorId = base?.fornecedorId,
    rfid = rfid?.trim()?.takeIf { it.isNotEmpty() },
    sisbov = sisbov?.trim()?.takeIf { it.isNotEmpty() },
    rgd = base?.rgd,                    // a base não tem esses três
    rgn = base?.rgn,
    pai = paiBrinco?.trim()?.takeIf { it.isNotEmpty() },
    matriz = maeBrinco?.trim()?.takeIf { it.isNotEmpty() },
    nome = nome?.trim().orEmpty(),
    pasto = pastoNome?.trim().orEmpty(),
    protocoloEntrada = base?.protocoloEntrada.orEmpty(),
    observacoes = observacao?.trim().orEmpty(),
    dataNascimento = dataNascimento?.deDataParaMillis(),
    criadoEm = base?.criadoEm
        ?: dataEntrada?.deDataParaMillis()
        ?: criadoEm?.deDataParaMillis()
        ?: System.currentTimeMillis(),
    remotoId = id ?: base?.remotoId,
    compraId = compraId ?: base?.compraId,
    pesoEntrada = pesoEntrada ?: base?.pesoEntrada
)

fun Animal.paraCriarRequest(
    loteId: String?,
    pastoId: String?,
    paiId: String?,
    maeId: String?,
    protocoloId: String? = null
): CriarAnimalRequest = CriarAnimalRequest(
    brinco = brinco.trim(),
    sexo = sexoParaApi(sexo),
    rfid = rfid?.trim()?.takeIf { it.isNotEmpty() },
    sisbov = sisbov?.trim()?.takeIf { it.isNotEmpty() },
    nome = nome.trim().takeIf { it.isNotEmpty() },
    raca = raca.trim().takeIf { it.isNotEmpty() },
    dataNascimento = dataNascimento?.paraDataApi(),
    // igual à automática (pela idade) não vai: a base calcula e continua avançando sozinha
    categoria = categoriaParaApi(categoria)?.takeUnless {
        it == br.com.alura.gestbov.ui.categoriaPelaIdade(
            sexo, br.com.alura.gestbov.ui.mesesDeIdade(dataNascimento)
        )?.lowercase()
    },
    loteId = loteId,
    pastoId = pastoId,
    paiId = paiId,
    maeId = maeId,
    // com compra a origem e o fornecedor vêm dela (a base recusa se vierem diferentes)
    origem = if (compraId != null) null else origemParaApi(origem),
    dataEntrada = criadoEm.paraDataApi(),
    pesoEntrada = pesoAtual,
    observacao = observacoes.trim().takeIf { it.isNotEmpty() },
    protocoloId = protocoloId,
    compraId = compraId
)

/**
 * Monta o PATCH /animais/{id}. Data de entrada e peso de entrada ficam de fora
 * (peso atual anda pela rota de pesagens; a entrada não muda depois de criada).
 */
fun Animal.paraAtualizarRequest(
    loteId: String?,
    pastoId: String?,
    paiId: String?,
    maeId: String?,
    /**
     * false = não manda a categoria. Desde dez/2026 a base calcula a categoria pela idade; mandar
     * a mesma de sempre em toda edição a deixaria fixa (e mudar a data não recalcularia).
     */
    enviarCategoria: Boolean = true
): AtualizarAnimalRequest = AtualizarAnimalRequest(
    brinco = brinco.trim(),
    rfid = rfid?.trim()?.takeIf { it.isNotEmpty() },
    sisbov = sisbov?.trim()?.takeIf { it.isNotEmpty() },
    nome = nome.trim().takeIf { it.isNotEmpty() },
    sexo = sexoParaApi(sexo),
    raca = raca.trim().takeIf { it.isNotEmpty() },
    dataNascimento = dataNascimento?.paraDataApi(),
    categoria = if (enviarCategoria) categoriaParaApi(categoria) else null,
    loteId = loteId,
    pastoId = pastoId,
    paiId = paiId,
    maeId = maeId,
    origem = origemParaApi(origem),
    observacao = observacoes.trim().takeIf { it.isNotEmpty() }
)
