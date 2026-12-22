package br.com.meguia.sugestao

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import br.com.meguia.voz.Ouvinte

/** Junta os pedacos do que foi dito. O reconhecimento para a cada silencio, e as vezes some com o fim. */
class Rascunho {
    private val partes = mutableListOf<String>()
    private var parcial = ""

    fun ouvindo(texto: String?) {
        if (!texto.isNullOrBlank()) parcial = texto.trim()
    }

    /** Fim de um pedaco. Sem [texto] final, vale o que ja tinha sido ouvido. Devolve falso se nao veio nada. */
    fun fechar(texto: String?): Boolean {
        val dito = texto?.trim().orEmpty().ifEmpty { parcial }
        parcial = ""
        if (dito.isEmpty()) return false
        partes += dito.replaceFirstChar { it.uppercase() }
        return true
    }

    fun texto() = (partes + parcial).filter { it.isNotEmpty() }.joinToString(". ").take(MAXIMO)

    companion object {
        const val MAXIMO = 3000
    }
}

/**
 * Escreve o que a pessoa fala, ate ela mandar parar. O som nao e guardado.
 * Usar na thread principal.
 */
class Ditado(
    private val contexto: Context,
    private val caminhos: List<Ouvinte.Caminho>,
    /** Recebe o texto, que pode vir vazio, e se o reconhecimento falhou. */
    private val aoTerminar: (texto: String, falhou: Boolean) -> Unit,
) {
    private val principal = Handler(Looper.getMainLooper())
    private val rascunho = Rascunho()
    private var motor: SpeechRecognizer? = null
    private var qual = 0
    private var vazias = 0
    private var falhas = 0
    private var parando = false
    private var acabou = false
    private val comecouMs = SystemClock.elapsedRealtime()

    fun comecar() {
        if (caminhos.isEmpty()) terminar(falhou = true) else escutar()
    }

    /** O fim da ultima frase ainda pode chegar: espera um pouco. */
    fun parar() {
        if (acabou || parando) return
        parando = true
        principal.removeCallbacksAndMessages(null)
        motor?.stopListening()
        principal.postDelayed({
            rascunho.fechar(null)
            terminar()
        }, if (motor == null) 0 else 3000)
    }

    fun cancelar() {
        acabou = true
        principal.removeCallbacksAndMessages(null)
        motor?.destroy()
        motor = null
    }

    private fun escutar() {
        if (acabou) return
        val caminho = caminhos[qual]
        val atual = motor ?: SpeechRecognizer.createSpeechRecognizer(contexto, caminho.servico).also {
            it.setRecognitionListener(respostas)
            motor = it
        }
        atual.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, caminho.dentroDoCelular)
                // Quem conta uma ideia para pensar: nao encerra na primeira pausa. Nem todo celular obedece.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        )
    }

    private fun continuar(esperaMs: Long, trocarMotor: Boolean = false) {
        if (trocarMotor) {
            motor?.destroy()
            motor = null
        }
        val passou = SystemClock.elapsedRealtime() - comecouMs
        if (parando || vazias >= 3 || passou > MAXIMO_MS) terminar()
        else principal.postDelayed(::escutar, esperaMs)
    }

    private fun terminar(falhou: Boolean = false) {
        if (acabou) return
        cancelar()
        val texto = rascunho.texto()
        Log.i("MeGuia", "Sugestao em texto: ${texto.length} letras, falhou: $falhou")
        aoTerminar(texto, falhou)
    }

    private fun primeira(dados: Bundle?) = dados?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private val respostas = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            falhas = 0
        }

        override fun onPartialResults(partialResults: Bundle?) = rascunho.ouvindo(primeira(partialResults))

        override fun onResults(results: Bundle?) {
            if (acabou) return
            vazias = if (rascunho.fechar(primeira(results))) 0 else vazias + 1
            continuar(50)
        }

        override fun onError(error: Int) {
            if (acabou) return
            val veio = rascunho.fechar(null)
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    vazias = if (veio) 0 else vazias + 1
                    continuar(50)
                }

                else -> {
                    Log.w("MeGuia", "Ditado com erro $error")
                    falhas++
                    val semIdioma = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                        error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    if (semIdioma || falhas >= 3) {
                        falhas = 0
                        qual++
                    }
                    if (qual >= caminhos.size) terminar(falhou = true) else continuar(400, trocarMotor = true)
                }
            }
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        const val MAXIMO_MS = 3 * 60 * 1000L
    }
}