package br.com.alura.gestbov.balanca

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.bastao.DispositivoPareado
import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.LeitorLinhas
import br.com.alura.gestbov.bastao.StatusBastao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID

/**
 * Peso que aparece no visor do app enquanto a balança oscila/assenta.
 * [em] = quando a leitura chegou (a tela usa para notar a balança calada).
 */
data class PesoAoVivo(
    val kg: Double,
    val status: String,
    val estavel: Boolean,
    val em: Long = System.currentTimeMillis()
)

/**
 * Conexão com o KM-3 Plus (Bluetooth *Clássico* SPP, igual ao bastão). O BLE que o
 * app da COIMMA usa não é tocado aqui.
 *
 * Reaproveita [EstadoBastao]/[StatusBastao]/[DispositivoPareado] e o [LeitorLinhas]
 * do bastão (os nomes dizem "bastão", mas são genéricos). Fica no ViewModel,
 * ao lado do `bastao`.
 */
class BalancaBluetooth(
    context: Context,
    private val escopo: CoroutineScope
) {
    private val app = context.applicationContext
    private val adapter: BluetoothAdapter? =
        app.getSystemService(BluetoothManager::class.java)?.adapter
    private val prefs = app.getSharedPreferences("gestbov_balanca", Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow(EstadoBastao(StatusBastao.DESCONECTADO))
    val estado: StateFlow<EstadoBastao> = _estado.asStateFlow()

    private val _ultimaComunicacao = MutableStateFlow<Long?>(null)
    val ultimaComunicacao: StateFlow<Long?> = _ultimaComunicacao.asStateFlow()

    /** Última leitura válida (para mostrar na tela). Volta a null se a conexão cai. */
    private val _aoVivo = MutableStateFlow<PesoAoVivo?>(null)
    val aoVivo: StateFlow<PesoAoVivo?> = _aoVivo.asStateFlow()

    /** Pesos que assentaram (uma vez por pesagem). Sem replay, como as leituras do bastão. */
    private val _pesosEstaveis = MutableSharedFlow<Double>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val pesosEstaveis: SharedFlow<Double> = _pesosEstaveis.asSharedFlow()

    private var job: Job? = null

    @Volatile
    private var socket: BluetoothSocket? = null

    val disponivel: Boolean get() = adapter != null
    val enderecoSalvo: String? get() = prefs.getString(CHAVE_ENDERECO, null)

    fun temPermissao(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(app, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED

    fun bluetoothLigado(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission") // checado em temPermissao()
    fun pareados(): List<DispositivoPareado> {
        if (!temPermissao()) return emptyList()
        val lista = runCatching { adapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        return lista
            .map { DispositivoPareado(it.name ?: it.address, it.address) }
            .sortedWith(
                compareByDescending<DispositivoPareado> { pareceBalanca(it.nome) }
                    .thenBy { it.nome.lowercase() }
            )
    }

    fun conectarSalvo() {
        val endereco = enderecoSalvo ?: return
        if (job?.isActive == true) return
        conectar(endereco)
    }

    fun conectar(endereco: String) {
        desconectar(esquecer = false)
        if (!temPermissao()) {
            _estado.value = EstadoBastao(StatusBastao.SEM_PERMISSAO)
            return
        }
        prefs.edit().putString(CHAVE_ENDERECO, endereco).apply()
        job = escopo.launch(Dispatchers.IO) { loopConexao(endereco) }
    }

    fun desconectar(esquecer: Boolean = true) {
        _ultimaComunicacao.value = null
        job?.cancel()
        job = null
        socket?.let { runCatching { it.close() } }
        socket = null
        _aoVivo.value = null
        if (esquecer) prefs.edit().remove(CHAVE_ENDERECO).apply()
        if (temPermissao()) _estado.value = EstadoBastao(StatusBastao.DESCONECTADO)
    }

    @SuppressLint("MissingPermission")
    private suspend fun CoroutineScope.loopConexao(endereco: String) {
        val dispositivo = runCatching { adapter?.getRemoteDevice(endereco) }.getOrNull()
        if (dispositivo == null) {
            _estado.value = EstadoBastao(StatusBastao.DESCONECTADO, mensagem = "Balança não encontrada.")
            return
        }
        val nome = runCatching { dispositivo.name }.getOrNull() ?: endereco
        val leitor = LeitorLinhas()
        val filtro = FiltroEstabilidade()
        var tentativas = 0

        fun publicar(e: EstadoBastao) {
            if (isActive) _estado.value = e
        }

        while (isActive) {
            if (!bluetoothLigado()) {
                publicar(EstadoBastao(StatusBastao.BLUETOOTH_DESLIGADO, nome))
                delay(2_000)
                continue
            }

            publicar(
                EstadoBastao(
                    if (tentativas == 0) StatusBastao.CONECTANDO else StatusBastao.RECONECTANDO,
                    nome
                )
            )

            var meu: BluetoothSocket? = null
            try {
                val s = abrirSocket(dispositivo) { criado -> meu = criado; socket = criado }
                if (!isActive) break
                tentativas = 0
                leitor.limpar()
                filtro.limpar()
                publicar(EstadoBastao(StatusBastao.CONECTADO, nome))
                Log.i(TAG, "conectado a $nome")

                val entrada = s.inputStream
                val buffer = ByteArray(256)
                while (isActive) {
                    val n = entrada.read(buffer)
                    if (n < 0) throw IOException("fim do fluxo")
                    for (linha in leitor.alimentar(buffer, n)) {
                        val leitura = extrairPesoBalanca(linha) ?: continue
                        _ultimaComunicacao.value = System.currentTimeMillis()
                        val estavel = filtro.alimentar(leitura.kg)
                        if (isActive) {
                            _aoVivo.value = PesoAoVivo(leitura.kg, leitura.status, filtro.estavelPara(leitura.kg))
                        }
                        if (estavel != null) _pesosEstaveis.tryEmit(estavel)
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "conexão caiu/falhou: ${e.message}")
            } catch (e: SecurityException) {
                publicar(EstadoBastao(StatusBastao.SEM_PERMISSAO))
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "erro inesperado na balança", e)
            } finally {
                meu?.let { runCatching { it.close() } }
                if (socket === meu) socket = null
                if (isActive) _aoVivo.value = null
            }

            if (!isActive) break
            tentativas++
            publicar(
                EstadoBastao(
                    StatusBastao.RECONECTANDO,
                    nome,
                    "Ligue a balança e deixe-a perto do celular."
                )
            )
            delay((tentativas * 2_000L).coerceAtMost(10_000))
        }
    }

    @SuppressLint("MissingPermission")
    private fun abrirSocket(
        d: BluetoothDevice,
        registrar: (BluetoothSocket) -> Unit
    ): BluetoothSocket {
        runCatching { adapter?.cancelDiscovery() }

        val tentativas: List<() -> BluetoothSocket> = listOf(
            { d.createRfcommSocketToServiceRecord(SPP_UUID) },
            { d.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            {
                d.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    .invoke(d, 1) as BluetoothSocket
            }
        )

        var ultimoErro: IOException? = null
        for (criar in tentativas) {
            val s = try {
                criar()
            } catch (e: Exception) {
                if (e is SecurityException) throw e
                continue
            }
            registrar(s)
            try {
                s.connect()
                return s
            } catch (e: IOException) {
                ultimoErro = e
                runCatching { s.close() }
            }
        }
        throw ultimoErro ?: IOException("não foi possível abrir o RFCOMM")
    }

    companion object {
        private const val TAG = "KM3"
        private const val CHAVE_ENDERECO = "endereco"

        /** UUID padrão do perfil Serial Port (SPP). */
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        /** Palpite: o nome real do KM-3 no Bluetooth ainda não foi confirmado. */
        fun pareceBalanca(nome: String): Boolean {
            val n = nome.lowercase()
            return "km" in n || "coimma" in n || "balan" in n
        }
    }
}