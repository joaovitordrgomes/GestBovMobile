package br.com.alura.gestbov.ui

import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.data.sugereTratamento
import br.com.alura.gestbov.data.tratadaEm
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Quão sério é o aviso: muda a cor da etiqueta. */
enum class NivelAviso { PERIGO, ATENCAO, INFO }

/** Etiqueta mostrada na janela do animal lido pelo bastão. */
data class AvisoAnimal(val texto: String, val nivel: NivelAviso)

/** Mesma janela do filtro "Sem pesagem há 30+ dias" da lista de animais. */
const val DIAS_SEM_PESAR_AVISO = 30

/** Anotação mais antiga que isso não aparece (a menos que ainda peça tratamento). */
private const val DIAS_ANOTACAO_RECENTE = 15

/** Anotação de doente/bicheira sem tratamento continua aparecendo por até esse tempo. */
private const val DIAS_ANOTACAO_SEM_TRATAMENTO = 60

private fun diaMes(millis: Long): String = SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(Date(millis))

/** "2026-12-20" -> "20/12"; formato estranho volta como veio. */
private fun diaMesDaApi(data: String): String {
    val d = data.take(10)
    return if (d.length == 10 && d[4] == '-' && d[7] == '-') "${d.substring(8, 10)}/${d.substring(5, 7)}" else d
}

/**
 * Os avisos do animal, do mais sério para o menos: carência, anotação de doença sem
 * tratamento, dias sem pesar, outras anotações recentes e situação do envio.
 * Função pura (sem tela) para poder ser testada.
 *
 * [carencias]: id na base -> data final (yyyy-MM-dd; "" = sem data).
 * [ultimaPesagem]: brinco em minúsculas -> millis da última pesagem.
 * [anotacoes]: anotações deste animal (qualquer ordem).
 */
fun avisosDoAnimal(
    animal: Animal,
    carencias: Map<String, String>,
    ultimaPesagem: Map<String, Long>,
    anotacoes: List<AnotacaoCampo>,
    eventos: List<Evento>,
    erroEnvio: String? = null,
    agora: Long = System.currentTimeMillis()
): List<AvisoAnimal> {
    val avisos = mutableListOf<AvisoAnimal>()

    // carência: o mais importante (não pode vender nem abater)
    animal.remotoId?.let { id ->
        carencias[id]?.let { ate ->
            avisos += AvisoAnimal(
                if (ate.isBlank()) "Em carência" else "Em carência até ${diaMesDaApi(ate)}",
                NivelAviso.PERIGO
            )
        }
    }

    // anotações: doente/bicheira sem tratamento é sério; o resto só informa
    val dia = TimeUnit.DAYS.toMillis(1)
    val ordenadas = anotacoes.sortedByDescending { it.dataMillis }
    val semTratamento = ordenadas.firstOrNull {
        it.sugereTratamento && agora - it.dataMillis <= DIAS_ANOTACAO_SEM_TRATAMENTO * dia &&
                it.tratadaEm(eventos) == null
    }
    semTratamento?.let {
        avisos += AvisoAnimal(
            "${TipoAnotacao.rotuloDe(it.tipo)} sem tratamento (anotado ${diaMes(it.dataMillis)})",
            NivelAviso.PERIGO
        )
    }

    // pesagem
    val ultima = ultimaPesagem[animal.brinco.trim().lowercase()]
    if (ultima == null) {
        avisos += AvisoAnimal("Nunca pesado", NivelAviso.ATENCAO)
    } else {
        val dias = ((agora - ultima) / dia).toInt().coerceAtLeast(0)
        avisos += when {
            dias >= DIAS_SEM_PESAR_AVISO -> AvisoAnimal("$dias dias sem pesar", NivelAviso.ATENCAO)
            dias == 0 -> AvisoAnimal("Pesado hoje", NivelAviso.INFO)
            dias == 1 -> AvisoAnimal("Pesado ontem", NivelAviso.INFO)
            else -> AvisoAnimal("Pesado há $dias dias", NivelAviso.INFO)
        }
    }

    // outra anotação recente (a de cima, se não for a que já virou aviso)
    ordenadas.firstOrNull { it !== semTratamento && agora - it.dataMillis <= DIAS_ANOTACAO_RECENTE * dia }?.let {
        avisos += AvisoAnimal(
            "Anotação: ${TipoAnotacao.rotuloDe(it.tipo)}" + (if (it.urgente) " (urgente)" else "") +
                    " em ${diaMes(it.dataMillis)}",
            if (it.urgente) NivelAviso.ATENCAO else NivelAviso.INFO
        )
    }

    // cadastro
    when {
        erroEnvio != null -> avisos += AvisoAnimal("Cadastro recusado pela base", NivelAviso.ATENCAO)
        animal.remotoId == null -> avisos += AvisoAnimal("Ainda não enviado para a base", NivelAviso.INFO)
    }

    return avisos.sortedBy { it.nivel.ordinal }
}
