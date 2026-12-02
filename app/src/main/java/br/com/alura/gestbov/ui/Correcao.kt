package br.com.alura.gestbov.ui

import br.com.alura.gestbov.api.ehRecusaDeEstoque

/** Campo da edição do animal que o "Corrigir" abre já com o cursor. */
enum class CampoAnimal { BRINCO, RFID, SISBOV, PROTOCOLO, PESO, NASCIMENTO, LOTE, PASTO }

/**
 * Descobre, pelo texto do motivo da recusa, qual campo corrigir.
 * Protocolo/estoque ganha sempre; nos demais vale a palavra que aparece PRIMEIRO
 * ("o RFID X já é do brinco Y" -> RFID; "confira o brinco e o RFID" -> brinco).
 * Null = não deu para saber: a edição abre no topo.
 */
fun campoDoErro(motivo: String?): CampoAnimal? {
    if (motivo.isNullOrBlank()) return null
    val m = motivo.lowercase()
    if (m.ehRecusaDeEstoque() || "protocolo" in m) return CampoAnimal.PROTOCOLO
    return listOf(
        "rfid" to CampoAnimal.RFID,
        "brinco" to CampoAnimal.BRINCO,
        "sisbov" to CampoAnimal.SISBOV,
        "peso" to CampoAnimal.PESO,
        "nascimento" to CampoAnimal.NASCIMENTO,
        "data" to CampoAnimal.NASCIMENTO,
        "lote" to CampoAnimal.LOTE,
        "pasto" to CampoAnimal.PASTO
    )
        .mapNotNull { (palavra, campo) -> m.indexOf(palavra).takeIf { it >= 0 }?.let { it to campo } }
        .minByOrNull { it.first }
        ?.second
}

/** Recusa que some se o animal for enviado sem o protocolo de entrada. */
fun erroDeProtocolo(motivo: String?): Boolean = campoDoErro(motivo) == CampoAnimal.PROTOCOLO
