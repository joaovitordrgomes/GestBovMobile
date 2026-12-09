package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Rascunho da sessão de pesagem em andamento.
 * O JSON guarda as pesagens ainda não finalizadas; a linha é substituída a cada alteração.
 */
@Entity(tableName = "sessoes_pesagem")
data class SessaoPesagemEntity(
    @PrimaryKey val id: Int = 1,
    val pesagensJson: String,
    val lote: String?,
    val atualizadoEm: Long
)

@Dao
interface SessaoPesagemDao {
    @Query("SELECT * FROM sessoes_pesagem WHERE id = 1 LIMIT 1")
    suspend fun carregar(): SessaoPesagemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(sessao: SessaoPesagemEntity)

    @Query("DELETE FROM sessoes_pesagem WHERE id = 1")
    suspend fun limpar()
}
