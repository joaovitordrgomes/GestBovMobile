package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** Fornecedor como a base devolve. */
data class ParceiroRemoto(val id: String, val nome: String)

/**
 * Tolerante como o resto do sanitário: a base pode mandar lista pura ou
 * {items: [...]}; parceiro inativo não entra.
 */
fun JsonElement.paraParceiros(): List<ParceiroRemoto> {
    val lista: List<JsonObject> = when {
        isJsonArray -> asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
        isJsonObject -> {
            val o = asJsonObject
            listOf("items", "itens", "data", "parceiros", "results")
                .firstNotNullOfOrNull { c -> o.get(c)?.takeIf { it.isJsonArray } }
                ?.asJsonArray?.filter { it.isJsonObject }?.map { it.asJsonObject }
                ?: emptyList()
        }
        else -> emptyList()
    }
    return lista.mapNotNull { o ->
        val ativo = o.get("ativo")
        if (ativo != null && ativo.isJsonPrimitive && ativo.asJsonPrimitive.isBoolean && !ativo.asBoolean) {
            return@mapNotNull null
        }
        val id = o.get("id")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val nome = o.get("nome")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        ParceiroRemoto(id, nome)
    }
}

/**
 * Só os nomes de uma lista da base (ex.: protocolos), sem repetir: aceita lista pura
 * ou {items: [...]}; ignora inativos e apagados (deleted_at preenchido).
 */
fun JsonElement.paraNomes(): List<String> {
    val lista: List<JsonObject> = when {
        isJsonArray -> asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
        isJsonObject -> {
            val o = asJsonObject
            listOf("items", "itens", "data", "protocolos", "results")
                .firstNotNullOfOrNull { c -> o.get(c)?.takeIf { it.isJsonArray } }
                ?.asJsonArray?.filter { it.isJsonObject }?.map { it.asJsonObject }
                ?: emptyList()
        }
        else -> emptyList()
    }
    return lista.mapNotNull { o ->
        val ativo = o.get("ativo")
        if (ativo != null && ativo.isJsonPrimitive && ativo.asJsonPrimitive.isBoolean && !ativo.asBoolean) {
            return@mapNotNull null
        }
        if (o.get("deleted_at")?.let { !it.isJsonNull } == true) return@mapNotNull null
        listOf("nome", "name", "titulo")
            .firstNotNullOfOrNull { c -> o.get(c)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() } }
    }.distinctBy { it.lowercase() }
}

/** Protocolo como a base devolve: o id é o que vai no cadastro do animal. */
data class ProtocoloRemoto(val id: String, val nome: String)

/** Protocolos ativos (lista pura ou {items: [...]}); ignora inativos, apagados e sem id. */
fun JsonElement.paraProtocolos(): List<ProtocoloRemoto> {
    val lista: List<JsonObject> = when {
        isJsonArray -> asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
        isJsonObject -> {
            val o = asJsonObject
            listOf("items", "itens", "data", "protocolos", "results")
                .firstNotNullOfOrNull { c -> o.get(c)?.takeIf { it.isJsonArray } }
                ?.asJsonArray?.filter { it.isJsonObject }?.map { it.asJsonObject }
                ?: emptyList()
        }
        else -> emptyList()
    }
    return lista.mapNotNull { o ->
        val ativo = o.get("ativo")
        if (ativo != null && ativo.isJsonPrimitive && ativo.asJsonPrimitive.isBoolean && !ativo.asBoolean) {
            return@mapNotNull null
        }
        if (o.get("deleted_at")?.let { !it.isJsonNull } == true) return@mapNotNull null
        val id = o.get("id")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val nome = listOf("nome", "name", "titulo")
            .firstNotNullOfOrNull { c -> o.get(c)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() } }
            ?: return@mapNotNull null
        ProtocoloRemoto(id, nome)
    }.distinctBy { it.nome.lowercase() }
}
