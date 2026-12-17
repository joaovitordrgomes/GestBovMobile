package br.com.alura.gestbov.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object Sexo {
    const val MACHO = "M"
    const val FEMEA = "F"
}

/**
 * Animal do rebanho. Fica salvo no SQLite do aparelho (Room), separado por fazenda,
 * então dois usuários de fazendas diferentes no mesmo celular não veem os dados um do outro.
 */
@Entity(
    tableName = "animais",
    indices = [Index(value = ["fazendaId", "brinco"], unique = true)]
)
data class Animal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    val brinco: String,
    val raca: String,
    val sexo: String,              // Sexo.MACHO | Sexo.FEMEA
    val categoria: String,
    val lote: String,
    val pesoAtual: Double? = null, // kg
    val origem: String? = null,
    val fornecedorId: Long? = null,
    val rfid: String? = null,
    val sisbov: String? = null,
    val rgd: String? = null,
    val rgn: String? = null,
    val pai: String? = null,
    val matriz: String? = null,
    // Campos novos (mesmos do site) — v4 da migração
    val nome: String = "",
    val pasto: String = "",
    val protocoloEntrada: String = "",
    val observacoes: String = "",
    val dataNascimento: Long? = null, // epoch millis; null = desconhecida
    val criadoEm: Long = System.currentTimeMillis(),
    /** id do animal no banco da fazenda (null = ainda não sincronizado com a base). */
    val remotoId: String? = null,
    /**
     * Compra (id na base) de onde o animal veio. Com ela a base calcula o custo do animal e
     * conta quantos da compra já chegaram. null = sem compra.
     */
    val compraId: String? = null,
    /** Peso na chegada (cadastro). O peso atual muda a cada pesagem; este não. */
    val pesoEntrada: Double? = null
)

@Entity(
    tableName = "fornecedores",
    indices = [Index(value = ["fazendaId", "nome"], unique = true)]
)
data class Fornecedor(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fazendaId: String,
    val nome: String
)