package br.com.alura.gestbov.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lotes",
    indices = [
        Index(
            value = ["fazendaId", "nome"],
            unique = true
        )
    ]
)
data class Lote(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fazendaId: String,
    val nome: String
)
