package br.com.alura.gestbov

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.AplicacaoPendente
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.Sexo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureTimeMillis

/**
 * "Superlotação" offline: empilha muito mais coisa do que o uso normal na fila do
 * aparelho (aplicações de manejo e animais ainda sem id na base) e confere se o
 * banco aguenta, mantém a ordem e esvazia certo, como a sincronização faz.
 *
 * Roda em banco Room em MEMÓRIA: não toca nos dados reais do app e não usa rede.
 * Rodar: botão direito na classe > Run, ou  ./gradlew connectedDebugAndroidTest
 * (precisa de celular ou emulador conectado).
 */
@RunWith(AndroidJUnit4::class)
class OfflineSuperlotacaoTest {

    private lateinit var db: AppDatabase
    private val fazenda = "fazenda-teste"

    @Before
    fun abrirBanco() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun fecharBanco() = db.close()

    private fun aplicacao(i: Int, criadoEm: Long = i.toLong()) = AplicacaoPendente(
        fazendaId = fazenda,
        animalId = (i % 500).toLong() + 1,
        brinco = "B${i % 500}",
        itemId = "item-${i % 7}",
        itemNome = "Produto ${i % 7}",
        dose = 2.0,
        dataMillis = 1_700_000_000_000L + i,
        observacao = "Via: Subcutânea",
        criadoEm = criadoEm
    )

    private fun animalOffline(i: Int) = Animal(
        fazendaId = fazenda,
        brinco = "A%05d".format(i),
        raca = "Nelore",
        sexo = if (i % 2 == 0) Sexo.MACHO else Sexo.FEMEA,
        categoria = "boi",
        lote = "Lote ${i % 20}"
        // remotoId = null: cadastrado offline, ainda não subiu
    )

    @Test
    fun fila_aguenta_10_mil_aplicacoes_offline() = runBlocking {
        val dao = db.aplicacaoPendenteDao()
        val total = 10_000

        val tInserir = measureTimeMillis {
            db.runInTransaction { runBlocking { for (i in 1..total) dao.inserir(aplicacao(i)) } }
        }
        Log.i(TAG, "inserir $total aplicações: $tInserir ms")

        Assert.assertEquals(total, dao.contar(fazenda).first())

        val tListar = measureTimeMillis {
            val fila = dao.listar(fazenda)
            Assert.assertEquals(total, fila.size)
            // a mais antiga sai primeiro (é a ordem do envio)
            Assert.assertEquals(fila.sortedWith(compareBy({ it.criadoEm }, { it.id })), fila)
        }
        Log.i(TAG, "listar+ordenar: $tListar ms")

        Assert.assertTrue("inserir demorou demais: $tInserir ms", tInserir < 60_000)
        Assert.assertTrue("listar demorou demais: $tListar ms", tListar < 10_000)
    }

    @Test
    fun fila_esvazia_em_ordem_como_a_sincronizacao() = runBlocking {
        val dao = db.aplicacaoPendenteDao()
        db.runInTransaction { runBlocking { for (i in 1..2_000) dao.inserir(aplicacao(i)) } }

        var esperado = 2_000
        var ultimoCriadoEm = Long.MIN_VALUE
        for (p in dao.listar(fazenda)) {
            Assert.assertTrue("fora de ordem", p.criadoEm >= ultimoCriadoEm)
            ultimoCriadoEm = p.criadoEm
            dao.excluir(p.id)          // "enviou": sai da fila
            esperado--
            if (esperado % 500 == 0) Assert.assertEquals(esperado, dao.contar(fazenda).first())
        }
        Assert.assertEquals(0, dao.contar(fazenda).first())
    }

    @Test
    fun varios_lotes_ao_mesmo_tempo_nao_perdem_registro() = runBlocking {
        val dao = db.aplicacaoPendenteDao()
        val trabalhadores = 8
        val porTrabalhador = 500

        (0 until trabalhadores).map { t ->
            async(Dispatchers.IO) {
                for (i in 1..porTrabalhador) dao.inserir(aplicacao(t * porTrabalhador + i))
            }
        }.awaitAll()

        Assert.assertEquals(trabalhadores * porTrabalhador, dao.contar(fazenda).first())
    }

    @Test
    fun fazendas_diferentes_nao_misturam_a_fila() = runBlocking {
        val dao = db.aplicacaoPendenteDao()
        for (i in 1..300) dao.inserir(aplicacao(i))
        for (i in 1..200) dao.inserir(aplicacao(i).copy(fazendaId = "outra-fazenda"))

        Assert.assertEquals(300, dao.contar(fazenda).first())
        Assert.assertEquals(200, dao.contar("outra-fazenda").first())
        Assert.assertTrue(dao.listar(fazenda).all { it.fazendaId == fazenda })
    }

    @Test
    fun cinco_mil_animais_cadastrados_offline_ficam_pendentes_sem_duplicar() = runBlocking {
        val dao = db.animalDao()
        val total = 5_000

        val t = measureTimeMillis {
            val ids = dao.inserirIgnorandoDuplicados((1..total).map { animalOffline(it) })
            Assert.assertEquals(total, ids.count { it != -1L })
        }
        Log.i(TAG, "inserir $total animais offline: $t ms")

        // mesmo brinco de novo (usuário repetiu o cadastro sem internet): ignorado
        val repetidos = dao.inserirIgnorandoDuplicados((1..100).map { animalOffline(it) })
        Assert.assertTrue(repetidos.all { it == -1L })

        val lista = dao.listar(fazenda)
        Assert.assertEquals(total, lista.size)
        // é essa a conta da faixa "N animais aguardando envio"
        Assert.assertEquals(total, lista.count { it.remotoId == null })
        Assert.assertTrue("inserir animais demorou demais: $t ms", t < 30_000)
    }

    private companion object {
        const val TAG = "SuperlotacaoOffline"
    }
}