package br.com.meguia.camera

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlin.math.abs

/** O que se ouviu ao testar o microfone externo. */
enum class Sinal(val aviso: String?) {
    COM_SOM("Microfone externo ativo."),
    SEM_SOM("O microfone externo está conectado, mas não está chegando som. Confira se ele está ligado."),
    DO_CELULAR("O microfone externo está conectado, mas o celular não está usando ele. Tire e coloque de novo."),
    FALHOU(null),
}

/** De onde veio o som do video. */
data class SomUsado(val externo: Boolean, val doCelular: Boolean) {
    /** [esperavaExterno]: ele estava conectado quando a gravacao comecou. */
    fun aviso(esperavaExterno: Boolean): String? = when {
        externo && doCelular ->
            "Atenção: o microfone externo falhou durante o vídeo, e parte do som veio do microfone do celular."
        externo -> "O som veio do microfone externo."
        doCelular && esperavaExterno -> "Atenção: o som veio do microfone do celular, e não do externo."
        else -> null
    }
}

/**
 * Percebe um microfone externo ligado no celular, por cabo ou por receptor
 * sem fio, e confere se o som vem mesmo dele. Usar na thread principal.
 */
class Microfone(contexto: Context) {

    private val sons = contexto.getSystemService(AudioManager::class.java)
    private val principal = Handler(Looper.getMainLooper())

    var conectado = procurar()
        private set

    private val aparelhos = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(novos: Array<out AudioDeviceInfo>) = atualizar()
        override fun onAudioDevicesRemoved(tirados: Array<out AudioDeviceInfo>) = atualizar()
    }

    fun ligar() {
        atualizar()
        sons.registerAudioDeviceCallback(aparelhos, principal)
    }

    fun desligar() {
        sons.unregisterAudioDeviceCallback(aparelhos)
        cancelarTeste()
    }

    private fun atualizar() {
        val agora = procurar()
        if (agora == conectado) return
        conectado = agora
        // Se o receptor tambem for saida de som, a voz do programa pode ir para ele.
        val saida = sons.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter(::externo).map { it.type }
        Log.i("MeGuia", "Microfone externo conectado: $agora, tambem e saida: $saida")
    }

    private fun procurar() = sons.getDevices(AudioManager.GET_DEVICES_INPUTS).any(::externo)

    private fun externo(aparelho: AudioDeviceInfo) = aparelho.type in listOf(
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_WIRED_HEADSET,
    )

    // ---------- Teste antes de gravar ----------

    private class Teste {
        @Volatile
        var cancelado = false
    }

    private var teste: Teste? = null
    val testando get() = teste != null

    /**
     * Escuta por ate 2,5 segundos, do mesmo jeito que o video grava, e nao guarda nada.
     * A tela so chama depois de a pessoa permitir o microfone.
     */
    fun testar(aoTerminar: (Sinal) -> Unit) {
        if (teste != null) return
        val este = Teste()
        teste = este
        Thread {
            val sinal = try {
                escutar(este)
            } catch (erro: Exception) {
                Log.w("MeGuia", "Teste do microfone falhou", erro)
                Sinal.FALHOU
            }
            principal.post {
                if (teste === este) {
                    teste = null
                    aoTerminar(sinal)
                }
            }
        }.start()
    }

    fun cancelarTeste() {
        teste?.cancelado = true
        teste = null
    }

    @SuppressLint("MissingPermission")
    private fun escutar(este: Teste): Sinal {
        val formato = AudioFormat.Builder().setSampleRate(TAXA)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
        val minimo = AudioRecord.getMinBufferSize(TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val gravador = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC)
            .setAudioFormat(formato).setBufferSizeInBytes(maxOf(minimo, TAXA / 5)).build()
        try {
            gravador.startRecording()
            val bloco = ShortArray(TAXA / 20)
            var pico = 0
            var peloExterno = false
            for (vez in 0 until 50) {
                if (este.cancelado) return Sinal.FALHOU
                val lidas = gravador.read(bloco, 0, bloco.size)
                if (lidas <= 0) return Sinal.FALHOU
                // O estalo de quando o microfone abre nao conta como som.
                if (vez < 6) continue
                gravador.routedDevice?.let { peloExterno = externo(it) }
                for (i in 0 until lidas) pico = maxOf(pico, abs(bloco[i].toInt()))
                if (peloExterno && pico > SILENCIO) break
            }
            Log.i("MeGuia", "Teste do microfone: externo=$peloExterno pico=$pico")
            return if (!peloExterno) Sinal.DO_CELULAR else if (pico > SILENCIO) Sinal.COM_SOM else Sinal.SEM_SOM
        } finally {
            gravador.release()
        }
    }

    // ---------- Durante a gravacao ----------

    private var usado = SomUsado(externo = false, doCelular = false)

    private val gravacoes = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(ativas: List<AudioRecordingConfiguration>) {
            for (g in ativas) {
                if (g.clientAudioSource != MediaRecorder.AudioSource.MIC &&
                    g.clientAudioSource != MediaRecorder.AudioSource.CAMCORDER
                ) continue
                val aparelho = g.audioDevice ?: continue
                Log.i("MeGuia", "Gravando com ${aparelho.productName}, tipo ${aparelho.type}")
                usado = if (externo(aparelho)) usado.copy(externo = true) else usado.copy(doCelular = true)
            }
        }
    }

    /** Anota qual microfone o Android entrega para o video, que nem sempre e o que esta conectado. */
    fun vigiar() {
        usado = SomUsado(externo = false, doCelular = false)
        sons.unregisterAudioRecordingCallback(gravacoes)
        sons.registerAudioRecordingCallback(gravacoes, principal)
    }

    fun pararDeVigiar(): SomUsado {
        sons.unregisterAudioRecordingCallback(gravacoes)
        return usado
    }

    private companion object {
        const val TAXA = 48_000

        /** Receptor com o microfone desligado entrega silencio quase perfeito. De 0 a 32767. */
        const val SILENCIO = 20
    }
}