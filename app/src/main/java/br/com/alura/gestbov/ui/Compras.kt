package br.com.alura.gestbov.ui

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken

/**
 * Compra do site (site > Compras), só com o que o curral precisa: sem valores em R$.
 * É a primeira etapa do cadastro de animais comprados: o escritório lança a compra e o
 * curral cadastra os animais dela, com o "faltam X". O preço de cada animal a base calcula.
 */
data class CompraResumo(
    val id: String,
    /** Número da compra na fazenda (aparece como CP-0012). */
    val numero: Int?,
    /** yyyy-MM-dd */
    val data: String?,
    val fornecedor: String?,
    /** Por cabeça, por kg ou por arroba (texto da base). */
    val formaPreco: String?,
    /** Quantos animais a compra deve ter (null = não informado). */
    val prevista: Int?,
    /** Já cadastrados na base, de qualquer lugar (site, outros celulares); excluídos não contam. */
    val cadastrados: Int,
    /** Peso total comprado (kg), para a quebra de transporte. null = a base não mandou. */
    val pesoTotal: Double? = null
) {
    val rotulo: String get() = numero?.let { "CP-" + it.toString().padStart(4, '0') } ?: "Compra"

    /** Preço por kg ou por @: o custo sai do peso de entrada, então o peso é obrigatório. */
    val exigePeso: Boolean
        get() = formaPreco?.lowercase()?.let { "kg" in it || "arroba" in it || "@" in it } == true

    /** Data da compra em dd/MM. */
    val dataCurta: String?
        get() = data?.take(10)?.takeIf { it.length == 10 }?.let { "${it.substring(8, 10)}/${it.substring(5, 7)}" }

    /** Quantos faltam somando os que ainda estão só neste celular. null = sem previsão. */
    fun faltam(noCelular: Int): Int? = prevista?.let { (it - cadastrados - noCelular).coerceAtLeast(0) }

    /** Passou da quantidade prevista (a base só avisa, não bloqueia). */
    fun acimaDoPrevisto(noCelular: Int): Boolean = prevista != null && cadastrados + noCelular > prevista

    /**
     * Ainda recebe animais? A compra não tem "fechar" na base hoje: some da lista quando chega no
     * previsto. Sem previsão, aparece por 90 dias depois da data da compra.
     */
    fun aberta(noCelular: Int, hoje: String): Boolean = when {
        prevista != null -> cadastrados + noCelular < prevista
        data == null -> true
        else -> diasEntre(data.take(10), hoje) <= DIAS_COMPRA_SEM_PREVISAO
    }
}

private const val DIAS_COMPRA_SEM_PREVISAO = 90

private fun diasEntre(de: String, ate: String): Long = runCatching {
    val f = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    ((f.parse(ate)!!.time - f.parse(de)!!.time) / 86_400_000L)
}.getOrDefault(0L)

/** Aceita lista pura ou página ({items: [...]}); campos que faltam ficam null. */
fun JsonElement.paraCompras(): List<CompraResumo> {
    val lista = when {
        isJsonArray -> asJsonArray
        isJsonObject && asJsonObject.get("items")?.isJsonArray == true -> asJsonObject.getAsJsonArray("items")
        else -> return emptyList()
    }
    fun JsonObject.texto(nome: String): String? =
        get(nome)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() }
    fun JsonObject.decimal(nome: String): Double? =
        get(nome)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() }
            ?.takeIf { it > 0.0 }
    fun JsonObject.inteiro(nome: String): Int? =
        get(nome)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
    return lista.mapNotNull { el ->
        val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        val id = o.texto("id") ?: return@mapNotNull null
        if (o.texto("deleted_at") != null) return@mapNotNull null
        val fornecedorObj = o.get("fornecedor")?.takeIf { it.isJsonObject }?.asJsonObject
        CompraResumo(
            id = id,
            numero = o.inteiro("numero"),
            data = o.texto("data"),
            fornecedor = o.texto("fornecedor_nome") ?: fornecedorObj?.texto("nome") ?: o.texto("parceiro_nome"),
            formaPreco = o.texto("forma_preco"),
            prevista = o.inteiro("quantidade_prevista"),
            cadastrados = o.inteiro("quantidade_animais") ?: 0,
            pesoTotal = listOf("peso_total", "peso_total_kg", "peso_compra", "peso_kg")
                .firstNotNullOfOrNull { o.decimal(it) }
        )
    }.sortedWith(compareByDescending<CompraResumo> { it.data.orEmpty() }.thenByDescending { it.numero ?: 0 })
}

/** Última lista de compras guardada no celular: no curral não tem internet. */
object CacheCompras {
    private const val ARQUIVO = "gestbov_compras"
    private val tipo = object : TypeToken<List<CompraResumo>>() {}.type

    fun ler(contexto: Context, fazendaId: String): List<CompraResumo> = runCatching {
        val json = contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).getString(fazendaId, null)
            ?: return emptyList()
        Gson().fromJson<List<CompraResumo>>(json, tipo).orEmpty()
    }.getOrDefault(emptyList())

    fun guardar(contexto: Context, fazendaId: String, compras: List<CompraResumo>) {
        contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit()
            .putString(fazendaId, Gson().toJson(compras)).apply()
    }

    fun apagar(contexto: Context, fazendaId: String) {
        contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit().remove(fazendaId).apply()
    }
}
