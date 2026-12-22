package br.com.meguia.orientacao

/** Decide a hora de falar, para a voz nao se atropelar nem repetir demais. */
class Narrador(
    private val repetirMs: Long = 2500,
    private val repetirSemRostoMs: Long = 6000,
) {
    private var ultima: Orientacao? = null
    private var livreDesdeMs = 0L

    fun reiniciar() {
        ultima = null
    }

    /** A saudacao ja disse que esta procurando o rosto: nao repetir em seguida. */
    fun jaDisse(orientacao: Orientacao, agoraMs: Long) {
        ultima = orientacao
        livreDesdeMs = agoraMs
    }

    /** Devolve a orientacao que deve ser falada agora, ou nada. */
    fun proxima(orientacao: Orientacao, falando: Boolean, agoraMs: Long): Orientacao? {
        if (falando) {
            livreDesdeMs = agoraMs
            return null
        }
        val pausa = agoraMs - livreDesdeMs
        val falar = when {
            orientacao != ultima -> true
            orientacao == Orientacao.CENTRALIZADO -> false
            // Sem ninguem para orientar, repetir muito so incomoda.
            orientacao == Orientacao.PROCURANDO -> pausa >= repetirSemRostoMs
            else -> pausa >= repetirMs
        }
        if (!falar) return null
        ultima = orientacao
        livreDesdeMs = agoraMs
        return orientacao
    }
}