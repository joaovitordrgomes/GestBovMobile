package br.com.alura.gestbov.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Como o celular estava na hora da foto. A estimativa de peso usa para calcular a distância até o
 * animal. Os nomes e os sinais são os do contrato (docs/fotos.md do backend).
 */
data class InclinacaoFoto(
    /** Ângulo da câmera com o horizonte: 0 = reta, negativo = para baixo, positivo = para cima. */
    val inclinacao: Double,
    /**
     * Quanto a foto, já na orientação certa, saiu tombada: 0 = nivelada, positivo = celular tombado no
     * sentido horário, visto por quem fotografa. null = câmera quase reta para o chão ou para o céu,
     * onde esse ângulo não existe.
     */
    val rotacao: Double?
)

/**
 * Calcula os ângulos a partir da gravidade medida pelo sensor (eixos do Android: x para a direita da
 * tela, y para o alto da tela, z para fora dela; parado em pé dá y = +9,8). A câmera traseira aponta
 * para -z. [rotacaoDaFoto] é o targetRotation da captura (Surface.ROTATION_*). null = leitura inválida.
 */
internal fun calcularInclinacao(x: Double, y: Double, z: Double, rotacaoDaFoto: Int): InclinacaoFoto? {
    val total = sqrt(x * x + y * y + z * z)
    if (!total.isFinite() || total < 1.0) return null // celular em queda ou sensor com defeito
    val inclinacao = Math.toDegrees(asin((-z / total).coerceIn(-1.0, 1.0)))
    val rotacao = if (hypot(x, y) / total < 0.1) null else {
        val giro = Math.toDegrees(atan2(-x, y)) // 0 = em pé, 90 = deitado no sentido horário
        val esperado = when (rotacaoDaFoto) {
            Surface.ROTATION_270 -> 90.0
            Surface.ROTATION_180 -> 180.0
            Surface.ROTATION_90 -> 270.0
            else -> 0.0
        }
        // diferença entre -180 e 180
        ((giro - esperado) % 360.0 + 540.0) % 360.0 - 180.0
    }
    return InclinacaoFoto(inclinacao.duasCasas(), rotacao?.duasCasas())
}

/** O + 0.0 troca -0.0 por 0.0. */
private fun Double.duasCasas(): Double = (this * 100).roundToLong() / 100.0 + 0.0

/**
 * Lê a gravidade enquanto a câmera está aberta. Usa o sensor de gravidade; celular que não tem
 * (costuma ser o sem giroscópio) usa o acelerômetro. A média do último instante tira o tremor da mão.
 * Sem nenhum dos dois, [medir] devolve null e a foto segue sem a inclinação.
 */
class MedidorInclinacao(contexto: Context) : SensorEventListener {
    private class Leitura(val quando: Long, val x: Float, val y: Float, val z: Float)

    private val gerente = contexto.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor = gerente?.let {
        it.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: it.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    private val leituras = ArrayDeque<Leitura>()

    fun ligar() {
        sensor?.let { gerente?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun desligar() {
        gerente?.unregisterListener(this)
        leituras.clear()
    }

    /** A inclinação de agora (média dos últimos [JANELA_MS]). [rotacaoDaFoto]: ver [calcularInclinacao]. */
    fun medir(rotacaoDaFoto: Int): InclinacaoFoto? {
        val desde = SystemClock.elapsedRealtime() - JANELA_MS
        val recentes = leituras.filter { it.quando >= desde }
        if (recentes.isEmpty()) return null
        return calcularInclinacao(
            recentes.sumOf { it.x.toDouble() } / recentes.size,
            recentes.sumOf { it.y.toDouble() } / recentes.size,
            recentes.sumOf { it.z.toDouble() } / recentes.size,
            rotacaoDaFoto
        )
    }

    override fun onSensorChanged(evento: SensorEvent) {
        val agora = SystemClock.elapsedRealtime()
        leituras.addLast(Leitura(agora, evento.values[0], evento.values[1], evento.values[2]))
        while (leituras.first().quando < agora - JANELA_MS) leituras.removeFirst()
    }

    override fun onAccuracyChanged(sensor: Sensor?, precisao: Int) = Unit

    private companion object {
        const val JANELA_MS = 300L
    }
}
