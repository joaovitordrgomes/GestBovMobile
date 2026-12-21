package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** Contas da inclinação da foto. Os números são os do Surface.ROTATION_* (0, 1 = 90, 2 = 180, 3 = 270). */
class InclinacaoCelularTest {
    private val g = 9.81

    @Test
    fun emPeEReto() = assertEquals(InclinacaoFoto(0.0, 0.0), calcularInclinacao(0.0, g, 0.0, 0))

    @Test
    fun paraBaixoENegativoEParaCimaEPositivo() {
        val a = Math.toRadians(16.7)
        assertEquals(-16.7, calcularInclinacao(0.0, g * cos(a), g * sin(a), 0)!!.inclinacao, 0.01)
        assertEquals(16.7, calcularInclinacao(0.0, g * cos(a), -g * sin(a), 0)!!.inclinacao, 0.01)
    }

    @Test
    fun deitadoDosDoisLadosFicaNivelado() {
        // topo do celular para a direita (sentido horário): o lado esquerdo (-x) fica para cima
        assertEquals(InclinacaoFoto(0.0, 0.0), calcularInclinacao(-g, 0.0, 0.0, 3))
        assertEquals(InclinacaoFoto(0.0, 0.0), calcularInclinacao(g, 0.0, 0.0, 1))
    }

    @Test
    fun tombadoNoSentidoHorarioEPositivo() {
        val a = Math.toRadians(5.0)
        assertEquals(5.0, calcularInclinacao(-g * sin(a), g * cos(a), 0.0, 0)!!.rotacao!!, 0.01)
        assertEquals(-5.0, calcularInclinacao(g * sin(a), g * cos(a), 0.0, 0)!!.rotacao!!, 0.01)
    }

    @Test
    fun retoParaOChaoNaoTemRotacao() {
        val r = calcularInclinacao(0.0, 0.0, g, 0)!!
        assertEquals(-90.0, r.inclinacao, 0.01)
        assertNull(r.rotacao)
    }

    @Test
    fun leituraInvalidaENula() {
        assertNull(calcularInclinacao(0.0, 0.0, 0.0, 0))
        assertNull(calcularInclinacao(Double.NaN, 1.0, 1.0, 0))
    }
}
