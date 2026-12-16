package br.com.alura.gestbov.data

/**
 * Desde dez/2026 o "lote" aparece como **Estágio** nas telas (na API continua /lotes, lote_id e
 * lote_nome). Nome que já começa com "Estágio" (ou com o antigo "Lote") não ganha o prefixo de
 * novo: "Estágio 2" fica "Estágio 2", e não "Estágio Estágio 2".
 */
fun rotuloEstagio(nome: String, minuscula: Boolean = false): String {
    val n = nome.trim()
    val jaTem = listOf("estágio", "estagio", "lote").any { n.startsWith(it, ignoreCase = true) }
    return when {
        jaTem -> n
        minuscula -> "estágio $n"
        else -> "Estágio $n"
    }
}
