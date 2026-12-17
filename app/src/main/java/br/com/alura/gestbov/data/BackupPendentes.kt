package br.com.alura.gestbov.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import com.google.gson.Gson
import java.io.File

/**
 * Cópia do que está só no celular (animais sem id na base + as filas de aplicações, pesagens,
 * anotações, trocas de lote/pasto e edições), num
 * arquivo JSON em Downloads/GestBov. Downloads é a pasta pública: o arquivo NÃO some se o
 * app for desinstalado (o banco do Room some). Depois de reinstalar, "Restaurar backup"
 * lê o arquivo e devolve os registros para a fila de envio.
 */
class BackupPendentes(contexto: Context) {

    private val app = contexto.applicationContext
    private val prefs = app.getSharedPreferences("gestbov_backup", Context.MODE_PRIVATE)
    private val gson = Gson()

    data class Conteudo(
        val versao: Int = 1,
        val fazendaId: String = "",
        val geradoEm: Long = 0L,
        val animais: List<Animal> = emptyList(),
        val aplicacoes: List<AplicacaoPendente> = emptyList(),
        /**
         * Os campos abaixo não existem em backups antigos. O Gson ignora o valor padrão do Kotlin
         * e deixa null nesse caso: por isso são anuláveis (quem lê usa orEmpty()).
         */
        val pesagens: List<PesagemPendente>? = null,
        /** Anotações de campo ainda não enviadas. */
        val anotacoes: List<AnotacaoCampo>? = null,
        /** Trocas de lote/pasto na fila (mover vários). */
        val transferencias: List<TransferenciaPendente>? = null,
        /** Edições pela ficha na fila. */
        val edicoes: List<EdicaoPendente>? = null,
        /** Animais da base com edição na fila: a edição só existe na versão do celular deles. */
        val animaisEditados: List<Animal>? = null
    )

    private fun nomeArquivo(fazendaId: String) = "gestbov-pendentes-${fazendaId.take(8)}.json"

    /** Grava (sobrescreve) o backup da fazenda. false = não deu para gravar. */
    fun gravar(conteudo: Conteudo): Boolean {
        val bytes = gson.toJson(conteudo).toByteArray(Charsets.UTF_8)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) gravarEmDownloads(conteudo.fazendaId, bytes)
            else gravarNaPastaDoApp(conteudo.fazendaId, bytes)
        } catch (e: Exception) {
            Log.w(TAG, "Backup: não consegui gravar: $e")
            false
        }
    }

    /**
     * Android 10+: MediaStore, sem pedir permissão. Reaproveita o mesmo arquivo (uri guardada);
     * se ele foi apagado, cria outro.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun gravarEmDownloads(fazendaId: String, bytes: ByteArray): Boolean {
        val resolver = app.contentResolver
        val chave = "uri_$fazendaId"
        prefs.getString(chave, null)?.let { salvo ->
            val ok = runCatching {
                resolver.openOutputStream(Uri.parse(salvo), "wt")?.use { it.write(bytes) } != null
            }.getOrDefault(false)
            if (ok) return true
        }
        val valores = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nomeArquivo(fazendaId))
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GestBov")
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores) ?: return false
        val ok = resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
        if (ok) prefs.edit().putString(chave, uri.toString()).apply()
        return ok
    }

    /**
     * Android 9 ou menos: escrever em Downloads exige permissão de armazenamento. Fica na pasta
     * externa do app: protege contra limpar o banco, mas some se desinstalar.
     */
    private fun gravarNaPastaDoApp(fazendaId: String, bytes: ByteArray): Boolean {
        val pasta = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        File(pasta, nomeArquivo(fazendaId)).writeBytes(bytes)
        return true
    }

    /** Lê um backup escolhido pelo usuário (seletor de arquivos). null = arquivo inválido. */
    fun ler(uri: Uri): Conteudo? = try {
        app.contentResolver.openInputStream(uri)?.use { entrada ->
            // limite: um arquivo gigante (ou não-backup) estouraria a memória
            val saida = java.io.ByteArrayOutputStream()
            val bloco = ByteArray(8192)
            while (saida.size() <= TAMANHO_MAXIMO) {
                val n = entrada.read(bloco)
                if (n < 0) break
                saida.write(bloco, 0, n)
            }
            val bytes = saida.toByteArray()
            if (bytes.size > TAMANHO_MAXIMO) {
                Log.w(TAG, "Backup: arquivo grande demais")
                return@use null
            }
            gson.fromJson(String(bytes, Charsets.UTF_8), Conteudo::class.java)
        }?.takeIf { it.fazendaId.isNotBlank() }
    } catch (e: Exception) {
        Log.w(TAG, "Backup: arquivo inválido: $e")
        null
    }

    private companion object {
        const val TAG = "BackupPendentes"
        const val TAMANHO_MAXIMO = 10 * 1024 * 1024 // 10 MB
    }
}
