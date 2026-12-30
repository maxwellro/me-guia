package br.com.meguia.voz

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Fica ouvindo os comandos com o reconhecimento de voz do Android.
 * O Android encerra a escuta a cada frase ou silencio, entao ela e religada
 * em seguida, ate alguem chamar [desligar].
 */
class Ouvinte(
    private val contexto: Context,
    /** Nenhum reconhecimento de voz deste celular serviu. */
    private val aoDesistir: () -> Unit,
    /** O reconhecimento dentro do celular nao serviu, e outro esta funcionando. */
    private val aoUsarInternet: () -> Unit,
    private val aoOuvir: (Comando) -> Unit,
) {

    private val principal = Handler(Looper.getMainLooper())
    private val pedidoBase = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        .apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_BIASING_STRINGS,
                    arrayListOf(
                        "pode gravar", "iniciar gravação", "tirar foto", "ligar o flash", "desligar o flash",
                        "caixa de sugestão", "sim", "não", "selfie", "tripé", "foto de corpo inteiro", "foto de rosto",
                    ),
                )
            }
        }

    /** Um jeito de reconhecer a voz. Sem [servico], e o padrao do celular. */
    data class Caminho(val servico: ComponentName?, val dentroDoCelular: Boolean)

    // Primeiro dentro do celular, sem mandar a voz pela internet. Cada marca traz um
    // servico diferente, e alguns nao entendem portugues: ai tenta os outros instalados.
    private val caminhos = listOf(Caminho(null, true), Caminho(null, false)) +
        servicos().map { Caminho(it, false) }
    private var caminho = if (SpeechRecognizer.isRecognitionAvailable(contexto)) 0 else 2

    /** O caminho que esta funcionando e os que ainda nao foram tentados. */
    fun caminhosDaqui() = caminhos.drop(caminho)

    private fun servicos() = contexto.packageManager
        .queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
        .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        .sortedBy { PREFERIDOS.indexOf(it.packageName).let { i -> if (i < 0) PREFERIDOS.size else i } }

    private var motor: SpeechRecognizer? = null
    private var ligado = false
    private var comecouMs = 0L
    private var falhasSeguidas = 0
    private var avisouOuvindo = false

    /** Verdadeiro enquanto espera um sim ou nao, em vez de um comando. */
    var esperandoResposta = false

    /** A pergunta aberta e "selfie ou tripe?". */
    var esperandoUso = false

    /** Com leitor de tela, palavra solta nao vale: ele diz "foto" e "gravar" o tempo todo. */
    var soPedidoInteiro = false

    /** Avisa quando alguem comeca a falar (verdadeiro) e quando para (falso). */
    var aoFalar: (Boolean) -> Unit = {}

    /** Falso quando o celular nao consegue reconhecer voz em portugues. */
    var disponivel = caminho < caminhos.size
        private set

    fun ligar() {
        if (ligado || !disponivel) return
        ligado = true
        falhasSeguidas = 0
        escutar()
    }

    fun desligar() {
        if (!ligado) return
        ligado = false
        principal.removeCallbacksAndMessages(null)
        // Destruir solta o microfone na hora, para a gravacao poder usar.
        motor?.destroy()
        motor = null
    }

    private fun escutar() {
        if (!ligado) return
        val qual = caminhos[caminho]
        val atual = motor ?: SpeechRecognizer.createSpeechRecognizer(contexto, qual.servico).also {
            it.setRecognitionListener(respostas)
            motor = it
        }
        comecouMs = SystemClock.elapsedRealtime()
        atual.startListening(Intent(pedidoBase).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, qual.dentroDoCelular))
    }

    /** Devolve falso se nao ha outro jeito para tentar. */
    private fun tentarOutroCaminho(erro: Int): Boolean {
        if (caminho + 1 >= caminhos.size) return false
        caminho++
        falhasSeguidas = 0
        Log.w("MeGuia", "Escuta com erro $erro, tentando ${caminhos[caminho]}")
        motor?.destroy()
        motor = null
        escutarDeNovo(400)
        return true
    }

    private fun escutarDeNovo(esperaMs: Long) {
        principal.removeCallbacksAndMessages(null)
        if (ligado) principal.postDelayed(::escutar, esperaMs)
    }

    private fun conferir(dados: Bundle?, terminou: Boolean): Boolean {
        val frases = dados?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        // Ja ha palavras, mesmo sem comando: alguem esta falando.
        if (!terminou && ligado && frases.any { it.isNotBlank() }) aoFalar(true)
        val comando = frases.firstNotNullOfOrNull {
            when {
                esperandoUso -> Comando.uso(it)
                esperandoResposta -> Comando.resposta(it)
                else -> Comando.achar(it, terminou && !soPedidoInteiro)
            }
        } ?: return false
        if (!ligado) return true
        Log.i("MeGuia", "Comando: $comando")
        desligar()
        aoOuvir(comando)
        return true
    }

    private val respostas = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (falhasSeguidas > 0 || !avisouOuvindo) Log.i("MeGuia", "Ouvindo")
            avisouOuvindo = true
            falhasSeguidas = 0
            if (!caminhos[caminho].dentroDoCelular) aoUsarInternet()
        }

        // Nao espera o fim da frase: age assim que entende o comando.
        override fun onPartialResults(partialResults: Bundle?) {
            conferir(partialResults, terminou = false)
        }

        override fun onResults(results: Bundle?) {
            aoFalar(false)
            if (!conferir(results, terminou = true)) escutarDeNovo(100)
        }

        override fun onError(error: Int) {
            aoFalar(false)
            when (error) {
                // Ninguem falou, ou falou outra coisa: normal.
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> escutarDeNovo(100)

                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    if (tentarOutroCaminho(error)) return
                    Log.w("MeGuia", "Sem reconhecimento de voz, erro $error")
                    disponivel = false
                    desligar()
                    aoDesistir()
                }

                else -> {
                    falhasSeguidas++
                    // O servico configurado no celular pode nem existir.
                    if (falhasSeguidas >= 5 && error in SERVICO_RUIM && tentarOutroCaminho(error)) return
                    val durou = SystemClock.elapsedRealtime() - comecouMs
                    Log.w("MeGuia", "Escuta falhou, erro $error depois de $durou ms")
                    motor?.destroy()
                    motor = null
                    // Espera cada vez mais, ate 5 segundos, para nao gastar bateria a toa.
                    escutarDeNovo((400L * falhasSeguidas).coerceAtMost(5000))
                }
            }
        }

        override fun onBeginningOfSpeech() = aoFalar(true)
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = aoFalar(false)
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private companion object {
        val PREFERIDOS = listOf("com.google.android.tts", "com.google.android.googlequicksearchbox")
        val SERVICO_RUIM = listOf(
            SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
        )
    }
}
