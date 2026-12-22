package br.com.meguia.voz

/**
 * Quando a pessoa comeca a falar, a voz do programa espera ela terminar.
 * Sem isso, quem quer dizer um comando nunca acha um silencio.
 */
class Vez(
    /** O maximo que a voz espera por uma fala. */
    private val esperaMs: Long = 4000,
    /** Depois que a pessoa para, o celular ainda leva um pouco para entender o que ela disse. */
    private val depoisMs: Long = 1200,
    /** A voz do proprio programa tambem chega ao microfone, com um pouco de atraso. */
    private val ecoMs: Long = 600,
) {
    private var ateMs = 0L
    private var jaCedeu = false
    private var vozAteMs: Long? = null

    /** Chamar sempre, dizendo se o programa (ou o leitor de tela) esta falando. */
    fun vozDoPrograma(falando: Boolean, agoraMs: Long) {
        if (falando) vozAteMs = agoraMs
    }

    fun comecouAFalar(agoraMs: Long) {
        val voz = vozAteMs
        if (voz != null && agoraMs - voz < ecoMs) return
        // Uma vez por frase do programa: com barulho em volta, ele nao pode ficar calado para sempre.
        if (jaCedeu) return
        jaCedeu = true
        ateMs = agoraMs + esperaMs
    }

    fun parouDeFalar(agoraMs: Long) {
        if (ateMs > agoraMs + depoisMs) ateMs = agoraMs + depoisMs
    }

    /** Verdadeiro enquanto a voz do programa deve esperar. */
    fun daPessoa(agoraMs: Long) = agoraMs < ateMs

    /** O programa falou: a pessoa pode pedir a vez de novo. */
    fun programaFalou() {
        jaCedeu = false
        ateMs = 0
    }
}
