package br.com.alura.gestbov.data

import br.com.alura.gestbov.api.mensagemDaApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/** Manda uma pesagem para a base. Lança [HttpException] se ela recusar e outra exceção se não houver rede. */
fun interface EnviadorPesagem {
    suspend fun enviar(remotoId: String, dataMillis: Long, peso: Double, chave: String?)
}

/**
 * A base já tem esta pesagem? Usado depois de um envio sem resposta (ou de um 409) para não
 * duplicar. Lança exceção se não deu para conferir (sem rede): a pesagem espera na fila.
 */
fun interface ConferidorPesagem {
    suspend fun jaRegistrada(remotoId: String, pesagem: PesagemPendente): Boolean
}

/**
 * Envio da fila de pesagens feitas no curral ([PesagemPendente]). Era um trecho privado do
 * ViewModel; separado para poder ser testado sem Android, sem rede e sem banco de verdade.
 *
 * Regras (cada uma tem teste):
 *  - envia da mais antiga para a mais nova, com a data e a chave originais (a chave vai no
 *    Idempotency-Key e é a mesma em todo reenvio);
 *  - sem rede ou base fora do ar: PARA e deixa tudo na fila, na mesma ordem;
 *  - envio que terminou sem resposta fica marcado ([PesagemPendente.talvezEnviada]): antes de
 *    reenviar, confere na base ([conferidor]); se já está lá, só tira da fila. Não deu para
 *    conferir: espera, sem reenviar;
 *  - 409 (já existe): confere do mesmo jeito; está na base = tira da fila sem aviso, senão recusa;
 *  - a base recusar de forma definitiva, ou o animal não existir mais: tira da fila, avisa
 *    ([aoRecusar]) e segue para a próxima;
 *  - animal que ainda não subiu para a base: fica na fila e não trava as outras;
 *  - duas chamadas ao mesmo tempo (pesagem em segundo plano + sincronização) não enviam em dobro.
 */
class FilaPesagens(
    private val dao: PesagemPendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorPesagem,
    private val aoRecusar: suspend (pesagem: PesagemPendente, motivo: String) -> Unit,
    /** Padrão "nunca conferiu": sem conferência a fila se comporta como antes (reenvia). */
    private val conferidor: ConferidorPesagem = ConferidorPesagem { _, _ -> false }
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
                val remotoId = animal.remotoId ?: continue // o cadastro ainda sobe; fica para depois

                // Envio anterior ficou sem resposta: a base pode já ter registrado.
                if (p.talvezEnviada) {
                    val jaRegistrada = conferir(remotoId, p) ?: return // não deu para conferir: espera
                    if (jaRegistrada) {
                        dao.excluir(p.id)
                        continue
                    }
                }

                try {
                    enviador.enviar(remotoId, p.dataMillis, p.peso, p.chave.ifBlank { null })
                    dao.excluir(p.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    val codigo = e.code()
                    when {
                        codigoHttpEhConflito(codigo) -> {
                            // 409: ou a base já tem essa pesagem, ou é outro conflito
                            val jaRegistrada = conferir(remotoId, p) ?: return
                            if (jaRegistrada) dao.excluir(p.id)
                            else recusar(p, e.mensagemDaApi() ?: "erro $codigo")
                        }
                        codigoHttpEhDefinitivo(codigo) -> recusar(p, e.mensagemDaApi() ?: "erro $codigo")
                        else -> {
                            // 5xx / token vencido / sem permissão: tenta de novo depois
                            if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(p.id)
                            return
                        }
                    }
                } catch (e: Exception) {
                    // sem rede ou resposta perdida: continua na fila
                    if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(p.id)
                    return
                }
            }
        }
    }

    /** true/false = a base respondeu; null = não deu para conferir agora. */
    private suspend fun conferir(remotoId: String, p: PesagemPendente): Boolean? = try {
        conferidor.jaRegistrada(remotoId, p)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun recusar(p: PesagemPendente, motivo: String) {
        dao.excluir(p.id)
        aoRecusar(p, motivo)
    }
}
