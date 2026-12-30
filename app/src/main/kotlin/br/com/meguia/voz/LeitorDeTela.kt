package br.com.meguia.voz

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.TextView

/** Um som que esta tocando no celular, so com o que interessa para saber quem fala. */
data class Som(val uso: Int, val conteudo: Int)

/**
 * Alguem fala por cima do programa? O TalkBack usa um tipo de som so dele, mas
 * outros leitores usam o tipo comum de fala. A voz do programa sai como [Voz.TIPO],
 * e nao como fala, para nao ser confundida com eles.
 */
fun outroFalando(sons: List<Som>, vozDoPrograma: Boolean): Boolean {
    // Os estalinhos do leitor ao passar o dedo nao contam: so a fala.
    if (sons.any {
            it.uso == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY &&
                it.conteudo != AudioAttributes.CONTENT_TYPE_SONIFICATION
        }
    ) return true
    if (sons.none { it.conteudo == AudioAttributes.CONTENT_TYPE_SPEECH }) return false
    // Se o motor de voz ignorar o tipo pedido, a fala que toca agora pode ser a do proprio programa.
    return !vozDoPrograma || sons.any { it.uso == AudioAttributes.USAGE_MEDIA && it.conteudo == Voz.TIPO }
}

/**
 * Quanto tempo o leitor deve levar para dizer um item da tela. Conta tambem o que ele
 * acrescenta, como "botao, toque duas vezes para ativar". So vale se o som nao aparecer.
 */
fun tempoDeLeitura(letras: Int): Long = (2000L + 80L * letras).coerceAtMost(7000)

/**
 * Depois que o leitor para de falar, a voz do programa ainda espera este tempo. Ele costuma
 * emendar outra frase logo depois do nome do botao, como "toque duas vezes para ativar": com
 * uma espera curta, a voz do programa comecava bem nessa hora, era cortada e comecava de novo.
 */
const val PAUSA_DEPOIS_DO_LEITOR_MS = 1500L

/**
 * O leitor ainda tem a vez? [falando] e o que o som mostrou por ultimo, [mudou] diz se o som ja
 * mostrou alguma coisa, e [passouMs] e ha quanto tempo foi.
 */
fun vezDoLeitor(falando: Boolean, mudou: Boolean, passouMs: Long): Boolean =
    // Se o aviso de que terminou nunca vier, o programa nao pode ficar mudo para sempre.
    if (falando) passouMs < 20_000 else mudou && passouMs < PAUSA_DEPOIS_DO_LEITOR_MS

/**
 * Percebe quando o leitor de tela (TalkBack ou outro) esta falando, para a voz
 * do programa nao falar junto. O Android nao avisa isso diretamente. O que ele
 * informa e que tipo de som comecou ou terminou.
 * [aoComecar] roda na thread principal.
 */
class LeitorDeTela(
    contexto: Context,
    private val vozFalando: () -> Boolean,
    private val aoComecar: () -> Unit,
) {
    private val sons = contexto.getSystemService(AudioManager::class.java)
    private val acessibilidade = contexto.getSystemService(AccessibilityManager::class.java)
    private var falando = false
    private var mudouMs = 0L
    private var ligadoAgora = false
    private var conferidoMs = 0L

    /** O leitor acabou de parar em um item: deve estar falando, mesmo que o som ainda nao tenha aparecido. */
    private var lendoAteMs = 0L
    private var parouMs = 0L
    private var comecouAFalarMs = 0L
    private var lido: String? = null

    val ligado: Boolean
        get() {
            val agora = SystemClock.elapsedRealtime()
            if (conferidoMs == 0L || agora - conferidoMs > 2000) {
                conferidoMs = agora
                ligadoAgora = procurar()
            }
            return ligadoAgora
        }

    /** O toque explorado e o sinal mais certo, mas alguns leitores deixam a pessoa desligar isso. */
    private fun procurar(): Boolean {
        if (!acessibilidade.isEnabled) return false
        return acessibilidade.isTouchExplorationEnabled || leitores().isNotEmpty()
    }

    private fun leitores() = acessibilidade
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN)
        .filter { it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION != 0 }

    /** Verdadeiro enquanto ele fala e por mais um instante, porque ele costuma emendar frases. */
    val ocupado: Boolean
        get() {
            if (!ligado) return false
            if (SystemClock.elapsedRealtime() < lendoAteMs) return true
            return vezDoLeitor(falando, mudouMs > 0, SystemClock.elapsedRealtime() - mudouMs)
        }

    private val aviso = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(tocando: List<AudioPlaybackConfiguration>) = conferir(tocando)
    }

    fun ligar() {
        conferidoMs = 0
        if (ligado) Log.i("MeGuia", "Leitor de tela: ${leitores().map { it.id }}")
        sons.registerAudioPlaybackCallback(aviso, Handler(Looper.getMainLooper()))
        conferir(sons.activePlaybackConfigurations)
    }

    fun desligar() {
        sons.unregisterAudioPlaybackCallback(aviso)
        falando = false
        mudouMs = 0
        lendoAteMs = 0
    }

    /**
     * Observa os toques do leitor em uma janela. So o som nao basta: cada motor de
     * voz tem uma fila so, entao um leitor que use o mesmo motor ficaria esperando
     * a frase do programa acabar, sem fazer som nenhum.
     */
    fun observar(janela: View?) {
        (janela as? ViewGroup)?.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onRequestSendAccessibilityEvent(
                pai: ViewGroup, item: View, evento: AccessibilityEvent,
            ): Boolean {
                if (evento.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED ||
                    evento.eventType == AccessibilityEvent.TYPE_VIEW_HOVER_ENTER
                ) parouEm(item, evento)
                return super.onRequestSendAccessibilityEvent(pai, item, evento)
            }
        }
    }

    private fun parouEm(item: View, evento: AccessibilityEvent) {
        if (!ligado) return
        val texto = (evento.text + evento.contentDescription).filterNotNull().joinToString(" ").trim()
            .ifEmpty { (item.contentDescription ?: (item as? TextView)?.text)?.toString().orEmpty() }
        vaiLer(texto.ifEmpty { null })
        aoComecar()
    }

    /** O leitor vai dizer [texto], porque parou nele ou porque uma janela abriu com esse titulo. */
    fun vaiLer(texto: String?) {
        lido = texto
        parouMs = SystemClock.elapsedRealtime()
        lendoAteMs = parouMs + tempoDeLeitura(texto?.length ?: 20)
    }

    /** O comando ouvido foi o proprio leitor falando? */
    fun foiEle(comando: Comando) =
        ligado && parouMs > 0 && Comando.eco(comando, lido, SystemClock.elapsedRealtime() - parouMs)

    private fun conferir(tocando: List<AudioPlaybackConfiguration>) {
        val lista = tocando.map { Som(it.audioAttributes.usage, it.audioAttributes.contentType) }
        val agora = outroFalando(lista, vozFalando())
        if (agora == falando) return
        falando = agora
        mudouMs = SystemClock.elapsedRealtime()
        // O som mostrou que ele terminou: nao precisa mais da estimativa.
        // Mas so se a fala comecou depois de parar no item: pode ser o fim da leitura do item anterior.
        if (agora) comecouAFalarMs = mudouMs
        else if (comecouAFalarMs >= parouMs) lendoAteMs = 0
        if (!ligado) return
        Log.i("MeGuia", "Leitor de tela falando: $agora")
        if (agora) aoComecar()
    }

    /** Pede para o proprio leitor dizer a frase. Serve quando o celular nao tem voz em portugues. */
    @Suppress("DEPRECATION")
    fun dizer(onde: View, frase: String) {
        if (!ligado) return
        vaiLer(frase)
        onde.announceForAccessibility(frase)
    }
}