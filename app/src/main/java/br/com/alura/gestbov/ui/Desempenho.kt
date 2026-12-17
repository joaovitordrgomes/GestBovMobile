package br.com.alura.gestbov.ui

import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import java.util.Locale
import kotlin.math.ceil

/*
 * Contas de desempenho do animal: ganho médio diário (GMD), previsão de saída para abate e o
 * resumo de uma pesagem de lote. Kotlin puro (sem tela), para ser fácil de conferir.
 */

private const val UM_DIA_MS = 24 * 60 * 60 * 1000L
private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/** Um peso medido num dia. */
data class PontoPeso(val em: Long, val kg: Double)

// "312,5 kg (antes: 300 kg)", "312 kg · Estágio 1": o peso é o primeiro número antes de "kg"
private val PESO_NO_TEXTO = Regex("""^\s*(\d{1,4}(?:[.,]\d+)?)\s*kg""", RegexOption.IGNORE_CASE)

/** Peso escrito no detalhe de uma pesagem do histórico (o app e a base escrevem "312,5 kg"). */
fun pesoDoDetalhe(detalhe: String?): Double? =
    detalhe?.let { PESO_NO_TEXTO.find(it) }?.groupValues?.get(1)?.replace(',', '.')
        ?.toDoubleOrNull()
        ?.takeIf { it > 0.0 }

/**
 * Pesos conhecidos do animal, do mais antigo ao mais novo: as pesagens do histórico e, se houver,
 * o peso de entrada no dia da entrada. Duas pesagens no mesmo dia: fica a última.
 */
fun pontosDePeso(
    eventos: List<Evento>,
    entradaEm: Long? = null,
    pesoEntrada: Double? = null
): List<PontoPeso> {
    val pesagens = eventos.asSequence()
        .filter { it.tipo == TipoEvento.PESAGEM && !it.titulo.contains("NÃO", ignoreCase = false) }
        .mapNotNull { e -> pesoDoDetalhe(e.detalhe)?.let { PontoPeso(e.dataHora, it) } }
        .toList()
    val entrada = if (entradaEm != null && pesoEntrada != null && pesoEntrada > 0.0) {
        listOf(PontoPeso(entradaEm, pesoEntrada))
    } else emptyList()
    return (entrada + pesagens)
        .sortedBy { it.em }
        .groupBy { it.em / UM_DIA_MS }
        .map { (_, doDia) -> doDia.last() }
}

/** Ganho por dia entre dois pesos (null se tiverem menos de 1 dia de distância). */
fun gmdEntre(de: PontoPeso, ate: PontoPeso): Double? {
    val dias = (ate.em - de.em).toDouble() / UM_DIA_MS
    if (dias < 1.0) return null
    return (ate.kg - de.kg) / dias
}

data class Desempenho(
    /** Ganho por dia entre as duas últimas pesagens. */
    val gmdRecente: Double?,
    val diasRecente: Int?,
    /** Ganho por dia desde o primeiro peso conhecido. */
    val gmdGeral: Double?,
    val desde: Long?,
    /** Quando deve chegar no peso de abate (null = sem dado, já chegou ou não está ganhando peso). */
    val previsaoAbate: Long?,
    /** true = já está no peso de abate (ou acima). */
    val jaNoPeso: Boolean
)

/**
 * GMD e previsão de saída. A previsão usa o GMD desde o primeiro peso (mais estável), ou o
 * recente quando o histórico é curto (menos de 14 dias).
 */
fun calcularDesempenho(
    pontos: List<PontoPeso>,
    pesoAtual: Double?,
    pesoAbateKg: Double,
    agora: Long = System.currentTimeMillis()
): Desempenho? {
    if (pontos.size < 2) return null
    val ultimo = pontos.last()
    val penultimo = pontos[pontos.size - 2]
    val primeiro = pontos.first()
    val recente = gmdEntre(penultimo, ultimo)
    val geral = gmdEntre(primeiro, ultimo)
    if (recente == null && geral == null) return null
    val diasGeral = (ultimo.em - primeiro.em) / UM_DIA_MS
    val gmdParaPrevisao = (if (diasGeral >= 14) geral else recente) ?: geral ?: recente
    val atual = pesoAtual ?: ultimo.kg
    val jaNoPeso = atual >= pesoAbateKg
    val previsao = if (!jaNoPeso && gmdParaPrevisao != null && gmdParaPrevisao >= 0.05) {
        val dias = ceil((pesoAbateKg - atual) / gmdParaPrevisao).toLong()
        // mais de 2 anos: conta sem sentido (GMD muito baixo)
        if (dias in 0..730) agora + dias * UM_DIA_MS else null
    } else null
    return Desempenho(
        gmdRecente = recente,
        diasRecente = ((ultimo.em - penultimo.em) / UM_DIA_MS).toInt(),
        gmdGeral = geral,
        desde = primeiro.em,
        previsaoAbate = previsao,
        jaNoPeso = jaNoPeso
    )
}

/** "+0,92 kg/dia" / "-0,15 kg/dia". */
fun textoGmd(gmd: Double): String = String.format(PT_BR, "%+.2f kg/dia", gmd)

// ------------------------------------------------------------ resumo da pesagem do lote

/** Uma pesagem gravada ao finalizar, com o que se sabia do animal antes dela. */
data class ItemResumoPesagem(
    val brinco: String,
    val peso: Double,
    val anterior: Double?,
    /** Quando foi a pesagem anterior (null = não se sabe). */
    val anteriorEm: Long?
) {
    fun gmd(agora: Long): Double? {
        val ant = anterior ?: return null
        val em = anteriorEm ?: return null
        return gmdEntre(PontoPeso(em, ant), PontoPeso(agora, peso))
    }
}

data class ResumoPesagemLote(
    val lote: String?,
    val quantidade: Int,
    val media: Double,
    val maisLeve: ItemResumoPesagem,
    val maisPesado: ItemResumoPesagem,
    /** Média do ganho por dia de quem tinha pesagem anterior. */
    val gmdMedio: Double?,
    val comGmd: Int,
    /** Bem abaixo da média do lote (10% ou mais), do mais leve ao mais pesado. */
    val abaixoDaMedia: List<ItemResumoPesagem>,
    val em: Long
)

fun resumirPesagem(
    itens: List<ItemResumoPesagem>,
    lote: String?,
    agora: Long = System.currentTimeMillis()
): ResumoPesagemLote? {
    if (itens.isEmpty()) return null
    val media = itens.map { it.peso }.average()
    val gmds = itens.mapNotNull { it.gmd(agora) }
    return ResumoPesagemLote(
        lote = lote,
        quantidade = itens.size,
        media = media,
        maisLeve = itens.minBy { it.peso },
        maisPesado = itens.maxBy { it.peso },
        gmdMedio = gmds.takeIf { it.isNotEmpty() }?.average(),
        comGmd = gmds.size,
        abaixoDaMedia = itens.filter { it.peso <= media * 0.9 }.sortedBy { it.peso },
        em = agora
    )
}

private fun kg(v: Double) = String.format(PT_BR, "%.1f kg", v)

/** As linhas do resumo para a tela. */
fun ResumoPesagemLote.linhas(): List<String> = buildList {
    add("Peso médio: ${kg(media)}")
    add("Mais leve: brinco ${maisLeve.brinco} (${kg(maisLeve.peso)})")
    add("Mais pesado: brinco ${maisPesado.brinco} (${kg(maisPesado.peso)})")
    gmdMedio?.let {
        add("Ganho médio: ${textoGmd(it)}" + if (comGmd < quantidade) " ($comGmd de $quantidade com pesagem anterior)" else "")
    }
    if (abaixoDaMedia.isNotEmpty()) {
        val lista = abaixoDaMedia.take(8).joinToString(", ") { "${it.brinco} (${kg(it.peso)})" } +
                if (abaixoDaMedia.size > 8) " e mais ${abaixoDaMedia.size - 8}" else ""
        add("Bem abaixo da média (10% ou mais): $lista")
    }
}

/** Texto para mandar pelo WhatsApp. */
fun ResumoPesagemLote.textoParaCompartilhar(dataTexto: String): String = buildString {
    append("Pesagem")
    lote?.takeIf { it.isNotBlank() }
        ?.let { append(" · ${br.com.alura.gestbov.data.rotuloEstagio(it)}") }
    append(" · $dataTexto\n")
    append("$quantidade ${if (quantidade == 1) "animal pesado" else "animais pesados"}\n")
    linhas().forEach { append("• $it\n") }
    append("\nEnviado pelo GestBov")
}
