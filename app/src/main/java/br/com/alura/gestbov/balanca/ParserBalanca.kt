package br.com.alura.gestbov.balanca

/**
 * Uma linha do KM-3 Plus, já interpretada. [status] é o "(00)" que a balança manda
 * depois do peso: guardado como veio, sem interpretar (ainda não se sabe o que significa).
 */
data class LeituraBalanca(val kg: Double, val status: String)

// "6340.0kg(00)": número, "kg", e o status entre parênteses. Aceita vírgula decimal,
// espaços e maiúsculas por garantia ("6340,5 KG (00)").
private val FORMATO = Regex(
    """^(-?\d{1,6}(?:[.,]\d{1,3})?)\s*kg\s*\(([^)]*)\)$""",
    RegexOption.IGNORE_CASE
)

/**
 * Camada 2 da balança — validação. Recebe uma linha completa (vinda do [br.com.alura.gestbov.bastao.LeitorLinhas],
 * que serve igual: a balança também manda um fluxo de bytes terminado em \r/\n)
 * e devolve o peso, ou null se a linha não for uma leitura (lixo, menu, linha cortada).
 *
 * Não limita o peso máximo: isso é regra do app (PESO_MAXIMO_KG), não do protocolo.
 */
fun extrairPesoBalanca(linha: String): LeituraBalanca? {
    val m = FORMATO.matchEntire(linha.trim()) ?: return null
    val kg = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
    return LeituraBalanca(kg, m.groupValues[2].trim())
}