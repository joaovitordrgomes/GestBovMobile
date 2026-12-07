package br.com.alura.gestbov.campo

import br.com.alura.gestbov.bastao.StatusBastao

/**
 * Texto do aviso fixo enquanto o bastão ou a balança estão em uso. null = nenhum dos dois:
 * o serviço não precisa existir.
 */
fun textoServicoCampo(bastao: StatusBastao, balanca: StatusBastao): String? {
    val partes = buildList {
        when (bastao) {
            StatusBastao.CONECTADO -> add("Bastão conectado")
            StatusBastao.CONECTANDO -> add("Conectando o bastão")
            StatusBastao.RECONECTANDO -> add("Reconectando o bastão")
            else -> Unit
        }
        when (balanca) {
            StatusBastao.CONECTADO -> add("Balança conectada")
            StatusBastao.CONECTANDO -> add("Conectando a balança")
            StatusBastao.RECONECTANDO -> add("Reconectando a balança")
            else -> Unit
        }
    }
    return partes.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
