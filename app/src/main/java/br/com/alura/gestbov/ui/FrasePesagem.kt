package br.com.alura.gestbov.ui

import br.com.alura.gestbov.balanca.textoKg

// ------------------------------------------------------------------ o que a voz diz

/**
 * Brinco só com números e curto ("1234") é falado como número, do jeito que o peão fala.
 * Brinco longo (SISBOV de 15 dígitos) viraria um número gigante: sai dígito por dígito.
 */
fun brincoParaFala(brinco: String): String {
    val b = brinco.trim()
    val soNumeros = b.isNotEmpty() && b.all { it.isDigit() }
    return if (soNumeros && b.length > DIGITOS_FALADOS_COMO_NUMERO) b.toList().joinToString(" ") else b
}

private const val DIGITOS_FALADOS_COMO_NUMERO = 6

/** "brinco 1234, 412 quilos" (412,5 vira "412,5 quilos"; 412,0 vira "412 quilos"). */
fun frasePesagem(brinco: String, kg: Double): String {
    val numero = textoKg(kg).removeSuffix(",0")
    return "brinco ${brincoParaFala(brinco)}, $numero quilos"
}

// ------------------------------------------------------------ manejo sanitário

private fun animais(n: Int) = if (n == 1) "1 animal" else "$n animais"

/** Leitura que entrou na lista: "brinco 1234, 3 lidos". */
fun fraseAnimalLido(brinco: String, totalLidos: Int): String =
    "brinco ${brincoParaFala(brinco)}, $totalLidos ${if (totalLidos == 1) "lido" else "lidos"}"

/** Mesmo animal lido de novo. [brinco] null = código que não é de nenhum animal cadastrado. */
fun fraseJaLido(brinco: String?): String =
    if (brinco != null) "brinco ${brincoParaFala(brinco)}, já foi lido" else "Já foi lido"

/** O código (muitas vezes um RFID longo) não é falado: só o aviso. */
fun fraseNaoCadastrado(): String = "Atenção, animal não cadastrado"

/** Começo da contagem para desfazer, antes de enviar a aplicação. */
fun fraseAplicando(produto: String?, total: Int): String =
    "Aplicando ${produto?.trim()?.takeIf { it.isNotEmpty() } ?: "o produto"} em ${animais(total)}"

fun fraseSemSaldo(): String = "Atenção, o estoque vai ficar negativo nesta aplicação"

/** Fim do envio: [aplicados] inclui os que ficaram salvos no aparelho; [falhas] não foram aplicados. */
fun fraseResultadoAplicacao(aplicados: Int, falhas: Int): String =
    if (falhas == 0) "Aplicação concluída em ${animais(aplicados)}"
    else "Atenção, ${if (falhas == 1) "1 animal não foi aplicado" else "$falhas animais não foram aplicados"}. " +
        "Aplicado em $aplicados"

// ----------------------------------------------------------------------- animais

/**
 * Animal aberto pelo bastão: "brinco 1234, novilha, lote 3, 412 quilos". Se estiver em carência,
 * o aviso vai no fim. Campos vazios são pulados.
 */
fun fraseAnimalAberto(
    brinco: String,
    categoria: String,
    lote: String,
    pesoKg: Double?,
    emCarencia: Boolean
): String {
    val partes = buildList {
        add("brinco ${brincoParaFala(brinco)}")
        categoria.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        lote.trim().takeIf { it.isNotEmpty() }?.let {
            // o nome do lote já pode começar com "Lote" ("Lote 3"): não repete a palavra
            add(if (it.startsWith("lote", ignoreCase = true)) it else "lote $it")
        }
        if (pesoKg != null && pesoKg > 0) add("${textoKg(pesoKg).removeSuffix(",0")} quilos")
    }
    val base = partes.joinToString(", ")
    return if (emCarencia) "$base. Atenção, animal em carência" else base
}
