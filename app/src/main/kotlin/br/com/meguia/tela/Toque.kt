package br.com.meguia.tela

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ActionMode
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyboardShortcutGroup
import android.view.Menu
import android.view.MotionEvent
import android.view.SearchEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.Checkable
import android.widget.EditText
import android.widget.TextView
import java.util.WeakHashMap

/** O que a voz do programa diz de um item da tela, e quando segurar o dedo ativa. Sem Android, para poder testar. */
object NomeFalado {

    fun de(nome: String, ativo: Boolean = true, marcado: Boolean = false, campo: Boolean = false): String {
        val limpo = nome.replace(Regex("\\s+"), " ").trim()
        return juntar(
            listOfNotNull(
                "Campo de texto".takeIf { campo },
                limpo.takeIf { it.isNotEmpty() },
                "Marcado".takeIf { marcado },
                "Indisponível".takeIf { !ativo },
            )
        )
    }

    /** Junta frases com ponto, sem dobrar a pontuacao que ja existe. Uma frase sozinha fica como esta. */
    fun juntar(partes: List<String>): String =
        if (partes.size == 1) partes[0]
        else partes.joinToString(" ") { if (it.last() in ".!?:") it else "$it." }

    /** Quanto tempo a voz leva, mais ou menos, para dizer um nome com [letras] letras. */
    fun tempoDaVoz(letras: Int): Long = (400L + 75L * letras).coerceIn(700, 8000)

    /**
     * Segurar o dedo parado em um botao tambem ativa: serve para quando o toque duplo do leitor
     * de tela nao chega ao programa. O prazo so comeca depois de o nome ter sido dito, para a pessoa
     * nao ativar sem querer enquanto ainda esta ouvindo.
     */
    fun prazoDeSegurar(letras: Int): Long = tempoDaVoz(letras) + SEGURAR_MS

    /**
     * Um item que aparece debaixo do dedo parado nao pode ser ativado so porque o dedo ficou la:
     * acontece quando uma janela abre ou fecha, ou logo depois de um botao ser ativado.
     * [desdeAtivarMs] e quanto tempo faz que segurar ativou algo; [trocouDeJanela] diz se o dedo
     * estava, agora mesmo, em outra janela do programa.
     */
    fun podeSegurar(desdeAtivarMs: Long, trocouDeJanela: Boolean) =
        desdeAtivarMs > DEPOIS_DE_ATIVAR_MS && !trocouDeJanela

    const val SEGURAR_MS = 1200L
    const val DEPOIS_DE_ATIVAR_MS = 1000L

    /** O dedo saiu de uma janela ha menos tempo que isto: ainda deve estar na tela. */
    const val TROCA_DE_JANELA_MS = 500L
}

/**
 * Com um leitor de tela ligado (TalkBack ou outro), o toque de um dedo chega ao programa como
 * "passar por cima" de um item. Esta classe descobre em que item o dedo esta e avisa, para a voz
 * do programa dizer o nome. As janelas do programa ficam escondidas do leitor, que continua ligado
 * mas nao tem o que falar aqui dentro: fica uma voz so.
 *
 * Para ativar: segurar o dedo parado no item, ou o toque duplo do leitor quando o Android o
 * entrega como um toque comum no ultimo lugar por onde o dedo passou.
 */
class Toque(
    /** Verdadeiro quando ha leitor de tela ligado e a voz do programa funciona. */
    private val ativo: () -> Boolean,
    private val aoPassar: (fala: String, comDica: Boolean) -> Unit,
) {
    private val relogio = Handler(Looper.getMainLooper())
    private val janelas = WeakHashMap<Window, Boolean>()
    private val canto = IntArray(2)
    private var alvo: View? = null
    private var janelaDoDedo: Window? = null
    private var saiuMs = 0L
    private var ativouMs = 0L

    /** Dita uma vez, junto com o primeiro nome, para a pessoa saber como ativar. */
    var dica: String? = null

    /** Passa a cuidar de uma janela. A janela principal entrega os toques por [passou]; as outras, sozinhas. */
    fun cuidar(janela: Window?, principal: Boolean = false) {
        janela ?: return
        if (janelas.put(janela, true) == null && !principal) {
            val original = janela.callback
            if (original != null && original !is Escuta) janela.callback = Escuta(janela, original)
        }
        aplicar(janela)
    }

    /** Esconde as janelas do leitor de tela, ou mostra de novo. Pode ser chamado a todo momento. */
    fun aplicar() = janelas.keys.forEach(::aplicar)

    private fun aplicar(janela: Window) {
        val raiz = janela.peekDecorView() ?: return
        val como = if (ativo()) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        if (raiz.importantForAccessibility != como) raiz.importantForAccessibility = como
        if (como == View.IMPORTANT_FOR_ACCESSIBILITY_AUTO && alvo != null) saiu()
    }

    /** O dedo se mexeu por cima da janela. */
    fun passou(janela: Window, evento: MotionEvent) {
        if (!evento.isFromSource(InputDevice.SOURCE_CLASS_POINTER) || !ativo()) return
        when (evento.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE ->
                em(janela, janela.peekDecorView()?.let { achar(it, evento.x, evento.y) })
            MotionEvent.ACTION_HOVER_EXIT -> if (janela === janelaDoDedo) saiu()
        }
    }

    private fun em(janela: Window, novo: View?) {
        val agora = SystemClock.elapsedRealtime()
        // O dedo estava em outra janela e nao saiu da tela: esta abriu, ou a outra fechou, debaixo dele.
        val trocou = janelaDoDedo != null && janela !== janelaDoDedo &&
            (alvo != null || agora - saiuMs < NomeFalado.TROCA_DE_JANELA_MS)
        janelaDoDedo = janela
        if (novo === alvo && !trocou) return
        relogio.removeCallbacks(segurar)
        alvo = novo
        val nome = novo?.let(::nomeDe) ?: return
        val comDica = dica?.takeIf { ativavel(novo) }
        val fala = if (comDica == null) nome else NomeFalado.juntar(listOf(nome, comDica))
        if (comDica != null) dica = null
        aoPassar(fala, comDica != null)
        if (ativavel(novo) && NomeFalado.podeSegurar(agora - ativouMs, trocou)) {
            relogio.postDelayed(segurar, NomeFalado.prazoDeSegurar(fala.length))
        }
    }

    private fun saiu() {
        relogio.removeCallbacks(segurar)
        alvo = null
        saiuMs = SystemClock.elapsedRealtime()
    }

    private val segurar = Runnable {
        val item = alvo ?: return@Runnable
        if (!ativo() || !item.isAttachedToWindow || !item.isShown || !ativavel(item)) return@Runnable
        ativouMs = SystemClock.elapsedRealtime()
        // Um tranco curto: foi ativado.
        item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        ativar(item)
    }

    /** O item mais de dentro, por baixo do dedo, que tem o que dizer. */
    private fun achar(item: View, x: Float, y: Float): View? {
        if (item.visibility != View.VISIBLE) return null
        item.getLocationInWindow(canto)
        if (x < canto[0] || y < canto[1] || x >= canto[0] + item.width || y >= canto[1] + item.height) return null
        if (item is ViewGroup) {
            // O ultimo filho e o que esta por cima.
            for (i in item.childCount - 1 downTo 0) achar(item.getChildAt(i), x, y)?.let { return it }
        }
        return item.takeIf { nomeDe(it) != null }
    }

    private fun nomeDe(item: View): String? {
        val escrito = when (item) {
            is EditText -> item.text?.takeIf { it.isNotBlank() } ?: item.hint
            is TextView -> item.text
            else -> null
        }
        val nome = (item.contentDescription?.takeIf { it.isNotBlank() } ?: escrito)?.toString()
        if (nome.isNullOrBlank()) return null
        return NomeFalado.de(
            nome,
            ativo = item.isEnabled,
            marcado = (item as? Checkable)?.isChecked == true,
            campo = item is EditText,
        )
    }

    private fun lista(item: View): Pair<AdapterView<*>, View>? {
        var filho = item
        var pai = item.parent
        while (pai is View) {
            if (pai is AdapterView<*>) return pai to filho
            filho = pai
            pai = pai.parent
        }
        return null
    }

    private fun ativavel(item: View) = item.isEnabled && (item.isClickable || lista(item) != null)

    private fun ativar(item: View) {
        if (item is EditText) {
            // Tocar em um campo de texto e abrir o teclado nele.
            item.requestFocus()
            (item.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showSoftInput(item, 0)
            return
        }
        if (item.isClickable) {
            item.performClick()
            return
        }
        val (lista, linha) = lista(item) ?: return
        val posicao = lista.getPositionForView(linha)
        if (posicao != AdapterView.INVALID_POSITION) lista.performItemClick(linha, posicao, lista.getItemIdAtPosition(posicao))
    }

    /** Fica entre a janela e quem cuida dela, so para ver por onde o dedo passa. O resto segue igual. */
    private inner class Escuta(
        private val janela: Window,
        private val original: Window.Callback,
    ) : Window.Callback by original {

        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
            passou(janela, event)
            return original.dispatchGenericMotionEvent(event)
        }

        // Estes tem um jeito padrao na interface, que o "by" nao repassa sozinho.
        override fun onSearchRequested(searchEvent: SearchEvent?) = original.onSearchRequested(searchEvent)

        override fun onWindowStartingActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? =
            original.onWindowStartingActionMode(callback, type)

        override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>?, menu: Menu?, deviceId: Int) =
            original.onProvideKeyboardShortcuts(data, menu, deviceId)

        override fun onPointerCaptureChanged(hasCapture: Boolean) = original.onPointerCaptureChanged(hasCapture)
    }
}
