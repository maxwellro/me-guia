package br.com.meguia.voz

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/** Fala em portugues com a voz do proprio Android. */
class Voz(
    contexto: Context,
    /** Quem fala quando o celular nao tem voz em portugues. */
    private val reserva: (String) -> Unit,
    private val aoPreparar: (funcionou: Boolean) -> Unit,
) {

    private val contexto = contexto.applicationContext
    private val principal = Handler(Looper.getMainLooper())
    private var motor: TextToSpeech? = null
    private var tentativas = 0

    /** Motores de voz que ainda nao foram tentados. Nulo enquanto so se tentou o padrao do celular. */
    private var outros: MutableList<String>? = null
    private var pendente: String? = null
    private var fechada = false

    var pronta = false
        private set

    /** Verdadeiro quando ja se sabe se o celular tem voz ou nao. */
    var respondeu = false
        private set

    val falando get() = pronta && motor?.isSpeaking == true

    init {
        ligar()
    }

    private fun ligar() {
        tentativas++
        // Quando falha, o Android responde antes mesmo de terminar de criar o
        // motor. Por isso a resposta vai para o fim da fila.
        motor = TextToSpeech(contexto) { resultado -> principal.post { preparar(resultado) } }
    }

    private fun preparar(resultado: Int) {
        val motor = motor
        if (fechada || motor == null) return
        if (resultado != TextToSpeech.SUCCESS && outros == null && tentativas < 4) {
            Log.w("MeGuia", "Voz falhou, tentativa $tentativas")
            motor.shutdown()
            principal.postDelayed({ if (!fechada) ligar() }, 1500)
            return
        }
        val fala = resultado == TextToSpeech.SUCCESS &&
            motor.setLanguage(Locale.forLanguageTag("pt-BR")) >= TextToSpeech.LANG_AVAILABLE
        if (!fala) {
            // O motor padrao nao fala portugues: outro instalado pode falar.
            val fila = outros ?: motor.engines.map { it.name }.filter { it != motor.defaultEngine }
                .sortedBy { it != GOOGLE }.toMutableList().also { outros = it }
            val proximo = fila.removeFirstOrNull()
            if (proximo != null) {
                Log.w("MeGuia", "Sem voz em portugues, tentando $proximo")
                motor.shutdown()
                this.motor = TextToSpeech(contexto, { r -> principal.post { preparar(r) } }, proximo)
                return
            }
        }
        if (fala) {
            pronta = true
            // Mesmo volume dos botoes laterais (midia).
            motor.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(TIPO)
                    .build()
            )
        }
        Log.i("MeGuia", "Voz pronta: $pronta (${motor.defaultEngine})")
        respondeu = true
        aoPreparar(pronta)
        pendente?.let(::falar)
        pendente = null
    }

    fun falar(frase: String) {
        if (pronta) motor?.speak(frase, TextToSpeech.QUEUE_FLUSH, null, frase)
        else if (!respondeu) pendente = frase
        else reserva(frase)
    }

    fun calar() {
        pendente = null
        if (pronta) motor?.stop()
    }

    fun fechar() {
        fechada = true
        motor?.shutdown()
    }

    companion object {
        /** Diferente de fala, para saber quando quem fala e o leitor de tela. */
        const val TIPO = AudioAttributes.CONTENT_TYPE_UNKNOWN
        private const val GOOGLE = "com.google.android.tts"
    }
}