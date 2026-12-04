package br.com.alura.gestbov.balanca

import java.util.Locale
import kotlin.math.abs

/** Abaixo disso a balança está vazia (o animal saiu) — vale para o filtro e para a tela. */
const val PESO_MINIMO_ANIMAL_KG = 20.0

/** Mudou mais que isso em relação ao peso travado: é outro animal (ou o primeiro ainda subindo). */
const val VARIACAO_OUTRO_ANIMAL_KG = 15.0

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

/** "412,5" (sem a unidade; o número grande do visor). */
fun textoKg(kg: Double): String = String.format(PT_BR, "%.1f", kg)

/** Ganho (ou perda) desde a pesagem anterior: "+14,5 kg", "-3,0 kg", "sem variação"; null = sem anterior. */
fun textoVariacao(anterior: Double?, novo: Double): String? {
    if (anterior == null) return null
    val d = novo - anterior
    return if (abs(d) < 0.05) "sem variação" else String.format(PT_BR, "%+.1f kg", d)
}

/**
 * O peso que a tela guardou (capturado) ainda vale? Deixa de valer quando o animal sai da
 * balança ou quando entra outro (peso muito diferente). Evita gravar o peso do bicho anterior.
 */
fun capturaAindaVale(capturado: Double, aoVivoKg: Double): Boolean =
    aoVivoKg >= PESO_MINIMO_ANIMAL_KG && abs(aoVivoKg - capturado) <= VARIACAO_OUTRO_ANIMAL_KG