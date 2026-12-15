package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import br.com.alura.gestbov.api.RecusaLocal
import br.com.alura.gestbov.api.mensagemDaApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/**
 * Troca de lote e/ou pasto de um animal que JÁ está na base, feita no curral (com ou sem
 * internet). O celular muda na hora; esta linha espera na fila e sobe quando houver rede.
 *
 * Uma linha por animal: mover de novo (ou desfazer) antes de enviar troca o destino da linha,
 * em vez de empilhar envios. [lote]/[pasto] null = "não mexer nesse campo".
 */
@Entity(
    tableName = "transferencias_pendentes",
    indices = [Index(value = ["fazendaId"]), Index(value = ["animalId"], unique = true)]
)
data class TransferenciaPendente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal; o id da base é buscado na hora do envio. */
    val animalId: Long,
    val brinco: String,
    val lote: String?,
    val pasto: String?,
    val criadoEm: Long = System.currentTimeMillis()
)

@Dao
interface TransferenciaPendenteDao {

    @Query("SELECT * FROM transferencias_pendentes WHERE fazendaId = :fazendaId ORDER BY criadoEm, id")
    suspend fun listar(fazendaId: String): List<TransferenciaPendente>

    @Query("SELECT COUNT(*) FROM transferencias_pendentes WHERE fazendaId = :fazendaId")
    fun contar(fazendaId: String): Flow<Int>

    @Query("SELECT * FROM transferencias_pendentes WHERE animalId = :animalId LIMIT 1")
    suspend fun doAnimal(animalId: Long): TransferenciaPendente?

    @Insert
    suspend fun inserir(t: TransferenciaPendente): Long

    @Query("DELETE FROM transferencias_pendentes WHERE id = :id")
    suspend fun excluir(id: Long)

    /** Animal excluído: a transferência dele sai junto. */
    @Query("DELETE FROM transferencias_pendentes WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long)

    /** Logout: o que é desta fazenda sai do aparelho. */
    @Query("DELETE FROM transferencias_pendentes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)

}

/**
 * Guarda o destino mais novo do animal. Se já havia uma linha (ainda não enviada), junta:
 * o campo que a nova não mexe continua com o destino da anterior.
 * Chamar dentro de db.withTransaction (são duas operações).
 */
suspend fun TransferenciaPendenteDao.guardar(t: TransferenciaPendente) {
    val anterior = doAnimal(t.animalId)
    if (anterior != null) excluir(anterior.id)
    inserir(
        t.copy(
            id = 0,
            lote = t.lote ?: anterior?.lote,
            pasto = t.pasto ?: anterior?.pasto
        )
    )
}

/** Manda uma transferência para a base (PATCH só com lote/pasto). Lança [HttpException] se ela recusar. */
fun interface EnviadorTransferencia {
    suspend fun enviar(remotoId: String, lote: String?, pasto: String?)
}

/**
 * Envio da fila de transferências ([TransferenciaPendente]). Sem Android, sem rede de verdade:
 * dá para testar como a [FilaPesagens].
 *
 * Regras:
 *  - envia da mais antiga para a mais nova; PATCH é idempotente, então reenviar não duplica;
 *  - sem rede, base fora do ar, 401/403/429: PARA e deixa tudo na fila;
 *  - a base recusar de forma definitiva (4xx), ou o lote/pasto não poder ser criado: tira da
 *    fila e avisa ([aoRecusar]). O celular volta ao que a base tem na próxima sincronização;
 *  - animal que não existe mais: só tira da fila;
 *  - animal que ainda não subiu: fica na fila e não trava as outras.
 */
class FilaTransferencias(
    private val dao: TransferenciaPendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorTransferencia,
    private val aoRecusar: suspend (t: TransferenciaPendente, motivo: String) -> Unit
) {
    private val mutex = Mutex()

    suspend fun enviar(fazendaId: String) {
        mutex.withLock {
            for (t in dao.listar(fazendaId)) {
                val animal = buscarAnimal(t.animalId)
                if (animal == null || animal.fazendaId != fazendaId) {
                    dao.excluir(t.id)
                    continue
                }
                val remotoId = animal.remotoId ?: continue
                try {
                    enviador.enviar(remotoId, t.lote, t.pasto)
                    dao.excluir(t.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RecusaLocal) {
                    recusar(t, e.message ?: "lote ou pasto inválido")
                } catch (e: HttpException) {
                    val codigo = e.code()
                    if (codigoHttpEhDefinitivo(codigo) || codigoHttpEhConflito(codigo)) {
                        recusar(t, e.mensagemDaApi() ?: "erro $codigo")
                    } else {
                        return // 5xx / token vencido: tenta de novo depois
                    }
                } catch (_: Exception) {
                    return // sem rede: continua na fila
                }
            }
        }
    }

    private suspend fun recusar(t: TransferenciaPendente, motivo: String) {
        dao.excluir(t.id)
        aoRecusar(t, motivo)
    }
}
