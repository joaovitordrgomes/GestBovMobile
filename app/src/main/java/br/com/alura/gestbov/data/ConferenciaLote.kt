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
        if (total == 0) return "lote sem animais"
        val base = "pesou $pesados de $total"
        return when {
            faltam.isEmpty() -> "$base; lote completo"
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

/**
 * Confere o [lote] contra os animais já pesados nesta sessão ([pesadosIds] = ids locais).
 * Só conta animal que ainda está no lote: quem foi pesado e depois trocou de lote não entra.
 */
fun conferirLote(animais: List<Animal>, lote: String, pesadosIds: Set<Long>): ConferenciaLote {
    val doLote = animais
        .filter { mesmoLote(it.lote, lote) }
        .sortedWith(compareBy<Animal>({ it.brinco.length }, { it.brinco.lowercase() }))
    val faltam = doLote.filter { it.id !in pesadosIds }.map { it.brinco }
    return ConferenciaLote(
        lote = lote.trim(),
        total = doLote.size,
        pesados = doLote.size - faltam.size,
        faltam = faltam
    )
}
