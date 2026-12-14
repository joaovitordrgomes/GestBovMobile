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
 * O que o peão viu no campo e quer registrar. Dois jeitos:
 *  - sobre um animal (doente, bicheira, machucado...): o animal é obrigatório;
 *  - geral (cerca caída, falta de água, pasto ruim...): não tem animal, o texto diz onde e o quê.
 *
 * Fica salvo no celular na hora (funciona sem internet) e sobe para a base quando ele toca em
 * "Enviar" (ou na próxima sincronização). O site lê essas anotações no dashboard.
 *
 * Depois de enviada, a anotação continua aqui por alguns dias só para o peão conferir o que já
 * foi ([enviadaEm] preenchido). Se a base recusar o dado (422), ela NÃO é apagada nem reenviada:
 * fica com [erroEnvio] preenchido e aparece na lista para o peão ver e apagar.
 */
@Entity(
    tableName = "anotacoes_campo",
    indices = [Index(value = ["fazendaId", "criadoEm"])]
)
data class AnotacaoCampo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal; null = anotação geral (sem animal). */
    val animalId: Long? = null,
    /** Brinco no momento da anotação (continua valendo se o animal for excluído depois). */
    val brinco: String? = null,
    /** Um dos valores de [TipoAnotacao.codigo]. */
    val tipo: String,
    /** Marcada pelo peão: precisa de atenção hoje. */
    val urgente: Boolean = false,
    val observacao: String = "",
    /** Quando o peão viu a ocorrência (não o momento do envio). */
    val dataMillis: Long = System.currentTimeMillis(),
    val criadoEm: Long = System.currentTimeMillis(),
    /** Código único: vai no cabeçalho Idempotency-Key, igual em todo reenvio. */
    @ColumnInfo(defaultValue = "''") val chave: String = "",
    /** null = ainda não subiu para a base. */
    val enviadaEm: Long? = null,
    /** true = um envio terminou sem resposta; o reenvio usa a mesma chave. */
    @ColumnInfo(defaultValue = "0") val talvezEnviada: Boolean = false,
    /** Motivo da recusa da base (422...). Preenchido = não reenviar igual. */
    val erroEnvio: String? = null
) {
    /** Ainda precisa subir: não foi enviada e a base não a recusou. */
    val pendente: Boolean get() = enviadaEm == null && erroEnvio == null
    val recusada: Boolean get() = erroEnvio != null
}

/** Sobre o que é a anotação. */
enum class EscopoAnotacao(val rotulo: String) {
    ANIMAL("Um animal"),
    GERAL("Geral (pasto, cerca...)")
}

/**
 * Tipos de anotação. O [codigo] é o que vai para a base (e o site usa no dashboard):
 * não renomeie um código já publicado. Quem muda esta lista precisa avisar o backend, que
 * valida o tipo.
 *
 * "outro" vale nos dois escopos; os demais são de um escopo só.
 */
enum class TipoAnotacao(val codigo: String, val rotulo: String, val escopos: Set<EscopoAnotacao>) {
    DOENTE("doente", "Doente", setOf(EscopoAnotacao.ANIMAL)),
    BICHEIRA("bicheira", "Bicheira", setOf(EscopoAnotacao.ANIMAL)),
    MACHUCADO("machucado", "Machucado / manqueira", setOf(EscopoAnotacao.ANIMAL)),
    MAGRO("magro", "Magro / fraco", setOf(EscopoAnotacao.ANIMAL)),
    CERCA("cerca", "Cerca caída / danificada", setOf(EscopoAnotacao.GERAL)),
    AGUA("agua", "Bebedouro / falta de água", setOf(EscopoAnotacao.GERAL)),
    PASTO("pasto", "Pasto (capim, fogo, invasora)", setOf(EscopoAnotacao.GERAL)),
    OUTRO("outro", "Outro", setOf(EscopoAnotacao.ANIMAL, EscopoAnotacao.GERAL));

    companion object {
        fun deCodigo(codigo: String): TipoAnotacao? = values().firstOrNull { it.codigo == codigo }

        /** Rótulo para mostrar; código desconhecido (versão futura) aparece como veio. */
        fun rotuloDe(codigo: String): String = deCodigo(codigo)?.rotulo ?: codigo

        /** Os tipos que o peão pode escolher naquele escopo, na ordem da tela. */
        fun doEscopo(escopo: EscopoAnotacao): List<TipoAnotacao> = values().filter { escopo in it.escopos }
    }
}

/**
 * Anotação que costuma pedir tratamento: só "doente" e "bicheira" sobre um animal.
 * (Machucado e magro variam demais para sugerir um medicamento.) O atalho "Aplicar tratamento"
 * é só uma facilidade: a anotação vale por si e o peão aplica agora, depois ou nunca por aqui.
 */
val AnotacaoCampo.sugereTratamento: Boolean
    get() = animalId != null &&
        (tipo == TipoAnotacao.DOENTE.codigo || tipo == TipoAnotacao.BICHEIRA.codigo)

/**
 * Identificador do registro desta anotação no histórico ([Evento.remotoId]). É o que liga os
 * dois: apagar a anotação pendente apaga o evento, e gravar de novo não duplica (o índice
 * único troca o registro). O prefixo "anotacao:" também protege o evento de ser apagado na
 * renovação do histórico que vem da base, que nunca traz anotação.
 */
fun AnotacaoCampo.chaveNoHistorico(): String = "anotacao:" + chave.ifBlank { "l$id" }

/**
 * A anotação como registro do histórico. A tabela de anotações é limpa 14 dias depois do
 * envio; o histórico guarda para sempre, então a linha do tempo do animal não perde nada.
 * Anotação geral (sem animal) fica com o brinco vazio.
 */
fun AnotacaoCampo.comoEvento(): Evento = Evento(
    fazendaId = fazendaId,
    tipo = TipoEvento.ANOTACAO,
    brinco = brinco?.trim().orEmpty(),
    titulo = "Anotação: ${TipoAnotacao.rotuloDe(tipo)}" + if (urgente) " (urgente)" else "",
    detalhe = observacao.trim().takeIf { it.isNotEmpty() },
    dataHora = dataMillis,
    comHora = true,
    remotoId = chaveNoHistorico()
)

/** Aplicação que foi mesmo registrada (a "Aplicação NÃO registrada" do histórico não conta). */
fun Evento.ehAplicacaoRegistrada(): Boolean =
    tipo == TipoEvento.APLICACAO && !titulo.startsWith("Aplicação NÃO")

/**
 * Quando o animal foi tratado depois desta anotação, ou null se ainda não foi (ou se a
 * anotação não pede tratamento). Vale a primeira aplicação registrada para o mesmo brinco a
 * partir do momento da anotação. Aplicação lançada só com a data (sem hora) vale a partir do
 * início daquele dia. [eventos] pode ser o histórico todo: aqui só entra o que é do brinco.
 */
fun AnotacaoCampo.tratadaEm(eventos: List<Evento>): Long? {
    if (!sugereTratamento) return null
    val alvo = brinco?.trim().orEmpty()
    if (alvo.isEmpty()) return null
    val inicioDoDia = java.util.Calendar.getInstance().apply {
        timeInMillis = dataMillis
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    return eventos
        .filter { it.ehAplicacaoRegistrada() && it.brinco.trim().equals(alvo, ignoreCase = true) }
        .filter { it.dataHora >= if (it.comHora) dataMillis else inicioDoDia }
        .minOfOrNull { it.dataHora }
}

/** Regras da anotação, separadas da tela para poderem ser testadas. */
object RegrasAnotacao {
    const val MAXIMO_OBSERVACAO = 500

    /** Devolve a mensagem do problema, ou null se a anotação pode ser salva. */
    fun validar(
        escopo: EscopoAnotacao,
        temAnimal: Boolean,
        tipo: TipoAnotacao?,
        observacao: String
    ): String? = when {
        escopo == EscopoAnotacao.ANIMAL && !temAnimal ->
            "Informe o animal: passe o bastão ou digite o brinco."
        tipo == null -> "Escolha o que você viu."
        escopo !in tipo.escopos -> "Esse tipo não vale para anotação ${escopo.rotulo.lowercase()}."
        escopo == EscopoAnotacao.GERAL && observacao.isBlank() ->
            "Escreva onde e o que aconteceu (ex.: cerca do pasto 3)."
        tipo == TipoAnotacao.OUTRO && observacao.isBlank() -> "Escreva o que você viu em \"Outro\"."
        observacao.trim().length > MAXIMO_OBSERVACAO ->
            "O texto passou de $MAXIMO_OBSERVACAO letras. Encurte um pouco."
        else -> null
    }
}

@Dao
interface AnotacaoCampoDao {

    @Insert
    suspend fun inserir(anotacao: AnotacaoCampo): Long

    /** Para a tela: as mais recentes primeiro. */
    @Query(
        "SELECT * FROM anotacoes_campo WHERE fazendaId = :fazendaId " +
            "ORDER BY criadoEm DESC, id DESC LIMIT :limite"
    )
    fun observarRecentes(fazendaId: String, limite: Int): Flow<List<AnotacaoCampo>>

    @Query("SELECT * FROM anotacoes_campo WHERE id = :id")
    suspend fun porId(id: Long): AnotacaoCampo?

    /** Tudo o que está no aparelho (para completar o histórico com anotações antigas). */
    @Query("SELECT * FROM anotacoes_campo WHERE fazendaId = :fazendaId")
    suspend fun listarDaFazenda(fazendaId: String): List<AnotacaoCampo>

    /** Para a ficha: as anotações deste animal, as mais recentes primeiro. */
    @Query(
        "SELECT * FROM anotacoes_campo WHERE fazendaId = :fazendaId AND animalId = :animalId " +
            "ORDER BY criadoEm DESC, id DESC LIMIT :limite"
    )
    fun observarDoAnimal(fazendaId: String, animalId: Long, limite: Int): Flow<List<AnotacaoCampo>>

    /** Fila de envio: as que ainda não subiram e não foram recusadas, da mais antiga para a mais nova. */
    @Query(
        "SELECT * FROM anotacoes_campo WHERE fazendaId = :fazendaId " +
            "AND enviadaEm IS NULL AND erroEnvio IS NULL ORDER BY criadoEm, id"
    )
    suspend fun listarPendentes(fazendaId: String): List<AnotacaoCampo>

    @Query(
        "SELECT COUNT(*) FROM anotacoes_campo WHERE fazendaId = :fazendaId " +
            "AND enviadaEm IS NULL AND erroEnvio IS NULL"
    )
    fun contarPendentes(fazendaId: String): Flow<Int>

    @Query("UPDATE anotacoes_campo SET enviadaEm = :quando, talvezEnviada = 0, erroEnvio = NULL WHERE id = :id")
    suspend fun marcarEnviada(id: Long, quando: Long)

    @Query("UPDATE anotacoes_campo SET talvezEnviada = 1 WHERE id = :id")
    suspend fun marcarTalvezEnviada(id: Long)

    /** A base recusou o dado: guarda o motivo e tira da fila (não reenvia igual). */
    @Query("UPDATE anotacoes_campo SET erroEnvio = :motivo WHERE id = :id")
    suspend fun marcarRecusada(id: Long, motivo: String)

    /** O peão pediu para tentar de novo: volta para a fila, com a mesma chave (Idempotency-Key). */
    @Query("UPDATE anotacoes_campo SET erroEnvio = NULL WHERE id = :id AND enviadaEm IS NULL AND erroEnvio IS NOT NULL")
    suspend fun reabrirRecusada(id: Long): Int

    /** Só anotação que não subiu (nem foi enviada) pode ser apagada: a enviada já está na base. */
    @Query("DELETE FROM anotacoes_campo WHERE id = :id AND enviadaEm IS NULL")
    suspend fun excluirPendente(id: Long): Int

    /** Limpeza: anotação já enviada e antiga sai do aparelho. */
    @Query("DELETE FROM anotacoes_campo WHERE fazendaId = :fazendaId AND enviadaEm IS NOT NULL AND enviadaEm < :antesDe")
    suspend fun apagarEnviadasAntigas(fazendaId: String, antesDe: Long)

    /** Logout: o que é desta fazenda sai do aparelho (a base continua com tudo). */
    @Query("DELETE FROM anotacoes_campo WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}
