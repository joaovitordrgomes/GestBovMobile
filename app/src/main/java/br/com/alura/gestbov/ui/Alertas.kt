package br.com.alura.gestbov.ui

import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.lotesComPesagemIncompleta
import java.text.SimpleDateFormat
import java.util.Locale

/** Quanto o alerta pede de ação. A ordem do enum é a ordem na tela. */
enum class Gravidade {
    /** Dado preso ou envio falhando: precisa de alguém resolver. */
    CRITICA,

    /** Merece atenção, mas o trabalho segue (carência, equipamento caído). */
    ATENCAO,

    /** Só informa (sem internet, aguardando envio): já aparece na faixa de envio. */
    INFO
}

data class AnimalEmCarencia(val animal: Animal, val ate: String?)

data class AlertaCampo(
    val titulo: String,
    val detalhe: String,
    val gravidade: Gravidade,
    /** Alerta de um animal só (abre a ficha). */
    val brinco: String? = null,
    /** Alerta que agrupa vários animais (um botão por brinco). */
    val animais: List<AnimalEmCarencia> = emptyList()
)

/** Alertas que pedem alguma ação: é o número do selo no sino da tela inicial. */
fun List<AlertaCampo>.quePedemAtencao(): Int = count { it.gravidade != Gravidade.INFO }

fun List<AlertaCampo>.temCritico(): Boolean = any { it.gravidade == Gravidade.CRITICA }

/** "2025-12-31" -> "31/12/2025"; qualquer outra coisa volta como veio. */
fun String.dataCarenciaBr(): String = runCatching {
    val entrada = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(this)
    if (entrada == null) this else SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(entrada)
}.getOrDefault(this)

/** Junta tudo o que o app tem a avisar, do mais grave para o menos grave. */
fun montarAlertas(
    animais: List<Animal>,
    carencias: Map<String, String>,
    errosAnimais: Map<Long, String>,
    pendentesAnimais: Int,
    pendentesAplicacoes: Int,
    pendentesPesagens: Int,
    online: Boolean,
    erroSincronizacao: String?,
    bastao: BastaoBluetooth,
    estadoBastao: EstadoBastao,
    balanca: BalancaBluetooth,
    estadoBalanca: EstadoBastao,
    /** Histórico: dele sai a pesagem de lote que ficou incompleta. */
    eventos: List<Evento> = emptyList()
): List<AlertaCampo> {
    val lista = buildList {
        errosAnimais.forEach { (id, motivo) ->
            val animal = animais.firstOrNull { it.id == id }
            add(AlertaCampo("Cadastro recusado na sincronização", motivo, Gravidade.CRITICA, animal?.brinco))
        }
        if (erroSincronizacao != null) {
            add(AlertaCampo("Falha na sincronização", erroSincronizacao, Gravidade.CRITICA))
        }

        if (bastao.disponivel && bastao.enderecoSalvo != null && estadoBastao.status != StatusBastao.CONECTADO) {
            add(
                AlertaCampo(
                    "Bastão RFID desconectado",
                    estadoBastao.mensagem ?: "O bastão salvo não está conectado.",
                    Gravidade.ATENCAO
                )
            )
        }
        if (balanca.disponivel && balanca.enderecoSalvo != null && estadoBalanca.status != StatusBastao.CONECTADO) {
            add(
                AlertaCampo(
                    "Balança desconectada",
                    estadoBalanca.mensagem ?: "A balança salva não está conectada.",
                    Gravidade.ATENCAO
                )
            )
        }

        // carência: um alerta só, com um botão por animal (antes era um card por animal)
        val emCarencia = animais.mapNotNull { animal ->
            val id = animal.remotoId ?: return@mapNotNull null
            if (id in carencias) AnimalEmCarencia(animal, carencias[id]) else null
        }
        if (emCarencia.isNotEmpty()) {
            add(
                AlertaCampo(
                    titulo = if (emCarencia.size == 1) "1 animal em carência" else "${emCarencia.size} animais em carência",
                    detalhe = "Toque no brinco para abrir a ficha.",
                    gravidade = Gravidade.ATENCAO,
                    animais = emCarencia
                )
            )
        }

        // lote que começou a ser pesado e ficou faltando animal
        lotesComPesagemIncompleta(animais, eventos).forEach { u ->
            val n = u.faltam.size
            val dia = SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(java.util.Date(u.diaMillis))
            add(
                AlertaCampo(
                    titulo = "Pesagem incompleta: estágio ${u.lote}",
                    detalhe = "Em $dia pesou ${u.pesados} de ${u.total}. Faltou pesar " +
                            (if (n == 1) "1 animal" else "$n animais") + ": ${u.listaDeFaltantes()}.",
                    gravidade = Gravidade.ATENCAO
                )
            )
        }

        if (!online) {
            add(
                AlertaCampo(
                    "Sem conexão com a internet",
                    "As operações permanecem salvas no aparelho e aguardam sincronização.",
                    Gravidade.INFO
                )
            )
        }
        if (pendentesAnimais + pendentesAplicacoes + pendentesPesagens > 0) {
            val itens = listOfNotNull(
                pendentesAnimais.takeIf { it > 0 }?.let { "$it animais" },
                pendentesAplicacoes.takeIf { it > 0 }?.let { "$it aplicações" },
                pendentesPesagens.takeIf { it > 0 }?.let { "$it pesagens" }
            )
            add(
                AlertaCampo(
                    "Operações aguardando envio",
                    "${itens.joinToString(", ")} aguardando sincronização.",
                    Gravidade.INFO
                )
            )
        }
    }
    // sortedBy é estável: dentro da mesma gravidade a ordem acima é mantida
    return lista.sortedBy { it.gravidade.ordinal }
}

// ===================================================================== dispensar alertas

/**
 * Identifica um alerta para lembrar que o peão o dispensou. Os alertas não ficam guardados: são
 * calculados a partir do estado do app. Então a identidade é o conteúdo:
 *  - alerta que pede ação: gravidade + título + detalhe + brinco. Se a situação muda (outro erro,
 *    mais animais em carência), a assinatura muda e o alerta volta a aparecer;
 *  - alerta só de informação ("sem internet", "aguardando envio"): só gravidade + título, para os
 *    números do texto mudando não o trazerem de volta toda hora.
 */
fun AlertaCampo.assinatura(): String =
    if (gravidade == Gravidade.INFO) "${gravidade.name}|$titulo"
    else "${gravidade.name}|$titulo|$detalhe|${brinco.orEmpty()}"

/** Tira da lista os alertas que o peão dispensou. */
fun List<AlertaCampo>.semDispensados(dispensados: Set<String>): List<AlertaCampo> =
    if (dispensados.isEmpty()) this else filter { it.assinatura() !in dispensados }

/**
 * Esquece os dispensados cujo alerta acabou (o problema foi resolvido). Se o mesmo problema
 * voltar depois, o alerta aparece de novo em vez de continuar escondido para sempre.
 * [atuais] precisa ser a lista COMPLETA, antes de tirar os dispensados.
 */
fun Set<String>.soOsQueAindaExistem(atuais: List<AlertaCampo>): Set<String> {
    val existentes = atuais.mapTo(HashSet()) { it.assinatura() }
    return filterTo(HashSet()) { it in existentes }
}
