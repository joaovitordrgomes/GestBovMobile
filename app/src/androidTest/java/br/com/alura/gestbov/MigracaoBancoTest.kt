package br.com.alura.gestbov

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alura.gestbov.data.AplicacaoPendente
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.Fornecedor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Atualização do app com dados antigos no aparelho: cria o banco como ele era na
 * versão 4 (1º commit do projeto; nenhum aparelho tem versão menor), com dados,
 * e abre com o app atual (v9). Usa um arquivo próprio, nunca o gestbov.db real.
 */
@RunWith(AndroidJUnit4::class)
class MigracaoBancoTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val nome = "teste_migracao.db"

    @Before @After
    fun apagar() {
        ctx.deleteDatabase(nome)
    }

    /** Esquema exato que o Room gerava para as entidades da versão 4 (commit c3ac844). */
    private fun criarBancoV4(): Unit = SQLiteDatabase.openOrCreateDatabase(ctx.getDatabasePath(nome), null).use { db ->
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `animais` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`fazendaId` TEXT NOT NULL, `brinco` TEXT NOT NULL, `raca` TEXT NOT NULL, `sexo` TEXT NOT NULL, " +
                "`categoria` TEXT NOT NULL, `lote` TEXT NOT NULL, `pesoAtual` REAL, `origem` TEXT, `rfid` TEXT, " +
                "`sisbov` TEXT, `rgd` TEXT, `rgn` TEXT, `pai` TEXT, `matriz` TEXT, `nome` TEXT NOT NULL, " +
                "`pasto` TEXT NOT NULL, `protocoloEntrada` TEXT NOT NULL, `observacoes` TEXT NOT NULL, " +
                "`dataNascimento` INTEGER, `criadoEm` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_animais_fazendaId_brinco` ON `animais` (`fazendaId`, `brinco`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `lotes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`fazendaId` TEXT NOT NULL, `nome` TEXT NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_lotes_fazendaId_nome` ON `lotes` (`fazendaId`, `nome`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'hash-da-v4')")

        // dados de quem já usava o app
        for (i in 1..300) {
            db.execSQL(
                "INSERT INTO animais (fazendaId, brinco, raca, sexo, categoria, lote, pesoAtual, nome, pasto, " +
                    "protocoloEntrada, observacoes, dataNascimento, criadoEm) VALUES " +
                    "('faz-1', '${1000 + i}', 'Nelore', 'M', 'Boi', 'Lote ${i % 5}', ${200.0 + i}, 'Boi $i', " +
                    "'Pasto A', '', 'obs çã 🐄 $i', ${1_600_000_000_000L + i}, ${1_700_000_000_000L + i})"
            )
        }
        db.execSQL("INSERT INTO lotes (fazendaId, nome) VALUES ('faz-1', 'Lote 1'), ('faz-1', 'Lote 2')")
        db.version = 4
    }

    @Test
    fun atualizaDaV4ParaAAtual_semPerderDados() = runBlocking {
        criarBancoV4()

        val room = Room.databaseBuilder(ctx, AppDatabase::class.java, nome)
            .addMigrations(*AppDatabase.MIGRACOES)
            .build()
        try {
            // abrir dispara as migrações e a validação do Room (lança erro se o esquema não bater)
            val versao = room.openHelper.writableDatabase.version
            Log.i("MigracaoBanco", "abriu na versão $versao")
            assertEquals(9, versao)

            val animais = room.animalDao().listar("faz-1")
            assertEquals("nenhum animal perdido", 300, animais.size)
            val a = animais.first { it.brinco == "1001" }
            assertEquals("Boi 1", a.nome)
            assertEquals(201.0, a.pesoAtual!!, 0.0)
            assertEquals("obs çã 🐄 1", a.observacoes)
            assertEquals(1_600_000_000_001L, a.dataNascimento)
            assertNull("ainda não sincronizado", a.remotoId)
            assertNull(a.fornecedorId)

            // as tabelas novas funcionam
            room.eventoDao().inserir(listOf(Evento(fazendaId = "faz-1", tipo = "pesagem", brinco = "1001",
                titulo = "Pesagem registrada", dataHora = System.currentTimeMillis())))
            room.fornecedorDao().inserir(Fornecedor(fazendaId = "faz-1", nome = "Fazenda Boa Vista"))
            room.aplicacaoPendenteDao().inserir(AplicacaoPendente(fazendaId = "faz-1", animalId = a.id,
                brinco = a.brinco, itemId = "i1", itemNome = "Vacina", dose = 2.0,
                dataMillis = System.currentTimeMillis(), observacao = ""))
            assertEquals(1, room.aplicacaoPendenteDao().contar("faz-1").first())
            assertTrue(room.eventoDao().observar("faz-1").first().isNotEmpty())

            // o índice único continua valendo depois da migração
            val ids = room.animalDao().inserirIgnorandoDuplicados(listOf(a.copy(id = 0)))
            assertEquals("brinco repetido continua bloqueado", -1L, ids.single())
        } finally {
            room.close()
        }
    }
}
