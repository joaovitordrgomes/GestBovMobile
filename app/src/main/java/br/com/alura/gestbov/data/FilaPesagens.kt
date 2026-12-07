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
 * Erro 4xx em que repetir o envio não adianta (animal excluído, dado inválido...): a pesagem sai da
 * fila. 401 (token vencido), 408 (tempo esgotado) e 429 (muitas chamadas) passam depois de um
 * tempo, então ficam. 5xx também fica: a base está fora do ar.
 */
fun codigoHttpEhDefinitivo(codigo: Int): Boolean =
    codigo in 400..499 && codigo != 401 && codigo != 408 && codigo != 429

/**
 * Envio da fila de pesagens feitas no curral ([PesagemPendente]). Era um trecho privado do
 * ViewModel; separado para poder ser testado sem Android, sem rede e sem banco de verdade.
 *
 * Regras (cada uma tem teste):
 *  - envia da mais antiga para a mais nova, com a data e a chave originais (a chave vai no
 *    Idempotency-Key e é a mesma em todo reenvio);
 *  - sem rede ou base fora do ar: PARA e deixa tudo na fila, na mesma ordem;
 *  - a base recusar de forma definitiva, ou o animal não existir mais: tira da fila, avisa
 *    ([aoRecusar]) e segue para a próxima;
 *  - animal que ainda não subiu para a base: fica na fila e não trava as outras;
 *  - duas chamadas ao mesmo tempo (pesagem em segundo plano + sincronização) não enviam em dobro.
 */
class FilaPesagens(
    private val dao: PesagemPendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorPesagem,
    private val aoRecusar: suspend (pesagem: PesagemPendente, motivo: String) -> Unit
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
                try {
                    enviador.enviar(remotoId, p.dataMillis, p.peso, p.chave.ifBlank { null })
                    dao.excluir(p.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: HttpException) {
                    val codigo = e.code()
                    if (codigoHttpEhDefinitivo(codigo)) {
                        recusar(p, e.mensagemDaApi() ?: "erro $codigo")
                    } else {
                        return // 5xx / token vencido: tenta de novo depois
                    }
                } catch (_: Exception) {
                    return // sem rede: continua na fila
                }
            }
        }
    }

    private suspend fun recusar(p: PesagemPendente, motivo: String) {
        dao.excluir(p.id)
        aoRecusar(p, motivo)
    }
}
