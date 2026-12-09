package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimalDao {

    /** Ordena por tamanho e depois alfabeticamente: 2, 10, 100 (e não 10, 100, 2). */
    @Query(
        "SELECT * FROM animais WHERE fazendaId = :fazendaId " +
            "ORDER BY LENGTH(brinco), brinco COLLATE NOCASE"
    )
    fun observar(fazendaId: String): Flow<List<Animal>>

    /**
     * Insere vários de uma vez, numa única transação.
     * Brincos repetidos são ignorados e voltam como -1 na lista de retorno
     * (mesma posição da lista enviada).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserirIgnorandoDuplicados(animais: List<Animal>): List<Long>

    @Update
    suspend fun atualizar(animal: Animal)

    /**
     * Muda só o peso. Evita o "lê o animal inteiro, copia e grava a linha toda": se a sincronização
     * mexesse no mesmo animal no meio, a cópia sobrescrevia os campos dela com dados velhos.
     */
    @Query("UPDATE animais SET pesoAtual = :peso WHERE id = :id")
    suspend fun atualizarPeso(id: Long, peso: Double)

    @Delete
    suspend fun excluir(animal: Animal)

    /** Snapshot da lista da fazenda (a flow é para a tela; esta é para a sincronia). */
    @Query("SELECT * FROM animais WHERE fazendaId = :fazendaId")
    suspend fun listar(fazendaId: String): List<Animal>

    @Query("SELECT * FROM animais WHERE id = :id")
    suspend fun porId(id: Long): Animal?

    /**
     * 1ª sincronização com o banco: descarta o que só existe no aparelho
     * (dados de teste). Depois disso, locais sem remotoId são cadastros
     * feitos offline e serão enviados à base na próxima sincronização.
     */
    @Query("DELETE FROM animais WHERE fazendaId = :fazendaId AND remotoId IS NULL")
    suspend fun excluirLocaisSemRemoto(fazendaId: String)

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM animais WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}


