package br.com.alura.gestbov.api

/**
 * Recusa decidida no próprio app, antes de chamar a base (ex.: o protocolo escolhido
 * não existe mais lá). Tratada como a recusa da base: o animal fica no celular com o motivo.
 */
class RecusaLocal(mensagem: String) : Exception(mensagem)

private val PALAVRAS_ESTOQUE = listOf("estoque", "saldo", "insuficiente")

/** A base recusou por falta de produto para o protocolo de entrada? */
fun String.ehRecusaDeEstoque(): Boolean {
    val m = lowercase()
    return PALAVRAS_ESTOQUE.any { it in m }
}

/** Motivo de recusa por estoque, já dizendo o que fazer. */
fun motivoSemEstoque(protocolo: String, detalheBase: String?): String =
    "não há estoque para aplicar o protocolo \"$protocolo\"" +
            (detalheBase?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") +
            ". Dê entrada no produto no site, troque o protocolo ou envie sem protocolo."