package br.com.meguia.edicao

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.Closeable
import java.io.IOException
import java.nio.ByteOrder

/** Acha a primeira faixa do [tipo] ("audio/" ou "video/"), ou nulo. */
internal fun MediaExtractor.faixa(tipo: String): Int? =
    (0 until trackCount).firstOrNull { getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(tipo) }

/** Decodifica o som de um video ou de uma musica, um bloco de cada vez. */
internal class LeitorDeSom(contexto: Context, uri: Uri) : Closeable {
    private val arquivo = MediaExtractor()
    private val decodificador: MediaCodec
    private val info = MediaCodec.BufferInfo()
    private var fimDaEntrada = false
    private var fim = false
    private var emFloat = false

    var taxa: Int
        private set
    var canais: Int
        private set

    /** Quando o som comeca dentro do video. */
    val inicioUs: Long

    init {
        try {
            arquivo.setDataSource(contexto, uri, null)
            val faixa = arquivo.faixa("audio/") ?: throw IOException("Sem som em $uri")
            arquivo.selectTrack(faixa)
            val formato = arquivo.getTrackFormat(faixa)
            taxa = formato.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            canais = formato.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            inicioUs = arquivo.sampleTime.coerceAtLeast(0)
            decodificador = MediaCodec.createDecoderByType(formato.getString(MediaFormat.KEY_MIME)!!)
            decodificador.configure(formato, null, null, 0)
            decodificador.start()
        } catch (erro: Exception) {
            arquivo.release()
            throw erro
        }
    }

    /** O proximo bloco, com os canais intercalados, ou nulo no fim. */
    fun ler(): ShortArray? {
        while (!fim) {
            // So espera quando nao ha nada para entregar: esperar sempre deixava tudo muito lento.
            var entregou = false
            if (!fimDaEntrada) {
                val i = decodificador.dequeueInputBuffer(0)
                if (i >= 0) {
                    entregou = true
                    val n = arquivo.readSampleData(decodificador.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        decodificador.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        fimDaEntrada = true
                    } else {
                        decodificador.queueInputBuffer(i, 0, n, arquivo.sampleTime, 0)
                        arquivo.advance()
                    }
                }
            }
            val o = decodificador.dequeueOutputBuffer(info, if (entregou) 0 else ESPERA_US)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = decodificador.outputFormat
                taxa = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                canais = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                emFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                    f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
            } else if (o >= 0) {
                val bloco = copiar(o)
                decodificador.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) fim = true
                if (bloco.isNotEmpty()) return bloco
            }
        }
        return null
    }

    private fun copiar(qual: Int): ShortArray {
        if (info.size <= 0) return ShortArray(0)
        val dados = decodificador.getOutputBuffer(qual)!!.order(ByteOrder.nativeOrder())
        dados.position(info.offset).limit(info.offset + info.size)
        if (emFloat) {
            val numeros = dados.asFloatBuffer()
            return ShortArray(numeros.remaining()) { (numeros.get() * 32767f).toInt().coerceIn(-32768, 32767).toShort() }
        }
        val numeros = dados.asShortBuffer()
        return ShortArray(numeros.remaining()).also { numeros.get(it) }
    }

    fun reiniciar() {
        arquivo.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        decodificador.flush()
        fimDaEntrada = false
        fim = false
    }

    override fun close() {
        decodificador.release()
        arquivo.release()
    }

    private companion object {
        const val ESPERA_US = 5_000L
    }
}