package br.com.meguia.voz

/**
 * Um aviso cortado pelo leitor de tela e dito de novo quando ele termina. Mas so uma vez:
 * se for cortado de novo, fica so escrito na tela. Sem este limite, a pessoa que procura um
 * botao com o dedo ouve o mesmo comeco de frase varias vezes, e as duas vozes se embolam.
 */
class Cortes(
    private val repeticoes: Int = 1,
    /** Depois deste tempo, a mesma frase conta como um aviso novo. */
    private val validadeMs: Long = 30_000,
) {
    private var frase: String? = null
    private var vezes = 0
    private var ultimoMs = 0L

    /** O leitor cortou a [cortada]. Devolve a frase se ela ainda deve ser repetida. */
    fun cortou(cortada: String?, agoraMs: Long): String? {
        cortada ?: return null
        vezes = if (cortada == frase && agoraMs - ultimoMs < validadeMs) vezes + 1 else 1
        frase = cortada
        ultimoMs = agoraMs
        return cortada.takeIf { vezes <= repeticoes }
    }
}
