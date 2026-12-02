package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Aplicação de manejo feita sem internet: fica na fila do aparelho e sobe para a
 * base na próxima sincronização (a baixa no estoque e a carência são calculadas lá).
 * [dataMillis] é o momento em que o peão aplicou, não o do envio.
 */
@Entity(
    tableName = "aplicacoes_pendentes",
    indices = [Index(value = ["fazendaId"])]
)
data class AplicacaoPendente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal; o id da base é buscado na hora do envio. */
    val animalId: Long,
    val brinco: String,
    val itemId: String,
    val itemNome: String,
    val dose: Double,
    val dataMillis: Long,
    val observacao: String,
    val criadoEm: Long = System.currentTimeMillis(),
    /**
     * Código único desta aplicação. Vai na observação ("ref:abc12345") e no cabeçalho
     * Idempotency-Key, para o app reconhecer, depois de um envio incerto, se a base já
     * registrou. Vazio nas linhas antigas (de antes da versão 10).
     */
    @ColumnInfo(defaultValue = "''") val chave: String = "",
    /** true = um envio terminou sem resposta: a base pode ter registrado. Confere antes de reenviar. */
    @ColumnInfo(defaultValue = "0") val talvezEnviada: Boolean = false
)

@Dao
interface AplicacaoPendenteDao {

    @Insert
    suspend fun inserir(aplicacao: AplicacaoPendente): Long

    @Query("SELECT * FROM aplicacoes_pendentes WHERE fazendaId = :fazendaId ORDER BY criadoEm, id")
    suspend fun listar(fazendaId: String): List<AplicacaoPendente>

    @Query("SELECT COUNT(*) FROM aplicacoes_pendentes WHERE fazendaId = :fazendaId")
    fun contar(fazendaId: String): Flow<Int>

    @Query("DELETE FROM aplicacoes_pendentes WHERE id = :id")
    suspend fun excluir(id: Long)

    /** Animal excluído: o que estava na fila para ele sai junto. */
    @Query("DELETE FROM aplicacoes_pendentes WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long)

    @Query("UPDATE aplicacoes_pendentes SET talvezEnviada = 1 WHERE id = :id")
    suspend fun marcarTalvezEnviada(id: Long)

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM aplicacoes_pendentes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}