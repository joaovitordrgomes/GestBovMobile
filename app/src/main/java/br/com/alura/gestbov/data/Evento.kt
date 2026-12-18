package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Tipos de registro do histórico (o texto é o que fica salvo no banco). */
object TipoEvento {
    const val PESAGEM = "pesagem"
    const val APLICACAO = "aplicacao"
    const val ENTRADA = "entrada"
    const val SAIDA = "saida"
    const val TRANSFERENCIA = "transferencia"

    /** Anotação de campo (doente, bicheira, cerca caída...). Só nasce no aparelho. */
    const val ANOTACAO = "anotacao"

    /** Foto da pesagem que a base recusou. Só nasce no aparelho. */
    const val FOTO = "foto"
}

/**
 * Uma linha do histórico da fazenda: manejo aplicado, animal cadastrado, pesagem,
 * saída ou troca de lote/pasto. Fica no aparelho (Room), separado por fazenda.
 * O brinco é guardado como texto: o registro continua valendo mesmo que o animal
 * seja removido depois.
 */
@Entity(
    tableName = "eventos",
    indices = [
        Index(value = ["fazendaId", "dataHora"]),
        Index(value = ["fazendaId", "remotoId"], unique = true) // vários NULL são permitidos
    ]
)
data class Evento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    val tipo: String,
    val brinco: String,
    val titulo: String,
    val detalhe: String? = null,
    /** Quando aconteceu (epoch millis). */
    val dataHora: Long,
    /** false = só a data é conhecida (aplicação lançada com data passada). */
    val comHora: Boolean = true,

    val remotoId: String? = null
)

@Dao
interface EventoDao {

    @Query("SELECT * FROM eventos WHERE fazendaId = :fazendaId ORDER BY dataHora DESC, id DESC")
    fun observar(fazendaId: String): Flow<List<Evento>>

    @Insert
    suspend fun inserir(eventos: List<Evento>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirOuSubstituir(eventos: List<Evento>)

    @Query(
        "DELETE FROM eventos WHERE fazendaId = :fazendaId AND remotoId IS NOT NULL " +
                "AND remotoId NOT LIKE 'cadastro:%' AND remotoId NOT LIKE 'anotacao:%' " +
                "AND dataHora BETWEEN :ini AND :fim"
    )
    suspend fun apagarRemotosDoPeriodo(fazendaId: String, ini: Long, fim: Long)

    @Query(
        "SELECT * FROM eventos WHERE fazendaId = :fazendaId AND remotoId IS NULL " +
                "AND dataHora BETWEEN :ini AND :fim"
    )
    suspend fun locaisDoPeriodo(fazendaId: String, ini: Long, fim: Long): List<Evento>

    /** Anotação apagada pelo peão: o registro dela sai do histórico também. */
    @Query("DELETE FROM eventos WHERE fazendaId = :fazendaId AND remotoId = :remotoId")
    suspend fun excluirPorRemotoId(fazendaId: String, remotoId: String)

    @Query("DELETE FROM eventos WHERE id IN (:ids)")
    suspend fun excluirPorIds(ids: List<Long>)

    /** Brincos que já têm "entrada" vinda da base (compra): não precisam de "cadastro". */
    @Query("SELECT brinco FROM eventos WHERE fazendaId = :fazendaId AND remotoId LIKE 'entrada:%'")
    suspend fun brincosComEntradaRemota(fazendaId: String): List<String>

    /** "Animal cadastrado" gravado só no aparelho (ainda sem versão da base). */
    @Query(
        "SELECT * FROM eventos WHERE fazendaId = :fazendaId AND remotoId IS NULL " +
                "AND tipo = 'entrada' AND titulo = 'Animal cadastrado'"
    )
    suspend fun cadastrosLocais(fazendaId: String): List<Evento>

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM eventos WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}
