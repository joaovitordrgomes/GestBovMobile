package br.com.alura.gestbov.bastao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeitorLinhasTest {

    private fun LeitorLinhas.texto(s: String) = alimentar(s.toByteArray())

    @Test
    fun leituraInteira() {
        assertEquals(listOf("982000476402432"), LeitorLinhas().texto("982000476402432\r\n"))
    }

    @Test
    fun leituraPartidaEmPedacos() {
        val l = LeitorLinhas()
        assertEquals(emptyList<String>(), l.texto("98200047"))
        assertEquals(listOf("982000476402432"), l.texto("6402432\r\n"))
    }

    @Test
    fun duasLeiturasNoMesmoPedaco() {
        assertEquals(
            listOf("982000476402432", "982000476402433"),
            LeitorLinhas().texto("982000476402432\r\n982000476402433\r\n")
        )
    }

    @Test
    fun respeitaQuantidadeLida() {
        val buf = "982000476402432\r\nLIXO".toByteArray()
        assertEquals(listOf("982000476402432"), LeitorLinhas().alimentar(buf, 17))
    }

    @Test
    fun descartaLixoSemTerminador() {
        val l = LeitorLinhas(tamanhoMaximo = 20)
        assertEquals(emptyList<String>(), l.texto("x".repeat(25) + "\r\n"))
        assertEquals(listOf("982000476402432"), l.texto("982000476402432\n"))
    }

    @Test
    fun validaCodigo() {
        assertEquals("982000476402432", extrairCodigoRfid("982000476402432"))
        assertEquals("982000476402432", extrairCodigoRfid(" 982 000476402432 "))
        assertEquals("076000000000001", extrairCodigoRfid("076000000000001"))
        assertNull(extrairCodigoRfid("98200047640243"))
        assertNull(extrairCodigoRfid("9820004764024321"))
        assertNull(extrairCodigoRfid("E8542E7FE-0-0"))
        assertNull(extrairCodigoRfid(""))
    }

    @Test
    fun filtroRepetidas() {
        var t = 0L
        val f = FiltroRepetidas(janelaMs = 1_500) { t }
        assertTrue(f.aceitar("A"))
        t = 500; assertFalse(f.aceitar("A"))
        t = 1_200; assertFalse(f.aceitar("A")) // gatilho segurado: janela desliza
        t = 1_300; assertTrue(f.aceitar("B"))
        t = 1_400; assertTrue(f.aceitar("A"))
        t = 5_000; assertTrue(f.aceitar("A"))
    }
}
