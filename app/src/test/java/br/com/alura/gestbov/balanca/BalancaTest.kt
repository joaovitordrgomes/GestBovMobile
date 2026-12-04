package br.com.alura.gestbov.balanca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserBalancaTest {

    @Test
    fun linhaReal_doKM3() {
        val l = extrairPesoBalanca("6340.0kg(00)")
        assertNotNull(l)
        assertEquals(6340.0, l!!.kg, 0.0)
        assertEquals("00", l.status)
    }

    @Test
    fun aceitaVirgula_espacosEMaiusculas() {
        val l = extrairPesoBalanca("  412,5 KG (00) ")
        assertEquals(412.5, l!!.kg, 0.0)
    }

    @Test
    fun lixoNaoViraPeso() {
        assertNull(extrairPesoBalanca(""))
        assertNull(extrairPesoBalanca("abc"))
        assertNull(extrairPesoBalanca("6340.0"))
        assertNull(extrairPesoBalanca("6340.0kg"))      // linha cortada
        assertNull(extrairPesoBalanca("kg(00)"))
        assertNull(extrairPesoBalanca("63 40.0kg(00)")) // dígitos separados
    }
}

class FiltroEstabilidadeTest {

    private var t = 0L
    private fun filtro() = FiltroEstabilidade(agora = { t })

    /** Manda [kg] a cada 100 ms até [ateMs]; devolve o primeiro peso estável (ou null). */
    private fun FiltroEstabilidade.alimentarAte(ateMs: Long, kg: (Long) -> Double): Double? {
        var achado: Double? = null
        while (t <= ateMs) {
            val r = alimentar(kg(t))
            if (r != null && achado == null) achado = r
            t += 100
        }
        return achado
    }

    @Test
    fun pesoParado_travaDepoisDeUmSegundo() {
        val f = filtro()
        assertNull(f.alimentarAte(900) { 312.0 })      // ainda não deu 1 s
        assertFalse(f.travado)
        assertEquals(312.0, f.alimentarAte(1_500) { 312.0 }!!, 0.0)
        assertTrue(f.travado)
    }

    @Test
    fun oscilacaoDoEquipamentoSemCelula_nuncaTrava() {
        val f = filtro()
        // 6410 <-> 6420 por 10 s, como na balança sem célula
        assertNull(f.alimentarAte(10_000) { if ((it / 100) % 2 == 0L) 6410.0 else 6420.0 })
        assertFalse(f.travado)
    }

    @Test
    fun mesmoAnimalEmCima_naoRepete() {
        val f = filtro()
        f.alimentarAte(1_500) { 312.0 }
        assertNull(f.alimentarAte(6_000) { 312.2 })
    }

    @Test
    fun animalSai_eOutroEntra_travaDeNovo() {
        val f = filtro()
        f.alimentarAte(1_500) { 312.0 }
        t = 2_000
        f.alimentarAte(2_500) { 0.0 }                  // balança vazia destrava
        assertFalse(f.travado)
        t = 3_000
        assertEquals(455.0, f.alimentarAte(4_500) { 455.0 }!!, 0.0)
    }

    @Test
    fun abaixoDoPesoMinimo_nuncaTrava() {
        val f = filtro()
        assertNull(f.alimentarAte(5_000) { 5.0 })
    }

    @Test
    fun animalSeMexendo_soTravaQuandoAssenta() {
        val f = filtro()
        // 2 s balançando ±5 kg, depois assenta em 300
        val r = f.alimentarAte(5_000) { if (it < 2_000) 300.0 + (if ((it / 100) % 2 == 0L) 5 else -5) else 300.0 }
        assertEquals(300.0, r!!, 0.0)
        assertTrue(t > 3_000) // travou depois de assentar, não durante o balanço
    }

    @Test
    fun visorSoDizEstavelSeALeituraAtualEstaParada() {
        val f = filtro()
        f.alimentarAte(1_500) { 731.0 }          // travou em 731
        assertTrue(f.estavelPara(731.0))
        assertFalse(f.estavelPara(737.0))        // ainda subindo: não é estável
        assertFalse(f.estavelPara(744.0))
    }
}