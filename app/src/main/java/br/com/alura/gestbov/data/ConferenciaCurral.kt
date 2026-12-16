package br.com.alura.gestbov.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Conferência no curral: o peão escolhe o lote-alvo e passa o bastão em cada animal.
 * Serve para achar bicho que fugiu de um lote e se misturou com outro.
 */
enum class ResultadoLeitura {
    /** O animal pertence ao lote que está sendo conferido. */
    DO_LOTE,

    /** O animal está cadastrado em outro lote: é o caso do aviso. */
    OUTRO_LOTE,

    /** O animal existe, mas não tem lote cadastrado. */
    SEM_LOTE,

    /** O código lido não é de nenhum animal do rebanho. */
    NAO_CADASTRADO
}

/** Uma leitura já classificada. [animal] é null quando o código não está cadastrado. */
data class LeituraCurral(
    val codigo: String,
    val animal: Animal?,
    val resultado: ResultadoLeitura
) {
    /** Tudo que não é "do lote" merece aviso. */
    val temAviso: Boolean get() = resultado != ResultadoLeitura.DO_LOTE

    /** Nome do brinco para mostrar: o visual se o animal existe, senão o código lido. */
    val rotulo: String get() = animal?.brinco?.takeIf { it.isNotBlank() } ?: codigo

    /** Frase do aviso, ou null se o animal é do lote. */
    fun textoAviso(loteAlvo: String): String? = when (resultado) {
        ResultadoLeitura.DO_LOTE -> null
        ResultadoLeitura.OUTRO_LOTE ->
            "Brinco $rotulo é do estágio ${animal?.lote?.trim().orEmpty()}, não do estágio ${loteAlvo.trim()}."
        ResultadoLeitura.SEM_LOTE ->
            "Brinco $rotulo está sem estágio cadastrado (você está conferindo o estágio ${loteAlvo.trim()})."
        ResultadoLeitura.NAO_CADASTRADO ->
            "Código $codigo não está cadastrado em nenhum animal."
    }
}

/** Situação da conferência: o que já foi lido, o que está fora do lote e quem ainda falta. */
data class ConferenciaCurral(
    val lote: String,
    /** Quantos animais o lote tem cadastrados. */
    val totalNoLote: Int,
    /** Leituras sem repetição, da mais recente para a mais antiga. */
    val leituras: List<LeituraCurral>,
    /** Brincos do lote que ainda não passaram pelo bastão (mesma ordem da pesagem: 2, 10, 100). */
    val faltam: List<String>
) {
    val doLote: List<LeituraCurral> get() = leituras.filter { !it.temAviso }
    val foraDoLote: List<LeituraCurral> get() = leituras.filter { it.temAviso }
    val ultima: LeituraCurral? get() = leituras.firstOrNull()

    /** Todos os animais do lote passaram pelo bastão. */
    val loteCompleto: Boolean get() = totalNoLote > 0 && faltam.isEmpty()
}

/** Acha o animal pelo RFID (é o que o bastão lê) e, se não houver, pelo brinco visual. */
private fun List<Animal>.acharPorCodigo(codigo: String): Animal? {
    val c = codigo.trim()
    if (c.isEmpty()) return null
    return firstOrNull { it.rfid?.trim() == c } ?: firstOrNull { it.brinco.trim().equals(c, ignoreCase = true) }
}

/** Classifica um único código lido contra o lote-alvo. */
fun classificarLeitura(animais: List<Animal>, lote: String, codigo: String): LeituraCurral {
    val animal = animais.acharPorCodigo(codigo)
    val resultado = when {
        animal == null -> ResultadoLeitura.NAO_CADASTRADO
        animal.lote.isBlank() -> ResultadoLeitura.SEM_LOTE
        mesmoLote(animal.lote, lote) -> ResultadoLeitura.DO_LOTE
        else -> ResultadoLeitura.OUTRO_LOTE
    }
    return LeituraCurral(codigo = codigo.trim(), animal = animal, resultado = resultado)
}

/**
 * Monta a conferência a partir dos códigos lidos, na ordem em que foram lidos ([codigos]).
 * Reclassifica a cada chamada: se o animal trocar de lote durante a sessão (sincronização,
 * edição), o resultado acompanha o cadastro atual. Ler o mesmo animal duas vezes conta uma só
 * (a leitura repetida sobe para o topo, porque é a mais recente).
 */
fun conferirCurral(animais: List<Animal>, lote: String, codigos: List<String>): ConferenciaCurral {
    val vistos = HashSet<String>()
    val leituras = ArrayList<LeituraCurral>()
    // da mais recente para a mais antiga: a primeira vez que um animal aparece é a que vale
    for (codigo in codigos.asReversed()) {
        val l = classificarLeitura(animais, lote, codigo)
        val chave = l.animal?.id?.let { "a$it" } ?: "c${chaveBrinco(l.codigo)}"
        if (vistos.add(chave)) leituras.add(l)
    }
    val lidosDoLote = leituras.mapNotNull { l -> l.animal?.takeIf { !l.temAviso }?.id }.toSet()
    val doLote = animais
        .filter { mesmoLote(it.lote, lote) }
        .sortedWith(compareBy<Animal>({ it.brinco.length }, { it.brinco.lowercase() }))
    return ConferenciaCurral(
        lote = lote.trim(),
        totalNoLote = doLote.size,
        leituras = leituras,
        faltam = doLote.filter { it.id !in lidosDoLote }.map { it.brinco }
    )
}

/**
 * Mensagem de WhatsApp com a lista "Fora do lote" da conferência, agrupada por onde cada
 * animal está hoje: quem recebe sabe para qual lote ele volta. Os brincos seguem a ordem
 * da conferência (do mais recente para o mais antigo). O *negrito* é do próprio WhatsApp.
 * Sem nenhum animal fora do lote, devolve só o cabeçalho e o andamento.
 */
fun ConferenciaCurral.textoWhatsAppForaDoLote(
    fazenda: String?,
    usuario: String?,
    data: Date = Date()
): String {
    val dia = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).format(data)
    fun plural(n: Int, um: String, varios: String) = "$n ${if (n == 1) um else varios}"

    val fora = foraDoLote
    val deOutroLote = fora.filter { it.resultado == ResultadoLeitura.OUTRO_LOTE }
        .groupBy { it.animal?.lote?.trim().orEmpty() }
    val semLote = fora.filter { it.resultado == ResultadoLeitura.SEM_LOTE }
    val naoCadastrados = fora.filter { it.resultado == ResultadoLeitura.NAO_CADASTRADO }

    return buildString {
        append("*GestBov · conferência do estágio $lote*")
        fazenda?.takeIf { it.isNotBlank() }?.let { append("\nFazenda $it") }
        append("\n$dia")
        if (fora.isEmpty()) {
            append("\n\n✅ Nenhum animal fora do estágio.")
        } else {
            append("\n\n⚠️ ").append(plural(fora.size, "animal fora do estágio", "animais fora do estágio"))
            deOutroLote.forEach { (outro, lista) ->
                append("\n\n*Do estágio $outro* (${lista.size}): ")
                append(lista.joinToString(", ") { it.rotulo })
            }
            if (semLote.isNotEmpty()) {
                append("\n\n*Sem estágio* (${semLote.size}): ")
                append(semLote.joinToString(", ") { it.rotulo })
            }
            if (naoCadastrados.isNotEmpty()) {
                append("\n\n*Não cadastrados* (${naoCadastrados.size}): ")
                append(naoCadastrados.joinToString(", ") { it.rotulo })
            }
        }
        append("\n\n📋 ${doLote.size} de $totalNoLote do lote lidos")
        usuario?.takeIf { it.isNotBlank() }?.let { append("\n\nEnviado por $it") }
    }
}
