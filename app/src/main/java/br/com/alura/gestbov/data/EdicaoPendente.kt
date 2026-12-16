package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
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
 * Edição feita pela ficha, sem internet, de um animal que JÁ está na base. O celular muda na
 * hora; esta linha diz "mandar o cadastro atual deste animal para a base" quando houver rede.
 * Uma linha por animal: editar de novo antes de enviar não empilha, o envio lê o cadastro
 * atual do celular (o mais novo). O peso não vai aqui: vira pesagem na fila de pesagens.
 */
@Entity(
    tableName = "edicoes_pendentes",
    indices = [Index(value = ["fazendaId"]), Index(value = ["animalId"], unique = true)]
)
data class EdicaoPendente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    val animalId: Long,
    val brinco: String,
    val criadoEm: Long = System.currentTimeMillis(),
    /**
     * A categoria foi trocada na mão nesta edição? Só então ela vai no PATCH: mandar a categoria
     * de sempre faria a base trocar a categoria automática (pela idade) por uma fixa.
     */
    @androidx.room.ColumnInfo(defaultValue = "1") val categoriaAlterada: Boolean = true
)

@Dao
interface EdicaoPendenteDao {
    @Query("SELECT * FROM edicoes_pendentes WHERE fazendaId = :fazendaId ORDER BY criadoEm, id")
    suspend fun listar(fazendaId: String): List<EdicaoPendente>

    @Query("SELECT COUNT(*) FROM edicoes_pendentes WHERE fazendaId = :fazendaId")
    fun contar(fazendaId: String): Flow<Int>

    /** Já havia edição deste animal na fila: substitui (o índice de animalId é único). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(e: EdicaoPendente): Long

    @Query("SELECT * FROM edicoes_pendentes WHERE animalId = :animalId LIMIT 1")
    suspend fun doAnimal(animalId: Long): EdicaoPendente?

    @Query("DELETE FROM edicoes_pendentes WHERE id = :id")
    suspend fun excluir(id: Long)

    @Query("DELETE FROM edicoes_pendentes WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long)

    @Query("DELETE FROM edicoes_pendentes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}

/** Manda o cadastro atual do animal para a base (PATCH). Lança [HttpException] se ela recusar. */
fun interface EnviadorEdicao {
    suspend fun enviar(remotoId: String, animal: Animal, categoriaAlterada: Boolean)
}

/**
 * Envio da fila de edições ([EdicaoPendente]), com as mesmas regras da [FilaTransferencias]:
 * PATCH é idempotente (reenviar não duplica); sem rede ou base fora do ar para e espera;
 * recusa definitiva sai da fila e avisa ([aoRecusar]), e o celular volta ao que a base tem
 * na próxima sincronização.
 */
class FilaEdicoes(
    private val dao: EdicaoPendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val enviador: EnviadorEdicao,
    private val aoRecusar: suspend (e: EdicaoPendente, motivo: String) -> Unit
) {
    private val mutex = Mutex()

    suspend fun enviar(fazendaId: String) {
        mutex.withLock {
            for (e in dao.listar(fazendaId)) {
                val animal = buscarAnimal(e.animalId)
                if (animal == null || animal.fazendaId != fazendaId) {
                    dao.excluir(e.id)
                    continue
                }
                val remotoId = animal.remotoId ?: continue
                try {
                    enviador.enviar(remotoId, animal, e.categoriaAlterada)
                    dao.excluir(e.id)
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: RecusaLocal) {
                    recusar(e, ex.message ?: "dado inválido")
                } catch (ex: HttpException) {
                    val codigo = ex.code()
                    if (ex.recusaDefinitiva() || codigoHttpEhConflito(codigo)) {
                        recusar(e, ex.mensagemDaApi() ?: "erro $codigo")
                    } else {
                        return
                    }
                } catch (_: Exception) {
                    return
                }
            }
        }
    }

    private suspend fun recusar(e: EdicaoPendente, motivo: String) {
        dao.excluir(e.id)
        aoRecusar(e, motivo)
    }
}
