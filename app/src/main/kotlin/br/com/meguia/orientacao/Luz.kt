package br.com.meguia.orientacao

import kotlin.math.max
import kotlin.math.min

/**
 * Claridade medida pelo scanner facial, de 0 (preto) a 255 (branco).
 * [direita] e [esquerda] sao os lados da pessoa, nao os da imagem.
 */
data class LuzDoRosto(
    val direita: Float,
    val esquerda: Float,
    /** O que aparece em volta da pessoa. */
    val fundo: Float?,
    /** Parte do rosto que ficou branca, sem detalhe, de 0 a 1. */
    val estourado: Float,
) {
    val rosto get() = (direita + esquerda) / 2
}

/** Quem nao enxerga nao tem como conferir a luz sozinho. [conselho] diz o que melhorar. */
enum class DicaDeLuz(private val conselho: String) {
    BOA(""),
    ATRAS("A luz está atrás de você. Vire de frente para ela."),
    ESCURA("Seu rosto está escuro. Acenda uma luz."),
    FORTE("A luz está forte demais no seu rosto. Afaste-se um pouco dela."),
    DIREITA_ESCURA("O lado direito do seu rosto está escuro. A luz vem da sua esquerda. Vire um pouco para ela."),
    ESQUERDA_ESCURA("O lado esquerdo do seu rosto está escuro. A luz vem da sua direita. Vire um pouco para ela."),
    ;

    /** Dita assim que o rosto aparece, antes de orientar a posicao. */
    val aoAchar get() = if (this == BOA) "A iluminação está boa." else "A iluminação não está muito boa. $conselho"

    /** Dita quando a luz muda com a pessoa ja no lugar. */
    val aoMudar get() = if (this == BOA) "Agora a iluminação está boa." else aoAchar
}

/**
 * Frase de quando a pessoa chega ao lugar certo. Luz ruim avisa, mas nao
 * impede de gravar. [foto] e nulo quando nao da para comandar por voz.
 */
fun fraseNoLugar(base: String, dica: DicaDeLuz?, foto: Boolean?): String = when {
    dica == null || dica == DicaDeLuz.BOA -> listOfNotNull(
        base, dica?.aoAchar,
        when (foto) {
            true -> "Diga: tirar foto."
            false -> "Diga: pode gravar."
            null -> null
        },
    )
    else -> listOf(
        base, "Mas a iluminação ainda não está muito boa.",
        when (foto) {
            true -> "Procure outro lugar ou diga: tirar foto."
            false -> "Procure outro lugar ou diga: iniciar a gravação."
            null -> "Se puder, procure outro lugar."
        },
    )
}.joinToString(" ")

/** Limites da luz. E aqui que se ajusta depois dos testes. */
data class LimitesDeLuz(
    val rostoEscuro: Float = 55f,
    val rostoNaContraluz: Float = 90f,
    /** Quantas vezes o fundo e mais claro que o rosto quando a luz esta atras. */
    val fundoMaisClaro: Float = 2f,
    val estourado: Float = 0.15f,
    /** Um lado com menos que esta parte da claridade do outro. Uma sombra leve e bonita e nao incomoda. */
    val ladoEscuro: Float = 0.60f,
)

/** Transforma a medida do scanner em uma dica que nao fica mudando a toda hora. */
class AvaliadorDeLuz(
    private val limites: LimitesDeLuz = LimitesDeLuz(),
    private val confirmarMs: Long = 1500,
) {
    private val direita = Suave(800f)
    private val esquerda = Suave(800f)
    private val fundo = Suave(800f)
    private val estourado = Suave(800f)
    private var ultimaVezMs = 0L
    private var candidata: DicaDeLuz? = null
    private var desdeMs = 0L

    /** Nulo enquanto ainda nao mediu o bastante. */
    var dica: DicaDeLuz? = null
        private set
    var luz: LuzDoRosto? = null
        private set

    fun reiniciar() {
        listOf(direita, esquerda, fundo, estourado).forEach { it.limpar() }
        candidata = null
        dica = null
        luz = null
    }

    fun atualizar(medida: LuzDoRosto, agoraMs: Long) {
        val dt = agoraMs - ultimaVezMs
        ultimaVezMs = agoraMs
        direita.somar(medida.direita, dt)
        esquerda.somar(medida.esquerda, dt)
        estourado.somar(medida.estourado, dt)
        medida.fundo?.let { fundo.somar(it, dt) }
        val agora = LuzDoRosto(direita.valor!!, esquerda.valor!!, fundo.valor, estourado.valor!!)
        luz = agora

        val nova = avaliar(agora)
        if (nova != candidata) {
            candidata = nova
            desdeMs = agoraMs
        }
        if (agoraMs - desdeMs >= confirmarMs) dica = nova
    }

    private fun avaliar(l: LuzDoRosto): DicaDeLuz {
        val escuro = min(l.direita, l.esquerda)
        val claro = max(l.direita, l.esquerda)
        return when {
            l.estourado > limites.estourado -> DicaDeLuz.FORTE
            l.fundo != null && l.rosto < limites.rostoNaContraluz &&
                l.fundo > l.rosto * limites.fundoMaisClaro -> DicaDeLuz.ATRAS
            l.rosto < limites.rostoEscuro -> DicaDeLuz.ESCURA
            escuro >= claro * limites.ladoEscuro -> DicaDeLuz.BOA
            l.direita < l.esquerda -> DicaDeLuz.DIREITA_ESCURA
            else -> DicaDeLuz.ESQUERDA_ESCURA
        }
    }
}
