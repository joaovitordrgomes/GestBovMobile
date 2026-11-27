package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LoteDao {

    @Query(
        """
        SELECT nome FROM lotes
        WHERE fazendaId = :fazendaId
        ORDER BY nome COLLATE NOCASE
        """
    )
    fun observar(fazendaId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(lote: Lote): Long

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM lotes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}
