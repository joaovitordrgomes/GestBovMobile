package br.com.alura.gestbov.bastao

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

enum class StatusBastao {
    SEM_PERMISSAO,
    BLUETOOTH_DESLIGADO,
    DESCONECTADO,
    CONECTANDO,
    CONECTADO,
    RECONECTANDO
}

data class EstadoBastao(
    val status: StatusBastao,
    val nome: String? = null,
    val mensagem: String? = null
)

data class DispositivoPareado(val nome: String, val endereco: String)

/**
 * Camada 4 — conexão. O RS420 é Bluetooth *Clássico* SPP (porta serial sem fio),
 * não BLE: abre-se um socket RFCOMM com o UUID padrão de SPP e lê-se o InputStream,
 * do mesmo jeito que o site lê a COM5 pela Web Serial.
 *
 * O pareamento (PIN 1234) é feito uma vez nas configurações do Android; aqui só
 * se conecta a um aparelho já pareado.
 *
 * Fica no ViewModel, então a conexão sobrevive à troca de telas e à rotação.
 */
class BastaoBluetooth(
    context: Context,
    private val escopo: CoroutineScope
) {
    private val app = context.applicationContext
    private val adapter: BluetoothAdapter? =
        app.getSystemService(BluetoothManager::class.java)?.adapter
    private val prefs = app.getSharedPreferences("gestbov_bastao", Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow(EstadoBastao(StatusBastao.DESCONECTADO))
    val estado: StateFlow<EstadoBastao> = _estado.asStateFlow()

    private val _ultimaComunicacao = MutableStateFlow<Long?>(null)
    val ultimaComunicacao: StateFlow<Long?> = _ultimaComunicacao.asStateFlow()

    /**
     * Códigos de 15 dígitos já validados. SharedFlow sem replay: só quem está
     * coletando na hora recebe (leitura sem tela ouvindo é descartada, como no site).
     */
    private val _leituras = MutableSharedFlow<String>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val leituras: SharedFlow<String> = _leituras.asSharedFlow()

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
            // o bastão primeiro (nome costuma ter RS420 / Allflex)
            .sortedWith(compareByDescending<DispositivoPareado> { pareceBastao(it.nome) }
                .thenBy { it.nome.lowercase() })
    }

    /** Reconecta ao último bastão usado, se houver (chamado ao entrar no app). */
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

    /** [esquecer] = true: não reconecta sozinho na próxima vez que abrir o app. */
    fun desconectar(esquecer: Boolean = true) {
        _ultimaComunicacao.value = null
        // 1º cancela (isActive vira false na hora, o job antigo para de mexer no estado);
        // 2º fecha o socket: read()/connect() bloqueiam a thread e só o close() destrava
        job?.cancel()
        job = null
        socket?.let { runCatching { it.close() } }
        socket = null
        if (esquecer) prefs.edit().remove(CHAVE_ENDERECO).apply()
        if (temPermissao()) _estado.value = EstadoBastao(StatusBastao.DESCONECTADO)
    }

    @SuppressLint("MissingPermission")
    private suspend fun CoroutineScope.loopConexao(endereco: String) {
        val dispositivo = runCatching { adapter?.getRemoteDevice(endereco) }.getOrNull()
        if (dispositivo == null) {
            _estado.value = EstadoBastao(StatusBastao.DESCONECTADO, mensagem = "Bastão não encontrado.")
            return
        }
        val nome = runCatching { dispositivo.name }.getOrNull() ?: endereco
        val leitor = LeitorLinhas()
        val filtro = FiltroRepetidas()
        var tentativas = 0

        // só o job atual publica estado (um job cancelado não sobrescreve o novo)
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
                publicar(EstadoBastao(StatusBastao.CONECTADO, nome))
                Log.i(TAG, "conectado a $nome")

                val entrada = s.inputStream
                val buffer = ByteArray(256)
                while (isActive) {
                    val n = entrada.read(buffer) // bloqueia até chegar algo
                    if (n < 0) throw IOException("fim do fluxo")
                    for (linha in leitor.alimentar(buffer, n)) {
                        val codigo = extrairCodigoRfid(linha) ?: continue
                        _ultimaComunicacao.value = System.currentTimeMillis()
                        if (filtro.aceitar(codigo)) _leituras.tryEmit(codigo)
                    }
                }
            } catch (e: IOException) {
                // bastão desligou, saiu de alcance ou a conexão caiu: tenta de novo
                Log.w(TAG, "conexão caiu/falhou: ${e.message}")
            } catch (e: SecurityException) {
                // usuário tirou a permissão nas configurações com o app aberto
                publicar(EstadoBastao(StatusBastao.SEM_PERMISSAO))
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // qualquer outra falha não pode derrubar o app (exceção solta no viewModelScope = crash)
                Log.e(TAG, "erro inesperado no bastão", e)
            } finally {
                // fecha só o socket deste job (o atual pode já ser de outro)
                meu?.let { runCatching { it.close() } }
                if (socket === meu) socket = null
            }

            if (!isActive) break
            tentativas++
            publicar(
                EstadoBastao(
                    StatusBastao.RECONECTANDO,
                    nome,
                    "Ligue o bastão e deixe-o perto do celular."
                )
            )
            delay((tentativas * 2_000L).coerceAtMost(10_000))
        }
    }

    /**
     * Tenta 3 jeitos de abrir o RFCOMM. Alguns aparelhos/firmwares recusam o
     * primeiro (seguro via SDP) e aceitam o canal 1 direto.
     */
    @SuppressLint("MissingPermission")
    private fun abrirSocket(
        d: BluetoothDevice,
        registrar: (BluetoothSocket) -> Unit
    ): BluetoothSocket {
        // descoberta em andamento deixa o connect() lento/instável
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
            registrar(s) // antes do connect(): assim o desconectar() consegue abortá-lo
            try {
                s.connect() // bloqueia até conectar ou falhar (~5–12 s)
                return s
            } catch (e: IOException) {
                ultimoErro = e
                runCatching { s.close() }
            }
        }
        throw ultimoErro ?: IOException("não foi possível abrir o RFCOMM")
    }

    companion object {
        private const val TAG = "RS420"
        private const val CHAVE_ENDERECO = "endereco"

        /** UUID padrão do perfil Serial Port (SPP). */
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        fun pareceBastao(nome: String): Boolean {
            val n = nome.lowercase()
            return "rs4" in n || "allflex" in n || "rs3" in n || "stick" in n
        }
    }
}
