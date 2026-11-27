package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FornecedorDao {

    @Query("""
        SELECT * FROM fornecedores
        WHERE fazendaId = :fazendaId
        ORDER BY nome COLLATE NOCASE
    """)
    fun observar(fazendaId: String): Flow<List<Fornecedor>>

    @Query("""
        SELECT * FROM fornecedores
        WHERE fazendaId = :fazendaId
        ORDER BY nome COLLATE NOCASE
    """)
    suspend fun listar(fazendaId: String): List<Fornecedor>

    @Query("""
        SELECT * FROM fornecedores
        WHERE fazendaId = :fazendaId AND nome = :nome COLLATE NOCASE
        LIMIT 1
    """)
    suspend fun buscarPorNome(fazendaId: String, nome: String): Fornecedor?

    @Query("""
        SELECT * FROM fornecedores
        WHERE id = :id AND fazendaId = :fazendaId
        LIMIT 1
    """)
    suspend fun buscar(id: Long, fazendaId: String): Fornecedor?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(fornecedor: Fornecedor): Long

    @Query("""
        DELETE FROM fornecedores
        WHERE id = :id AND fazendaId = :fazendaId
    """)
    suspend fun excluir(id: Long, fazendaId: String)

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM fornecedores WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}