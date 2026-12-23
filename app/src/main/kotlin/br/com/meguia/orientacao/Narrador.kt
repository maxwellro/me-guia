package br.com.meguia.orientacao

/** Decide a hora de falar, para a voz nao se atropelar, nao repetir demais e deixar a pessoa falar. */
class Narrador(
    private val repetirMs: Long = 4000,
    private val repetirSemRostoMs: Long = 8000,
    /** Silencio depois de cada frase. E nele que a pessoa consegue dizer um comando. */
    private val respiroMs: Long = 1800,
    /** A orientacao nova precisa se manter esse tempo antes de ser dita: so fala do que tem certeza. */
    private val firmeMs: Long = 800,
    /** A boa noticia espera menos: a tela ja ficou verde. */
    private val firmeNoLugarMs: Long = 300,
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

    /**
     * Devolve a orientacao que deve ser falada agora, ou nada.
     * [podeCortar]: o que a voz esta dizendo e uma orientacao, que pode ser interrompida.
     */
    fun proxima(orientacao: Orientacao, falando: Boolean, agoraMs: Long, podeCortar: Boolean = false): Orientacao? {
        if (orientacao != vista) {
            vista = orientacao
            vistaDesdeMs = agoraMs
        }
        val firme = agoraMs - vistaDesdeMs
        val chegou = orientacao == Orientacao.CENTRALIZADO && ultima != Orientacao.CENTRALIZADO && firme >= firmeNoLugarMs
        if (falando) {
            livreDesdeMs = agoraMs
            // Chegou ao lugar enquanto a voz ainda mandava andar: a frase antiga ja nao vale.
            if (!(chegou && podeCortar)) return null
        }
        val pausa = agoraMs - livreDesdeMs
        val falar = when {
            chegou -> true
            orientacao != ultima -> pausa >= respiroMs && firme >= firmeMs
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
