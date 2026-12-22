package br.com.meguia.voz

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sons da contagem e do obturador, criados aqui mesmo. O som de camera do
 * Android nao serve: ele some quando o celular esta no silencioso.
 */
class Sinais {
    /** Tres bipes, do mais fraco e grave ao mais forte e agudo, e o quarto, que marca o inicio. */
    private val contagem = listOf(
        som(bipe(hz = 520.0, ms = 140, volume = 0.20)),
        som(bipe(hz = 700.0, ms = 140, volume = 0.40)),
        som(bipe(hz = 900.0, ms = 140, volume = 0.65)),
        som(bipe(hz = 1300.0, ms = 320, volume = 1.00)),
    )
    private val clique = som(obturador())

    /** [passo] de 0 a 3. O 3 e o mais forte. */
    fun contar(passo: Int) = tocar(contagem[passo])

    fun obturar() = tocar(clique)

    fun fechar() = (contagem + clique).forEach { it?.release() }

    private fun tocar(som: AudioTrack?) {
        if (som == null) return
        som.stop()
        som.reloadStaticData()
        som.play()
    }

    private fun bipe(hz: Double, ms: Int, volume: Double): ShortArray {
        val total = TAXA * ms / 1000
        val rampa = TAXA * 8 / 1000 // Entrada e saida suaves, para nao estalar.
        return ShortArray(total) { i ->
            val suave = min(1.0, min(i, total - 1 - i).toDouble() / rampa)
            (sin(2 * PI * hz * i / TAXA) * volume * suave * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** Dois estalos curtos, como a cortina de uma camera abrindo e fechando. */
    private fun obturador(): ShortArray {
        val sorte = Random(7)
        val segundo = TAXA * 95 / 1000
        return ShortArray(TAXA * 190 / 1000) { i ->
            var forca = exp(-i / (TAXA * 0.010))
            if (i >= segundo) forca += 0.8 * exp(-(i - segundo) / (TAXA * 0.014))
            ((sorte.nextDouble() * 2 - 1) * forca.coerceAtMost(1.0) * 0.9 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun som(amostras: ShortArray): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TAXA)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(amostras.size * 2)
            .build()
            .also { it.write(amostras, 0, amostras.size) }
    } catch (erro: RuntimeException) {
        Log.w("MeGuia", "Sem som para a contagem", erro)
        null
    }

    private companion object {
        const val TAXA = 44_100
    }
}
