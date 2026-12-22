package br.com.meguia.orientacao

/** Decide a hora de falar, para a voz nao se atropelar, nao repetir demais e deixar a pessoa falar. */
class Narrador(
    private val repetirMs: Long = 4000,
    private val repetirSemRostoMs: Long = 8000,
    /** Silencio depois de cada frase. E nele que a pessoa consegue dizer um comando. */
    private val respiroMs: Long = 1800,
    /** A orientacao nova precisa se manter esse tempo antes de ser dita: so fala do que tem certeza. */
    private val firmeMs: Long = 800,
) {
    private var ultima: Orientacao? = null
    private var livreDesdeMs = 0L
    private var vista: Orientacao? = null
    private var vistaDesdeMs = 0L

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
        if (orientacao != vista) {
            vista = orientacao
            vistaDesdeMs = agoraMs
        }
        if (falando) {
            livreDesdeMs = agoraMs
            return null
        }
        val pausa = agoraMs - livreDesdeMs
        val falar = when {
            orientacao != ultima -> pausa >= respiroMs && agoraMs - vistaDesdeMs >= firmeMs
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
