package br.com.alura.gestbov.data

import br.com.alura.gestbov.api.mensagemDaApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/** Manda uma aplicação para a base. Lança [HttpException] se ela recusar e outra exceção se não houver rede. */
fun interface EnviadorAplicacao {
    suspend fun enviar(remotoId: String, aplicacao: AplicacaoPendente)
}

/**
 * A base já tem a aplicação com esta [chave]? (a marca "ref:" vai na observação). Lança exceção se
 * não deu para conferir (sem rede): a aplicação espera na fila.
 */
fun interface ConferidorAplicacao {
    suspend fun jaRegistrada(remotoId: String, chave: String): Boolean
}

/**
 * Envio da fila de aplicações de manejo feitas sem internet ([AplicacaoPendente]). Antes era um
 * trecho do ViewModel; separado (como a [FilaPesagens]) para poder ser testado sem Android, sem
 * rede e sem banco de verdade.
 *
 * Regras:
 *  - envia da mais antiga para a mais nova, com a data e a chave originais;
 *  - sem rede ou base fora do ar: PARA e deixa o resto na fila;
 *  - envio sem resposta fica marcado ([AplicacaoPendente.talvezEnviada]): antes de reenviar,
 *    confere na base ([conferidor]); se já está lá, só tira da fila (não baixa o estoque de novo).
 *    Não deu para conferir: espera, sem reenviar;
 *  - 409 (já existe): confere do mesmo jeito; está na base = sai da fila sem aviso, senão recusa;
 *  - recusa definitiva (produto sem saldo, animal excluído...): sai da fila e avisa ([aoRecusar]);
 *  - animal que ainda não subiu para a base: fica na fila e não trava as outras;
 *  - duas chamadas ao mesmo tempo não enviam em dobro.
 */
class FilaAplicacoes(
    private val dao: AplicacaoPendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorAplicacao,
    private val conferidor: ConferidorAplicacao,
    private val aoRecusar: suspend (aplicacao: AplicacaoPendente, motivo: String) -> Unit
) {
    private val mutex = Mutex()

    suspend fun enviar(fazendaId: String) {
        mutex.withLock {
            for (p in dao.listar(fazendaId)) {
                val animal = buscarAnimal(p.animalId)
                if (animal == null || animal.fazendaId != fazendaId) {
                    recusar(p, "o animal não está mais no rebanho")
                    continue
                }
                val remotoId = animal.remotoId ?: continue // ainda sobe o cadastro; fica para depois

                // Envio anterior ficou sem resposta: a base pode já ter registrado.
                if (p.talvezEnviada && p.chave.isNotBlank()) {
                    val jaRegistrada = conferir(remotoId, p.chave) ?: return@withLock
                    if (jaRegistrada) {
                        dao.excluir(p.id)
                        continue
                    }
                }

                try {
                    enviador.enviar(remotoId, p)
                    dao.excluir(p.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    val codigo = e.code()
                    when {
                        codigoHttpEhConflito(codigo) -> {
                            // 409: ou a base já tem essa aplicação, ou é outro conflito
                            val jaRegistrada = if (p.chave.isBlank()) false
                            else conferir(remotoId, p.chave) ?: return@withLock
                            if (jaRegistrada) dao.excluir(p.id)
                            else recusar(p, e.mensagemDaApi() ?: "erro $codigo")
                        }
                        codigoHttpEhDefinitivo(codigo) -> recusar(p, e.mensagemDaApi() ?: "erro $codigo")
                        else -> {
                            // 5xx / timeout: a base pode ter gravado antes de falhar
                            if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(p.id)
                            return@withLock
                        }
                    }
                } catch (e: Exception) {
                    if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(p.id)
                    return@withLock
                }
            }
        }
    }

    /** true/false = a base respondeu; null = não deu para conferir agora. */
    private suspend fun conferir(remotoId: String, chave: String): Boolean? = try {
        conferidor.jaRegistrada(remotoId, chave)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun recusar(p: AplicacaoPendente, motivo: String) {
        dao.excluir(p.id)
        aoRecusar(p, motivo)
    }
}
