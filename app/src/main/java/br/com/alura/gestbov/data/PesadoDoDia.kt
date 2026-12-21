package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

/**
 * Animal pesado recentemente, para a "Foto depois da pesagem": no curral não dá para fotografar,
 * então o peão pesa, solta o gado e fotografa mais tarde no mesmo dia, escolhendo o brinco.
 *
 * A fila de pesagens esquece a pesagem quando ela sobe; aqui fica o peso e o id dela na base,
 * que a foto precisa. Uma linha por animal (a última pesagem vale). Linhas com mais de 2 dias
 * saem sozinhas ([PesadoDoDiaDao.apagarAntes]).
 */
@Entity(
    tableName = "pesados_do_dia",
    indices = [
        Index(value = ["fazendaId", "animalId"], unique = true),
        Index(value = ["pesagemChave"])
    ]
)
data class PesadoDoDia(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal. */
    val animalId: Long,
    val brinco: String,
    /** Peso gravado na pesagem. */
    val peso: Double,
    /** Quando a pesagem foi gravada (millis). */
    val pesadoEm: Long,
    /** [PesagemPendente.chave]. null = o animal não estava na base: o peso subiu com o cadastro. */
    val pesagemChave: String? = null,
    /** id da pesagem na base. null = ainda não subiu (ou não existe, ver [pesagemChave]). */
    val pesagemId: String? = null,
    /** id do animal na base, guardado junto com [pesagemId]. */
    val animalRemotoId: String? = null
) {
    /** O animal não estava na base ao pesar: a foto vai só com o peso. */
    val semPesagem: Boolean get() = pesagemChave == null
}

@Dao
interface PesadoDoDiaDao {

    /** Pesou de novo: a linha do animal é trocada pela pesagem nova. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(pesado: PesadoDoDia): Long

    /** Os pesados a partir de [desde] (início do dia), os mais recentes primeiro. */
    @Query(
        "SELECT * FROM pesados_do_dia WHERE fazendaId = :fazendaId AND pesadoEm >= :desde " +
            "ORDER BY pesadoEm DESC, id DESC"
    )
    fun observarDesde(fazendaId: String, desde: Long): Flow<List<PesadoDoDia>>

    @Query("SELECT * FROM pesados_do_dia WHERE id = :id")
    suspend fun porId(id: Long): PesadoDoDia?

    /** A pesagem subiu: guarda o id dela na base (a foto tirada depois vai ligada a ela). */
    @Query(
        "UPDATE pesados_do_dia SET pesagemId = :pesagemId, animalRemotoId = :animalRemotoId " +
            "WHERE pesagemChave = :pesagemChave"
    )
    suspend fun vincularPesagem(pesagemChave: String, pesagemId: String, animalRemotoId: String): Int

    /** A base recusou a pesagem: o animal sai da lista (foto sem pesagem não serve). */
    @Query("DELETE FROM pesados_do_dia WHERE pesagemChave = :pesagemChave")
    suspend fun excluirDaPesagem(pesagemChave: String)

    @Query("DELETE FROM pesados_do_dia WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long)

    /** Limpeza: pesagens de antes de [antesDe] não servem mais para foto. */
    @Query("DELETE FROM pesados_do_dia WHERE pesadoEm < :antesDe")
    suspend fun apagarAntes(antesDe: Long)

    /** Logout: o que é desta fazenda sai do aparelho. */
    @Query("DELETE FROM pesados_do_dia WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}

/** Chave das fotos tiradas depois desta pesagem (pesar de novo começa a contagem do zero). */
fun PesadoDoDia.chaveFotos(): String = "$fazendaId|$animalId|$pesadoEm"

/** Meia-noite de hoje, na hora do celular: a foto só vale no mesmo dia da pesagem. */
fun inicioDeHoje(agora: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
        timeInMillis = agora
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
