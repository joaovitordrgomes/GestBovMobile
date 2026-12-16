package br.com.alura.gestbov.data

/** Um lote para escolher na pesagem: o nome como está cadastrado e quantos animais tem. */
data class LoteResumo(val nome: String, val quantidade: Int)

/** Lote em branco não conta: animal sem lote só pode ser pesado avulso. */
fun mesmoLote(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

/** Lotes que têm animal, em ordem alfabética (o nome vem do primeiro animal, sem espaços sobrando). */
fun lotesParaPesagem(animais: List<Animal>): List<LoteResumo> =
    animais
        .map { it.lote.trim() }
        .filter { it.isNotEmpty() }
        .groupBy { it.lowercase() }
        .map { (_, nomes) -> LoteResumo(nome = nomes.first(), quantidade = nomes.size) }
        .sortedBy { it.nome.lowercase() }

/**
 * Situação de um lote durante a sessão de pesagem: quantos já foram pesados e quais faltam.
 * [faltam] vem na mesma ordem da lista de animais do app (brinco curto antes do longo: 2, 10, 100).
 */
data class ConferenciaLote(
    val lote: String,
    val total: Int,
    val pesados: Int,
    val faltam: List<String>
) {
    val completo: Boolean get() = total > 0 && faltam.isEmpty()

    /** "pesou 45 de 48; faltam 1033, 1041, 1052" — [maximo] brincos, o resto vira "e mais N". */
    fun resumo(maximo: Int = MAXIMO_BRINCOS_NO_TEXTO): String {
        if (total == 0) return "estágio sem animais"
        val base = "pesou $pesados de $total"
        return when {
            faltam.isEmpty() -> "$base; estágio completo"
            faltam.size == 1 -> "$base; falta ${faltam.first()}"
            else -> "$base; faltam ${listaDeFaltantes(maximo)}"
        }
    }

    /** "1033, 1041, 1052" ou "1033, 1041 e mais 7"; vazio se ninguém falta. */
    fun listaDeFaltantes(maximo: Int = MAXIMO_BRINCOS_NO_TEXTO): String {
        val mostrar = maximo.coerceAtLeast(1)
        if (faltam.size <= mostrar) return faltam.joinToString(", ")
        return faltam.take(mostrar).joinToString(", ") + " e mais ${faltam.size - mostrar}"
    }

    companion object {
        const val MAXIMO_BRINCOS_NO_TEXTO = 12
    }
}

/** Chave para comparar brincos sem se importar com espaços e maiúsculas. */
fun chaveBrinco(brinco: String): String = brinco.trim().lowercase()

/**
 * Brincos que já têm pesagem gravada no histórico no dia de [agora] (do primeiro ao último
 * milissegundo do dia, no fuso do aparelho). É o que permite reconstruir a conferência do lote
 * depois de o app fechar: a lista da tela se perde, mas cada pesagem já virou um [Evento].
 */
fun brincosPesadosNoDia(
    eventos: List<Evento>,
    agora: Long = System.currentTimeMillis(),
    fuso: java.util.TimeZone = java.util.TimeZone.getDefault()
): Set<String> {
    val cal = java.util.Calendar.getInstance(fuso).apply {
        timeInMillis = agora
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val inicio = cal.timeInMillis
    cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
    val fim = cal.timeInMillis // exclusivo
    return eventos.asSequence()
        .filter { it.ehPesagemRegistrada() && it.dataHora in inicio until fim }
        .map { chaveBrinco(it.brinco) }
        .toSet()
}

/**
 * Confere o [lote] contra os animais já pesados: os da sessão da tela ([pesadosIds] = ids locais)
 * e os que já têm pesagem gravada hoje ([brincosPesados], de [brincosPesadosNoDia]).
 * Só conta animal que ainda está no lote: quem foi pesado e depois trocou de lote não entra.
 */
fun conferirLote(
    animais: List<Animal>,
    lote: String,
    pesadosIds: Set<Long>,
    brincosPesados: Set<String> = emptySet()
): ConferenciaLote {
    val doLote = animais
        .filter { mesmoLote(it.lote, lote) }
        .sortedWith(compareBy<Animal>({ it.brinco.length }, { it.brinco.lowercase() }))
    val faltam = doLote
        .filter { it.id !in pesadosIds && chaveBrinco(it.brinco) !in brincosPesados }
        .map { it.brinco }
    return ConferenciaLote(
        lote = lote.trim(),
        total = doLote.size,
        pesados = doLote.size - faltam.size,
        faltam = faltam
    )
}

/** Pesagem que realmente entrou (o histórico também guarda "Pesagem NÃO registrada: …", que não conta). */
fun Evento.ehPesagemRegistrada(): Boolean =
    tipo == TipoEvento.PESAGEM && !titulo.startsWith("Pesagem NÃO", ignoreCase = true)

/** "450,5 kg (antes: 440 kg)" -> 450.5; null se o texto não começar com um peso. */
fun pesoDoDetalhe(detalhe: String?): Double? {
    val m = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*kg""", RegexOption.IGNORE_CASE).find(detalhe.orEmpty()) ?: return null
    return m.groupValues[1].replace(',', '.').toDoubleOrNull()
}

/**
 * Como terminou a última pesagem de um lote: em que dia foi, quantos animais pesaram, quem ficou
 * faltando e o peso médio de quem foi pesado. [completa] = ninguém faltou.
 */
data class UltimaPesagemLote(
    val lote: String,
    /** Primeiro milissegundo do dia da pesagem (fuso do aparelho). */
    val diaMillis: Long,
    val total: Int,
    val pesados: Int,
    val faltam: List<String>,
    val pesoMedio: Double?,
    /** Brincos (em [chaveBrinco]) pesados naquele dia: serve para retomar a pesagem de onde parou. */
    val brincosPesados: Set<String> = emptySet()
) {
    val completa: Boolean get() = total > 0 && faltam.isEmpty()

    /** "1033, 1041 e mais 7"; vazio se ninguém falta. */
    fun listaDeFaltantes(maximo: Int = ConferenciaLote.MAXIMO_BRINCOS_NO_TEXTO): String {
        val mostrar = maximo.coerceAtLeast(1)
        if (faltam.size <= mostrar) return faltam.joinToString(", ")
        return faltam.take(mostrar).joinToString(", ") + " e mais ${faltam.size - mostrar}"
    }
}

/**
 * A última pesagem do [lote]: o dia mais recente em que algum animal do lote foi pesado.
 * Compara com os animais que estão no lote agora (menos os cadastrados depois daquele dia).
 * Devolve null se o lote nunca foi pesado. Só usa pesagens gravadas no histórico, então
 * "finalizei e salvei" fecha a pesagem; o que ficou só na tela (sem salvar) não conta.
 */
fun ultimaPesagemDoLote(
    animais: List<Animal>,
    lote: String,
    eventos: List<Evento>,
    fuso: java.util.TimeZone = java.util.TimeZone.getDefault()
): UltimaPesagemLote? {
    val doLote = animais.filter { mesmoLote(it.lote, lote) }
    if (doLote.isEmpty()) return null
    val chaves = doLote.map { chaveBrinco(it.brinco) }.toSet()
    val pesagens = eventos.filter { it.ehPesagemRegistrada() && chaveBrinco(it.brinco) in chaves }
    if (pesagens.isEmpty()) return null

    val cal = java.util.Calendar.getInstance(fuso).apply {
        timeInMillis = pesagens.maxOf { it.dataHora }
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val inicio = cal.timeInMillis
    cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
    val fim = cal.timeInMillis

    // última pesagem de cada animal naquele dia
    val doDia = pesagens
        .filter { it.dataHora in inicio until fim }
        .groupBy { chaveBrinco(it.brinco) }
        .mapValues { (_, l) -> l.maxByOrNull { it.dataHora }!! }

    val esperados = doLote
        .filter { it.criadoEm < fim }
        .sortedWith(compareBy<Animal>({ it.brinco.length }, { it.brinco.lowercase() }))
    val faltam = esperados.filter { chaveBrinco(it.brinco) !in doDia }.map { it.brinco }
    val pesos = esperados.mapNotNull { a ->
        val ev = doDia[chaveBrinco(a.brinco)] ?: return@mapNotNull null
        pesoDoDetalhe(ev.detalhe) ?: a.pesoAtual
    }
    return UltimaPesagemLote(
        lote = lote.trim(),
        diaMillis = inicio,
        total = esperados.size,
        pesados = esperados.size - faltam.size,
        faltam = faltam,
        pesoMedio = pesos.takeIf { it.isNotEmpty() }?.average(),
        brincosPesados = doDia.keys
    )
}

/**
 * Lotes cuja última pesagem ficou pela metade, pesagens mais recentes primeiro.
 * Só entram as de até [diasMaximo] dias atrás (pesagem parcial antiga não vira alerta eterno).
 */
fun lotesComPesagemIncompleta(
    animais: List<Animal>,
    eventos: List<Evento>,
    agora: Long = System.currentTimeMillis(),
    diasMaximo: Int = 7
): List<UltimaPesagemLote> {
    val limite = agora - diasMaximo * 24L * 60 * 60 * 1000
    return lotesParaPesagem(animais)
        .mapNotNull { ultimaPesagemDoLote(animais, it.nome, eventos) }
        .filter { !it.completa && it.pesados > 0 && it.diaMillis + 24L * 60 * 60 * 1000 > limite }
        .sortedByDescending { it.diaMillis }
}
