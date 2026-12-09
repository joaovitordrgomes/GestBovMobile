package br.com.alura.gestbov.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Pesagem de um animal que JÁ está na base, feita no curral (com ou sem internet).
 * Fica na fila do aparelho e sobe para a base assim que houver rede. O peso do animal no
 * celular já muda na hora, então dá para continuar pesando offline.
 * [dataMillis] é o momento em que o animal foi pesado, não o do envio.
 */
@Entity(
    tableName = "pesagens_pendentes",
    indices = [Index(value = ["fazendaId"])]
)
data class PesagemPendente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal; o id da base é buscado na hora do envio. */
    val animalId: Long,
    val brinco: String,
    val peso: Double,
    val dataMillis: Long,
    val criadoEm: Long = System.currentTimeMillis(),
    /** Código único da pesagem (vai no cabeçalho Idempotency-Key para não duplicar no reenvio). */
    @ColumnInfo(defaultValue = "''") val chave: String = "",
    /**
     * true = um envio terminou sem resposta (timeout, 5xx): a base pode ter registrado. Antes de
     * reenviar, a fila confere na base se essa pesagem já existe, para não duplicar.
     */
    @ColumnInfo(defaultValue = "0") val talvezEnviada: Boolean = false
)

@Dao
interface PesagemPendenteDao {

    @Insert
    suspend fun inserir(pesagem: PesagemPendente): Long

    @Query("SELECT * FROM pesagens_pendentes WHERE fazendaId = :fazendaId ORDER BY criadoEm, id")
    suspend fun listar(fazendaId: String): List<PesagemPendente>

    @Query("SELECT COUNT(*) FROM pesagens_pendentes WHERE fazendaId = :fazendaId")
    fun contar(fazendaId: String): Flow<Int>

    @Query("DELETE FROM pesagens_pendentes WHERE id = :id")
    suspend fun excluir(id: Long)

    @Query("UPDATE pesagens_pendentes SET talvezEnviada = 1 WHERE id = :id")
    suspend fun marcarTalvezEnviada(id: Long)

    /** Animal excluído: o que estava na fila para ele sai junto. */
    @Query("DELETE FROM pesagens_pendentes WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long)

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM pesagens_pendentes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}
