package br.com.alura.gestbov.data

import br.com.alura.gestbov.api.mensagemDaApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/** Manda uma anotação para a base. Lança [HttpException] se ela recusar e outra exceção se não houver rede. */
fun interface EnviadorAnotacao {
    /** [remotoId] é o id do animal na base (null = anotação sem animal ou de animal já excluído). */
    suspend fun enviar(anotacao: AnotacaoCampo, remotoId: String?)
}

/** Como terminou uma rodada de envio, para a tela dizer ao peão o que aconteceu. */
data class ResultadoEnvioAnotacoes(
    val enviadas: Int,
    /** Continuam no celular (sem rede, base fora do ar, endpoint ainda não publicado...). */
    val aguardando: Int,
    /** A base recusou o dado (422...): ficam marcadas na lista, sem reenviar igual. */
    val recusadas: Int
)

/**
 * Envio da fila de anotações de campo ([AnotacaoCampo] sem [AnotacaoCampo.enviadaEm]).
 *
 * Mesmas regras das filas de pesagem e aplicação, adaptadas:
 *  - envia da mais antiga para a mais nova, sempre com a mesma chave (Idempotency-Key);
 *  - sem rede, base fora do ar, token vencido (401/403) ou muitas chamadas (429): PARA e deixa
 *    tudo na fila, na mesma ordem;
 *  - 405 e 501 esperam: a base ainda não tem a rota de anotações (site não atualizado).
 *    Descartar a anotação do peão por causa disso seria perder dado;
 *  - 404 pode ser a rota que não existe OU um problema só daquela anotação (ex.: animal
 *    excluído no site). A fila segue para as próximas; se alguma subir, a rota existe e a do 404
 *    fica recusada com o motivo. Se nenhuma subir, todas esperam (como antes);
 *  - 201 e 409 = enviada. O 409 significa que a base já gravou esta anotação (mesma chave);
 *  - 422 (e outro 4xx definitivo) = erro do dado: NÃO reenvia igual. A anotação sai da fila mas
 *    fica na lista com o motivo ([AnotacaoCampo.erroEnvio]), para o peão ver e apagar;
 *  - 5xx e timeout: reenvia depois com a MESMA chave;
 *  - anotação de animal que ainda não subiu para a base espera, sem travar as outras;
 *  - anotação enviada NÃO é apagada: fica marcada com [AnotacaoCampo.enviadaEm] para o peão ver;
 *  - duas chamadas ao mesmo tempo (botão Enviar + sincronização) não enviam em dobro.
 */
class FilaAnotacoes(
    private val dao: AnotacaoCampoDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorAnotacao,
    private val agora: () -> Long = { System.currentTimeMillis() }
) {
    private val mutex = Mutex()

    suspend fun enviar(fazendaId: String): ResultadoEnvioAnotacoes = mutex.withLock {
        var enviadas = 0
        var recusadas = 0
        val fila = dao.listarPendentes(fazendaId)
        var restantes = fila.size
        // 404 desta rodada: só viram recusa se ficar provado que a rota existe (alguma subiu)
        val com404 = mutableListOf<Pair<Long, String>>()

        for (a in fila) {
            // animal ligado à anotação: se ainda não subiu, espera o cadastro subir
            var remotoId: String? = null
            if (a.animalId != null) {
                val animal = buscarAnimal(a.animalId)
                if (animal != null && animal.fazendaId == fazendaId) {
                    remotoId = animal.remotoId ?: continue // cadastro ainda sobe; fica para depois
                }
                // animal excluído: a anotação segue só com o brinco que ficou guardado nela
            }

            try {
                enviador.enviar(a, remotoId)
                dao.marcarEnviada(a.id, agora())
                enviadas++
                restantes--
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val codigo = e.code()
                when {
                    codigoHttpEhConflito(codigo) -> {
                        dao.marcarEnviada(a.id, agora())
                        enviadas++
                        restantes--
                    }
                    codigo == 404 -> {
                        com404 += a.id to (e.mensagemDaApi() ?: "a base não encontrou o registro (erro 404)")
                    }
                    rotaDeAnotacoesAindaNaoExiste(codigo) -> break
                    e.recusaDefinitiva() -> {
                        dao.marcarRecusada(a.id, e.mensagemDaApi() ?: "erro $codigo")
                        recusadas++
                        restantes--
                    }
                    else -> {
                        if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(a.id)
                        break
                    }
                }
            } catch (e: Exception) {
                // sem rede ou resposta perdida: continua na fila
                if (envioPodeTerSidoGravado(e)) dao.marcarTalvezEnviada(a.id)
                break
            }
        }
        if (enviadas > 0) {
            for ((id, motivo) in com404) {
                dao.marcarRecusada(id, motivo)
                recusadas++
                restantes--
            }
        }
        ResultadoEnvioAnotacoes(enviadas = enviadas, aguardando = restantes, recusadas = recusadas)
    }
}

/** A base não tem a rota (ainda): a anotação espera em vez de ser descartada. */
fun rotaDeAnotacoesAindaNaoExiste(codigoHttp: Int): Boolean =
    codigoHttp == 404 || codigoHttp == 405 || codigoHttp == 501
