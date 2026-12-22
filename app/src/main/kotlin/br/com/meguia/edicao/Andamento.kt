package br.com.meguia.edicao

/** Decide quando falar a porcentagem, para informar sem encher os ouvidos. */
class Andamento(private val pausaMs: Long = 4000, private val passo: Int = 10, private val fazendo: String = "preparando") {
    private var falada = 0
    private var falouMs = 0L

    fun comecar(agoraMs: Long) {
        falada = 0
        falouMs = agoraMs
    }

    /** Frase para falar agora, ou nulo. */
    fun frase(porcento: Int, agoraMs: Long): String? {
        if (agoraMs - falouMs < pausaMs || porcento >= 100) return null
        // De dez em dez. Se demorar muito sem andar, confirma que ainda esta trabalhando.
        val parado = agoraMs - falouMs >= pausaMs * 3
        if (porcento < falada + passo && !parado) return null
        falada = porcento
        falouMs = agoraMs
        return if (parado) "Ainda $fazendo. $porcento por cento." else "$porcento por cento."
    }
}