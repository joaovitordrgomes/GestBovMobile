package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject

// =============================================================== modelos da ficha

/** Produto do estoque que pode ser aplicado (medicamento, vacina, vermífugo). */
data class ItemSanitario(
    val id: String,
    val nome: String,
    val categoria: String?,
    /** Unidade em que a dose é digitada (ex.: ml), já convertida pelo fator. */
    val unidadeAplicacao: String,
    val carenciaDias: Int?,
    /** Saldo na unidade de aplicação (quantidade × fator). Null = a base não informou. */
    val saldoAplicacao: Double?
)

data class AplicacaoSanitaria(
    val id: String?,
    val data: String?,          // yyyy-MM-dd
    val produto: String,
    val dose: Double?,
    val unidade: String?,
    val carenciaAte: String?,   // yyyy-MM-dd
    val observacao: String?,
    val registradoPor: String?
)

/** O que a ficha mostra e o aparelho (Room) não guarda. */
data class DetalheAnimal(
    val emCarencia: Boolean?,
    val carenciaAte: String?,
    val fornecedor: String?,
    val dataEntrada: String?,
    val pesoEntrada: Double?,
    val status: String?
)

private val CATEGORIAS_SANITARIAS = setOf("medicamento", "vacina", "vermifugo")

// ================================================================ JSON tolerante
// A base às vezes devolve lista pura, às vezes {items: [...]}; números podem vir
// como string ("452.50"). Estes helpers lidam com isso num lugar só.

private fun JsonElement?.objetos(): List<JsonObject> {
    if (this == null || isJsonNull) return emptyList()
    if (isJsonArray) return asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
    if (isJsonObject) {
        val o = asJsonObject
        for (chave in listOf("items", "itens", "data", "aplicacoes", "results")) {
            val v = o.get(chave)
            if (v != null && v.isJsonArray) return v.objetos()
        }
    }
    return emptyList()
}

private fun JsonObject.texto(vararg chaves: String): String? {
    for (c in chaves) {
        val v = get(c) ?: continue
        if (v.isJsonPrimitive) return v.asString.trim().takeIf { it.isNotEmpty() }
    }
    return null
}

private fun JsonObject.numero(vararg chaves: String): Double? {
    for (c in chaves) {
        val v = get(c) ?: continue
        if (!v.isJsonPrimitive) continue
        val p = v.asJsonPrimitive
        val n = if (p.isNumber) p.asDouble else p.asString.replace(',', '.').toDoubleOrNull()
        if (n != null) return n
    }
    return null
}

private fun JsonObject.logico(chave: String): Boolean? {
    val v = get(chave) ?: return null
    return if (v.isJsonPrimitive && v.asJsonPrimitive.isBoolean) v.asBoolean else null
}

private fun JsonObject.filho(chave: String): JsonObject? =
    get(chave)?.takeIf { it.isJsonObject }?.asJsonObject

// ===================================================================== mapeadores

fun JsonElement.paraItensSanitarios(): List<ItemSanitario> = objetos()
    .filter { it.logico("ativo") != false }
    .mapNotNull { o ->
        val id = o.texto("id") ?: return@mapNotNull null
        val categoria = o.texto("categoria")?.lowercase()
        // sem categoria: deixa aparecer (melhor que esconder um produto válido)
        if (categoria != null && categoria !in CATEGORIAS_SANITARIAS) return@mapNotNull null
        val fator = o.numero("fator_aplicacao") ?: 1.0
        ItemSanitario(
            id = id,
            nome = o.texto("nome") ?: "Produto",
            categoria = categoria,
            unidadeAplicacao = o.texto("unidade_aplicacao", "unidade") ?: "",
            carenciaDias = o.numero("carencia_dias")?.toInt(),
            saldoAplicacao = o.numero("saldo_aplicacao")
                ?: o.numero("quantidade")?.let { it * fator }
        )
    }
    .sortedBy { it.nome.lowercase() }

fun JsonElement.paraAplicacoes(): List<AplicacaoSanitaria> = objetos()
    // exclusão lógica: aplicação excluída não aparece (nem conta para carência)
    .filter { it.logico("excluido") != true && it.texto("excluido_em") == null }
    .map { o ->
        val item = o.filho("item")
        AplicacaoSanitaria(
            id = o.texto("id"),
            data = o.texto("data", "data_aplicacao")?.take(10),
            produto = o.texto("item_nome", "nome_item", "produto")
                ?: item?.texto("nome") ?: "Produto",
            dose = o.numero("dose"),
            unidade = o.texto("unidade_aplicacao", "unidade")
                ?: item?.texto("unidade_aplicacao", "unidade"),
            carenciaAte = o.texto("carencia_ate")?.take(10),
            observacao = o.texto("observacao"),
            registradoPor = o.texto("registrado_por_nome")
        )
    }
    // yyyy-MM-dd ordena certo como texto: mais recente em cima
    .sortedByDescending { it.data.orEmpty() }

fun JsonElement.paraDetalheAnimal(): DetalheAnimal? {
    if (!isJsonObject) return null
    val o = asJsonObject.let { it.filho("animal") ?: it }
    return DetalheAnimal(
        emCarencia = o.logico("em_carencia"),
        carenciaAte = o.texto("carencia_ate")?.take(10),
        fornecedor = o.texto("parceiro_nome", "fornecedor_nome", "fornecedor")
            ?: o.filho("parceiro")?.texto("nome")
            ?: o.filho("fornecedor")?.texto("nome"),
        dataEntrada = o.texto("data_entrada")?.take(10),
        pesoEntrada = o.numero("peso_entrada"),
        status = o.texto("status", "situacao")
    )
}
