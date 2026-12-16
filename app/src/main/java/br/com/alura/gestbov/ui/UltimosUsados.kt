package br.com.alura.gestbov.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Último lote e último pasto usados (pesagem, conferência, mover animais). No curral o peão
 * quase sempre repete o lote do dia: ele aparece no topo das listas, marcado "último usado",
 * e é um toque só. Fica no celular (sobrevive a fechar o app).
 *
 * Os valores são estados do Compose: a lista reordena sozinha quando mudam.
 */
object UltimosUsados {
    private const val ARQUIVO = "gestbov_ultimos_usados"
    private var prefs: SharedPreferences? = null

    var lote by mutableStateOf<String?>(null)
        private set
    var pasto by mutableStateOf<String?>(null)
        private set

    /** Chamar no onCreate da Activity, antes do setContent (junto com o Aparencia.iniciar). */
    fun iniciar(contexto: Context) {
        if (prefs != null) return
        val p = contexto.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
        prefs = p
        lote = p.getString("lote", null)
        pasto = p.getString("pasto", null)
        produtoId = p.getString("produto", null)
    }

    /** Último produto aplicado (manejo ou ficha): já vem escolhido na próxima aplicação. */
    var produtoId by mutableStateOf<String?>(null)
        private set

    /** Dose usada da última vez com este produto ("" = nunca usado). */
    fun doseDoProduto(id: String?): String? =
        id?.let { prefs?.getString("dose_$it", null) }?.takeIf { it.isNotBlank() }

    /** Via usada da última vez com este produto. */
    fun viaDoProduto(id: String?): String? =
        id?.let { prefs?.getString("via_$it", null) }?.takeIf { it.isNotBlank() }

    /** Aplicou: lembra o produto e a dose (e a via) dele. */
    fun usouProduto(id: String?, dose: String?, via: String? = null) {
        val i = id?.takeIf { it.isNotBlank() } ?: return
        produtoId = i
        prefs?.edit()?.apply {
            putString("produto", i)
            dose?.trim()?.takeIf { it.isNotEmpty() }?.let { putString("dose_$i", it) }
            via?.trim()?.takeIf { it.isNotEmpty() }?.let { putString("via_$i", it) }
        }?.apply()
    }

    fun usouLote(nome: String?) {
        val n = nome?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (n == lote) return
        lote = n
        prefs?.edit()?.putString("lote", n)?.apply()
    }

    fun usouPasto(nome: String?) {
        val n = nome?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (n == pasto) return
        pasto = n
        prefs?.edit()?.putString("pasto", n)?.apply()
    }
}

/** true se [nome] é o [ultimo] usado (sem diferenciar maiúscula/espaço). */
fun ehUltimoUsado(nome: String, ultimo: String?): Boolean =
    ultimo != null && nome.trim().equals(ultimo.trim(), ignoreCase = true)

/** A mesma lista com o último usado em primeiro lugar (se ele estiver nela). */
fun <T> List<T>.comUltimoNoTopo(ultimo: String?, nome: (T) -> String): List<T> {
    if (ultimo.isNullOrBlank()) return this
    val i = indexOfFirst { ehUltimoUsado(nome(it), ultimo) }
    if (i <= 0) return this
    return listOf(this[i]) + take(i) + drop(i + 1)
}

/** Para listas de nomes (lotes e pastos). */
fun List<String>.comUltimoNoTopo(ultimo: String?): List<String> = comUltimoNoTopo(ultimo) { it }
