package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * De que lado a foto foi tirada. O [codigo] é o valor da API: não renomeie.
 *
 * O app não pergunta mais o lado (o peão não tem tempo no curral): a foto nova grava
 * [SEM_POSICAO] e sobe sem o campo, e a posição é marcada depois, olhando a imagem (PATCH do
 * backend, migration 044). As fotos de antes continuam com o lado que foi escolhido.
 */
enum class PosicaoFoto(val codigo: String, val rotulo: String) {
    LATERAL_ESQUERDA("lateral_esquerda", "Lateral esquerda"),
    LATERAL_DIREITA("lateral_direita", "Lateral direita"),
    TRASEIRA("traseira", "Traseira"),
    CIMA("cima", "Cima");

    companion object {
        /** Foto ainda não classificada: vai para a base sem o campo posicao. */
        const val SEM_POSICAO = ""

        fun deCodigo(codigo: String): PosicaoFoto? = values().firstOrNull { it.codigo == codigo }

        /** Rótulo para a tela; null = sem posição (a tela mostra só "Foto"). */
        fun rotuloDe(codigo: String): String? =
            if (codigo.isBlank()) null else deCodigo(codigo)?.rotulo ?: codigo
    }
}

/** Em que pé está a foto ([FotoPesagem.estado]). Gravado no banco: não renomeie. */
object EstadoFoto {
    /** Tirada, mas a pesagem ainda está só na lista da tela (não foi em "Finalizar e salvar"). */
    const val RASCUNHO = "RASCUNHO"

    /** A pesagem foi gravada: a foto espera a vez de subir. */
    const val PENDENTE = "PENDENTE"

    /** A base recusou a foto, ou a pesagem dela. Não é reenviada; fica até o usuário descartar. */
    const val RECUSADA = "RECUSADA"
}

/**
 * Foto (opcional) tirada na pesagem. Só existe aqui enquanto NÃO subiu: depois de enviada, o
 * registro e o arquivo são apagados. A imagem fica num arquivo ([ArquivosFoto]); aqui vão os dados.
 *
 * Caminho: [EstadoFoto.RASCUNHO] -> (pesagem gravada) [EstadoFoto.PENDENTE] -> enviada (apagada)
 * ou [EstadoFoto.RECUSADA].
 */
@Entity(
    tableName = "fotos_pesagem",
    indices = [
        Index(value = ["chave"], unique = true),
        Index(value = ["fazendaId", "estado"]),
        Index(value = ["pesagemChave"])
    ]
)
data class FotoPesagem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal. */
    val animalId: Long,
    val brinco: String,
    /** Um dos valores de [PosicaoFoto.codigo], ou [PosicaoFoto.SEM_POSICAO] (fotos novas). */
    val posicao: String = PosicaoFoto.SEM_POSICAO,
    /** Nome do arquivo dentro da pasta de [ArquivosFoto]. */
    val arquivo: String,
    /** UUID gerado NA HORA da foto. Vai no Idempotency-Key, o mesmo em todo reenvio. */
    val chave: String,
    /** Quando a foto foi tirada (não o momento do envio). */
    val tiradaEm: Long,
    /** Peso da balança, copiado da pesagem ao gravar. null = ainda é rascunho. */
    val peso: Double? = null,
    /** [PesagemPendente.chave] da pesagem desta foto (a ligação entre as duas filas). */
    val pesagemChave: String? = null,
    /** id da pesagem na base. null = a pesagem ainda não subiu. */
    val pesagemId: String? = null,
    /** id do animal na base, guardado aqui porque o animal pode sair do celular antes do envio. */
    val animalRemotoId: String? = null,
    /**
     * true = o animal ainda não estava na base ao pesar. O peso dele sobe com o cadastro, sem
     * gerar pesagem: a foto vai só com o peso, depois do cadastro.
     */
    val semPesagem: Boolean = false,
    /** Ângulo da câmera com o horizonte no clique, em graus (negativo = para baixo). null = sem sensor. */
    val inclinacao: Double? = null,
    /** Quanto a foto saiu tombada, em graus (positivo = sentido horário). null = sem medida. */
    val rotacao: Double? = null,
    /** Um dos valores de [EstadoFoto]. */
    val estado: String = EstadoFoto.RASCUNHO,
    /** Motivo da recusa (o "detail" da base). */
    val erroEnvio: String? = null,
    /** Envios que falharam por rede ou base fora do ar (para a espera crescente). */
    val tentativas: Int = 0,
    /** Não tentar antes disto (millis). 0 = pode ir já. */
    val proximaTentativaEm: Long = 0
)

@Dao
interface FotoPesagemDao {

    @Insert
    suspend fun inserir(foto: FotoPesagem): Long

    @Query("SELECT * FROM fotos_pesagem WHERE id = :id")
    suspend fun porId(id: Long): FotoPesagem?

    /** Para a tela: as fotos dos animais que ainda estão na lista, sem gravar. */
    @Query("SELECT * FROM fotos_pesagem WHERE fazendaId = :fazendaId AND estado = 'RASCUNHO' ORDER BY id")
    fun observarRascunhos(fazendaId: String): Flow<List<FotoPesagem>>

    @Query("SELECT * FROM fotos_pesagem WHERE fazendaId = :fazendaId AND estado = 'RASCUNHO' ORDER BY id")
    suspend fun listarRascunhos(fazendaId: String): List<FotoPesagem>

    /** Para a tela: as recusadas, da mais nova para a mais antiga. */
    @Query("SELECT * FROM fotos_pesagem WHERE fazendaId = :fazendaId AND estado = 'RECUSADA' ORDER BY id DESC")
    fun observarRecusadas(fazendaId: String): Flow<List<FotoPesagem>>

    /** Quantas esperam para subir (rascunho e recusada não contam). */
    @Query("SELECT COUNT(*) FROM fotos_pesagem WHERE fazendaId = :fazendaId AND estado = 'PENDENTE'")
    fun contarPendentes(fazendaId: String): Flow<Int>

    /** Tudo o que se perde ao sair da conta: rascunhos, pendentes e recusadas. */
    @Query("SELECT COUNT(*) FROM fotos_pesagem WHERE fazendaId = :fazendaId")
    fun contarTodas(fazendaId: String): Flow<Int>

    /**
     * A pesagem do animal foi gravada: os rascunhos dele entram na fila com o peso gravado.
     * Chamado na mesma transação da pesagem. Devolve quantas fotos foram ligadas.
     */
    @Query(
        "UPDATE fotos_pesagem SET estado = 'PENDENTE', peso = :peso, pesagemChave = :pesagemChave, " +
            "semPesagem = :semPesagem WHERE fazendaId = :fazendaId AND animalId = :animalId AND estado = 'RASCUNHO'"
    )
    suspend fun ligarRascunhos(
        fazendaId: String,
        animalId: Long,
        peso: Double,
        pesagemChave: String?,
        semPesagem: Boolean
    ): Int

    /** A pesagem subiu: agora as fotos dela podem ir. */
    @Query(
        "UPDATE fotos_pesagem SET pesagemId = :pesagemId, animalRemotoId = :animalRemotoId " +
            "WHERE pesagemChave = :pesagemChave AND estado = 'PENDENTE'"
    )
    suspend fun vincularPesagem(pesagemChave: String, pesagemId: String, animalRemotoId: String): Int

    /** A base recusou a pesagem: as fotos dela não sobem. */
    @Query(
        "UPDATE fotos_pesagem SET estado = 'RECUSADA', erroEnvio = :motivo " +
            "WHERE fazendaId = :fazendaId AND pesagemChave = :pesagemChave AND estado = 'PENDENTE'"
    )
    suspend fun recusarDaPesagem(fazendaId: String, pesagemChave: String, motivo: String): Int

    /**
     * A próxima que já pode subir: pesagem com id na base, ou (animal que não estava na base ao
     * pesar) cadastro já enviado. As que ainda esperam não travam as outras.
     */
    @Query(
        "SELECT f.* FROM fotos_pesagem f WHERE f.fazendaId = :fazendaId AND f.estado = 'PENDENTE' " +
            "AND f.proximaTentativaEm <= :agora " +
            "AND ((f.pesagemId IS NOT NULL AND f.animalRemotoId IS NOT NULL) OR (f.semPesagem = 1 " +
            "AND EXISTS (SELECT 1 FROM animais a WHERE a.id = f.animalId AND a.remotoId IS NOT NULL))) " +
            "ORDER BY f.id LIMIT 1"
    )
    suspend fun proxima(fazendaId: String, agora: Long): FotoPesagem?

    /** Sem id da pesagem e sem a pesagem na fila (ou sem o animal): não teriam como subir nunca. */
    @Query(
        "SELECT f.* FROM fotos_pesagem f WHERE f.fazendaId = :fazendaId AND f.estado = 'PENDENTE' " +
            "AND ((f.semPesagem = 0 AND f.pesagemId IS NULL AND NOT EXISTS " +
            "(SELECT 1 FROM pesagens_pendentes p WHERE p.chave = f.pesagemChave)) " +
            "OR (f.semPesagem = 1 AND NOT EXISTS (SELECT 1 FROM animais a WHERE a.id = f.animalId)))"
    )
    suspend fun listarSemDestino(fazendaId: String): List<FotoPesagem>

    /** A base recusou a foto: guarda o motivo e tira da fila. */
    @Query("UPDATE fotos_pesagem SET estado = 'RECUSADA', erroEnvio = :motivo WHERE id = :id")
    suspend fun marcarRecusada(id: Long, motivo: String)

    /** Rede ou base fora do ar: espera até [quando] e tenta de novo, com a mesma chave. */
    @Query("UPDATE fotos_pesagem SET tentativas = tentativas + 1, proximaTentativaEm = :quando WHERE id = :id")
    suspend fun adiar(id: Long, quando: Long)

    @Query("DELETE FROM fotos_pesagem WHERE id = :id")
    suspend fun excluir(id: Long)

    /** Descarte pelo usuário: a que já está na fila de envio não sai por aqui. */
    @Query("DELETE FROM fotos_pesagem WHERE id = :id AND estado != 'PENDENTE'")
    suspend fun descartar(id: Long): Int

    @Query("SELECT * FROM fotos_pesagem WHERE animalId = :animalId")
    suspend fun listarDoAnimal(animalId: Long): List<FotoPesagem>

    /** Arquivos em uso, de qualquer fazenda: o resto da pasta pode ser limpo. */
    @Query("SELECT arquivo FROM fotos_pesagem")
    suspend fun arquivosEmUso(): List<String>

    @Query("SELECT arquivo FROM fotos_pesagem WHERE fazendaId = :fazendaId")
    suspend fun arquivosDaFazenda(fazendaId: String): List<String>

    /** Logout: o que é desta fazenda sai do aparelho. Quem chama apaga os arquivos. */
    @Query("DELETE FROM fotos_pesagem WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}
