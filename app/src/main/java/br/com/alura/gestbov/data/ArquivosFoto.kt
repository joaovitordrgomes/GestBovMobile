package br.com.alura.gestbov.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.ExifInterface
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Os arquivos das fotos da pesagem. Ficam no armazenamento interno do app: não aparecem na
 * galeria, e (noBackupFilesDir) não vão para o backup do Android na nuvem.
 *
 * Tudo aqui lê e grava disco: chame fora da thread da interface.
 */
class ArquivosFoto(contexto: Context) {

    private val app = contexto.applicationContext
    private val pasta = File(app.noBackupFilesDir, "fotos_pesagem")

    fun arquivo(nome: String): File = File(pasta, nome)

    /** Arquivo para a câmera gravar. O nome vem da chave da foto (UUID), então não se repete. */
    fun novo(chave: String): File {
        pasta.mkdirs()
        return arquivo("$chave.jpg")
    }

    /** false = celular quase cheio: melhor não tirar a foto do que atrapalhar o resto do app. */
    fun temEspaco(): Boolean {
        pasta.mkdirs()
        return pasta.usableSpace >= ESPACO_MINIMO
    }

    fun apagar(nome: String) {
        val f = arquivo(nome)
        if (f.exists() && !f.delete()) Log.w(TAG, "Não consegui apagar a foto $nome")
    }

    /**
     * Apaga arquivo que nenhum registro usa (app fechado no meio da foto, saída da conta). Só os
     * com mais de 1 hora: um recente pode ser de uma foto que está sendo gravada agora.
     */
    fun limparSobras(emUso: Collection<String>, agora: Long = System.currentTimeMillis()) {
        val usados = emUso.toSet()
        pasta.listFiles().orEmpty()
            .filter { it.name !in usados && agora - it.lastModified() > UMA_HORA_MS }
            .forEach { it.delete() }
    }

    /**
     * A câmera costuma gravar Make, Model e FocalLength. Em celular que não grava, completa com o
     * que o Android informa, porque a estimativa de peso depende deles.
     */
    fun completarExif(nome: String) {
        val foto = arquivo(nome)
        val copia = arquivo("$nome.exif.tmp")
        try {
            val exif = ExifInterface(foto.path)
            val faltam = mutableMapOf<String, String>()
            if (exif.getAttribute(ExifInterface.TAG_MAKE).isNullOrBlank()) faltam[ExifInterface.TAG_MAKE] = Build.MANUFACTURER
            if (exif.getAttribute(ExifInterface.TAG_MODEL).isNullOrBlank()) faltam[ExifInterface.TAG_MODEL] = Build.MODEL
            if (exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0) <= 0.0) {
                focalDaCameraTraseira()?.let {
                    faltam[ExifInterface.TAG_FOCAL_LENGTH] = "${(it * 1000).roundToInt()}/1000"
                }
            }
            if (faltam.isEmpty()) return
            foto.copyTo(copia, overwrite = true)
            ExifInterface(copia.path).apply {
                faltam.forEach { (tag, valor) -> setAttribute(tag, valor) }
                saveAttributes()
            }
            copia.renameTo(foto)
        } catch (e: Exception) {
            Log.w(TAG, "Não consegui completar os dados da foto: $e")
        } finally {
            copia.delete()
        }
    }

    /** Distância focal (mm) da câmera traseira principal, a primeira que o Android lista. */
    private fun focalDaCameraTraseira(): Float? = try {
        val gerente = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        gerente.cameraIdList.asSequence()
            .map { gerente.getCameraCharacteristics(it) }
            .firstOrNull { it.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK }
            ?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull()
    } catch (e: Exception) {
        null
    }

    /** A foto pequena e já na orientação certa, para mostrar na tela. null = não deu para abrir. */
    fun miniatura(nome: String, lado: Int): Bitmap? = try {
        val caminho = arquivo(nome).path
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(caminho, medida)
        var passo = 1
        while (max(medida.outWidth, medida.outHeight) / (passo * 2) >= lado) passo *= 2
        val lida = BitmapFactory.decodeFile(caminho, BitmapFactory.Options().apply { inSampleSize = passo })
        val giro = when (
            ExifInterface(caminho).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (lida == null || giro == 0f) lida
        else Bitmap.createBitmap(lida, 0, 0, lida.width, lida.height, Matrix().apply { postRotate(giro) }, true)
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /**
     * Deixa a foto pronta para o envio: sem GPS no EXIF e abaixo de 10 MB. Make, Model,
     * FocalLength e Orientation ficam (a estimativa de peso usa a distância focal).
     *
     * A foto só é reduzida se passar de 10 MB. Com mais de 4000 px e menos de 10 MB vai inteira:
     * a base reduz e guarda o tamanho original, que a estimativa também usa.
     *
     * Trabalha numa cópia e troca no fim: se o app fechar no meio, a foto original continua lá.
     * false = não deu para deixar a foto em condições de envio.
     */
    fun preparar(nome: String): Boolean {
        val foto = arquivo(nome)
        if (!foto.exists() || foto.length() == 0L) return false
        val copia = arquivo("$nome.tmp")
        return try {
            if (foto.length() <= LIMITE_BYTES) {
                if (!temGps(foto)) return true
                foto.copyTo(copia, overwrite = true)
                ExifInterface(copia.path).apply {
                    TAGS_GPS.forEach { setAttribute(it, null) }
                    saveAttributes()
                }
                // não saiu tudo, ou o arquivo cresceu: regrava do zero, que não leva EXIF nenhum
                if (temGps(copia) || copia.length() > LIMITE_BYTES) {
                    if (!regravar(foto, copia)) return false
                }
            } else if (!regravar(foto, copia)) {
                return false
            }
            copia.renameTo(foto)
        } catch (e: Exception) {
            Log.w(TAG, "Não consegui preparar a foto: $e")
            false
        } finally {
            copia.delete() // depois do renameTo já não existe: não faz nada
        }
    }

    /**
     * Regrava a imagem em JPEG (lado maior até 4000 px), baixando a qualidade até caber, e copia
     * só os campos do EXIF que interessam. Os pixels não são girados: a Orientation vai junto.
     */
    private fun regravar(origem: File, destino: File): Boolean {
        val exif = ExifInterface(origem.path)
        val guardados = TAGS_MANTIDAS.associateWith { exif.getAttribute(it) }
        val imagem = decodificar(origem) ?: return false
        try {
            for (qualidade in QUALIDADES) {
                FileOutputStream(destino).use { imagem.compress(Bitmap.CompressFormat.JPEG, qualidade, it) }
                ExifInterface(destino.path).apply {
                    guardados.forEach { (tag, valor) -> if (valor != null) setAttribute(tag, valor) }
                    saveAttributes()
                }
                if (destino.length() in 1..LIMITE_BYTES) return true
            }
            return false
        } finally {
            imagem.recycle()
        }
    }

    /** Abre a imagem com o lado maior em até 4000 px. Faltou memória: abre pela metade. */
    private fun decodificar(origem: File): Bitmap? {
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(origem.path, medida)
        val maior = max(medida.outWidth, medida.outHeight)
        if (maior <= 0) return null
        var passo = 1
        while (maior / (passo * 2) >= LADO_MAXIMO) passo *= 2

        repeat(3) {
            try {
                val lida = BitmapFactory.decodeFile(
                    origem.path, BitmapFactory.Options().apply { inSampleSize = passo }
                ) ?: return null
                val lado = max(lida.width, lida.height)
                if (lado <= LADO_MAXIMO) return lida
                val escala = LADO_MAXIMO.toDouble() / lado
                val reduzida = Bitmap.createScaledBitmap(
                    lida,
                    (lida.width * escala).roundToInt().coerceAtLeast(1),
                    (lida.height * escala).roundToInt().coerceAtLeast(1),
                    true
                )
                if (reduzida !== lida) lida.recycle()
                return reduzida
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "Pouca memória para a foto (passo $passo): tentando menor")
                passo *= 2
            }
        }
        return null
    }

    private fun temGps(f: File): Boolean {
        val exif = ExifInterface(f.path)
        return TAGS_GPS.any { exif.getAttribute(it) != null }
    }

    private companion object {
        const val TAG = "ArquivosFoto"
        const val UMA_HORA_MS = 60 * 60_000L
        const val ESPACO_MINIMO = 200L * 1024 * 1024

        /** A base aceita 10 MB; a folga evita recusa por poucos bytes. */
        const val LIMITE_BYTES = 10_000_000L
        const val LADO_MAXIMO = 4000
        val QUALIDADES = listOf(95, 90, 85, 75)

        val TAGS_MANTIDAS = listOf(
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_ORIENTATION
        )

        val TAGS_GPS = listOf(
            ExifInterface.TAG_GPS_VERSION_ID,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_SATELLITES,
            ExifInterface.TAG_GPS_STATUS,
            ExifInterface.TAG_GPS_MEASURE_MODE,
            ExifInterface.TAG_GPS_DOP,
            ExifInterface.TAG_GPS_SPEED_REF,
            ExifInterface.TAG_GPS_SPEED,
            ExifInterface.TAG_GPS_TRACK_REF,
            ExifInterface.TAG_GPS_TRACK,
            ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
            ExifInterface.TAG_GPS_IMG_DIRECTION,
            ExifInterface.TAG_GPS_MAP_DATUM,
            ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
            ExifInterface.TAG_GPS_DEST_LATITUDE,
            ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
            ExifInterface.TAG_GPS_DEST_LONGITUDE,
            ExifInterface.TAG_GPS_DEST_BEARING_REF,
            ExifInterface.TAG_GPS_DEST_BEARING,
            ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
            ExifInterface.TAG_GPS_DEST_DISTANCE,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_AREA_INFORMATION,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_DIFFERENTIAL
        )
    }
}
