package br.com.meguia.voz

import android.media.AudioManager
import android.media.ToneGenerator

/** Bipe que acelera conforme a pessoa chega perto do ponto certo. */
class Bipe {
    private val som: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 60)
    } catch (_: RuntimeException) {
        null // Sem recurso de audio livre: a voz continua orientando.
    }
    private var ultimoMs = 0L

    fun tocar(proximidade: Float, agoraMs: Long) {
        val intervalo = (1000 - 800 * proximidade).toLong()
        if (agoraMs - ultimoMs < intervalo) return
        ultimoMs = agoraMs
        som?.startTone(ToneGenerator.TONE_PROP_BEEP, 60)
    }

    fun acertou() {
        som?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
    }

    fun fechar() {
        som?.release()
    }
}