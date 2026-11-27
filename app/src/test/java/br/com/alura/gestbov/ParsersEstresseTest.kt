package br.com.alura.gestbov

import br.com.alura.gestbov.ui.idadeEmMeses
import br.com.alura.gestbov.ui.mesesParaData
import br.com.alura.gestbov.ui.toDataOrNull
import br.com.alura.gestbov.ui.toDataTexto
import br.com.alura.gestbov.ui.toDoseOrNull
import br.com.alura.gestbov.ui.toPesoOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.system.measureTimeMillis

/** Bordas dos conversores de peso e data usados em todos os formulários. */
class ParsersEstresseTest {

    // ------------------------------------------------------------ peso: o que deve passar
    @Test fun pesoVirgula() = assertEquals(512.5, "512,5".toPesoOrNull()!!, 0.0)
    @Test fun pesoPonto() = assertEquals(512.5, " 512.5 ".toPesoOrNull()!!, 0.0)
    @Test fun pesoZeroENegativo() { assertNull("0".toPesoOrNull()); assertNull("-5".toPesoOrNull()) }
    @Test fun pesoTexto() { assertNull("abc".toPesoOrNull()); assertNull("".toPesoOrNull()); assertNull("12kg".toPesoOrNull()) }
    @Test fun pesoNaN() = assertNull("NaN".toPesoOrNull())

    // ------------------------------------------------- peso: absurdos que DEVERIAM ser recusados
    @Test fun pesoInfinito() = assertNull("Infinity deveria ser recusado", "Infinity".toPesoOrNull())
    @Test fun pesoNotacaoCientifica() = assertNull("1e308 deveria ser recusado", "1e308".toPesoOrNull())
    @Test fun pesoHexadecimal() = assertNull("0x1p8 deveria ser recusado", "0x1p8".toPesoOrNull())
    @Test fun pesoAcimaDoRealista() = assertNull("99.999.999 kg deveria ser recusado", "99999999".toPesoOrNull())
    @Test fun pesoMilharBrasileiro() =
        // "1.000,5" vira "1.000.5" -> inválido. Correto recusar, mas o usuário não entende o motivo.
        assertNull("1.000,5".toPesoOrNull())

    @Test fun pesoLimite() {
        assertEquals(2000.0, "2000".toPesoOrNull()!!, 0.0)
        assertNull("2000,01".toPesoOrNull())
        assertEquals(0.5, "0,5".toPesoOrNull()!!, 0.0)
        assertNull("250,555".toPesoOrNull()) // 3 casas não é peso
        assertNull("2 50".toPesoOrNull())
    }

    // ------------------------------------------------------------------ dose
    @Test fun doseNormal() {
        assertEquals(2.5, "2,5".toDoseOrNull()!!, 0.0)
        assertEquals(0.005, "0,005".toDoseOrNull()!!, 0.0)
        assertEquals(5000.0, "5000".toDoseOrNull()!!, 0.0) // acima do limite de peso, ainda é dose válida
    }
    @Test fun doseInvalida() {
        for (d in listOf("0", "-1", "abc", "Infinity", "1e3", "0x1p8", "10001", "1,0001", "")) {
            assertNull("dose '$d'", d.toDoseOrNull())
        }
    }

    // ------------------------------------------------------------------ datas
    @Test fun dataValida() = assertNotNull("23/11/2026".toDataOrNull())
    @Test fun bissextoValido() = assertNotNull("29/02/2024".toDataOrNull())
    @Test fun bissextoInvalido() = assertNull("29/02/2025".toDataOrNull())
    @Test fun dia31EmFevereiro() = assertNull("31/02/2026".toDataOrNull())
    @Test fun diaZero() = assertNull("00/01/2026".toDataOrNull())
    @Test fun semZeros() = assertNull("1/1/2026".toDataOrNull())
    @Test fun letras() = assertNull("aa/bb/cccc".toDataOrNull())
    @Test fun anoUm() = assertNull("01/01/0001 deveria ser recusado (ano 1)", "01/01/0001".toDataOrNull())
    @Test fun anoMuitoAntigo() = assertNull("01/01/1800 deveria ser recusado", "01/01/1800".toDataOrNull())

    @Test fun idaRVolta() {
        val d = "15/08/2025".toDataOrNull()!!
        assertEquals("15/08/2025", d.toDataTexto())
    }

    @Test fun idadeDeDataFuturaEhZero() =
        assertEquals(0, idadeEmMeses(System.currentTimeMillis() + 400L * 86_400_000))

    @Test fun idadeMesesIdaEVolta() {
        for (m in listOf(0, 1, 11, 12, 24, 120, 999)) {
            assertEquals("idade $m meses", m, idadeEmMeses(mesesParaData(m)))
        }
    }

    /** Thread-safety: SimpleDateFormat global compartilhado entre threads. */
    @Test fun dataEmVariasThreadsAoMesmoTempo() {
        val erros = java.util.concurrent.atomic.AtomicInteger()
        val t = measureTimeMillis {
            (1..8).map {
                Thread {
                    repeat(5_000) { i ->
                        val dia = (i % 28) + 1
                        val txt = "%02d/03/2024".format(dia)
                        val r = txt.toDataOrNull()
                        if (r == null || r.toDataTexto() != txt) erros.incrementAndGet()
                    }
                }.apply { start() }
            }.forEach { it.join() }
        }
        println("40.000 conversões de data em 8 threads: $t ms, erros=${erros.get()}")
        assertEquals("conversões erradas em concorrência", 0, erros.get())
    }
}
