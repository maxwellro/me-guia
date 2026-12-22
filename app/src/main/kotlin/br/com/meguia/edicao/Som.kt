package br.com.meguia.edicao

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Contas sobre o som do video. Os niveis sao a forca do som (de 0 a 1) em
 * cada pedaco de [JANELA_MS] milissegundos.
 */
object Som {
    const val JANELA_MS = 50

    /** Musica de fundo 20 dB abaixo da voz, como o W3C recomenda para a fala continuar facil de entender. */
    private const val ABAIXO_DA_VOZ_DB = 20f

    /** Respiro que fica depois da ultima palavra. */
    private const val RESPIRO_MS = 700L

    /** Cortar menos que isso nao faz diferenca. */
    private const val CORTE_MINIMO_MS = 500L

    /** Nunca tira mais que isso, para um engano nao estragar o video. */
    private const val CORTE_MAXIMO_MS = 10_000L

    /** Nao chegou som nenhum: microfone desligado ou sem bateria. */
    fun mudo(niveis: FloatArray) = niveis.isNotEmpty() && niveis.max() < 0.001f

    /** Acima deste nivel conta como fala. Nulo quando nao da para separar a fala do barulho. */
    private fun limiar(niveis: FloatArray): Float? {
        if (niveis.size < 20) return null
        val ordem = niveis.sortedArray()
        val chao = ordem[ordem.size / 10]
        val forte = ordem[ordem.size * 95 / 100]
        if (forte < 0.003f) return null
        val corte = max(chao * 2f, forte * 0.1f)
        return corte.takeIf { it < forte * 0.7f }
    }

    /** Forca media da fala, sem contar as pausas. */
    fun nivelDaFala(niveis: FloatArray): Float? {
        val corte = limiar(niveis) ?: return null
        return media(niveis.filter { it > corte })
    }

    /** Forca media da musica, sem contar silencio no comeco. */
    fun nivelDaMusica(niveis: FloatArray): Float {
        val maior = niveis.maxOrNull() ?: return 0f
        return media(niveis.filter { it > maior * 0.05f }) ?: 0f
    }

    private fun media(partes: List<Float>): Float? =
        if (partes.isEmpty()) null else sqrt(partes.sumOf { (it * it).toDouble() } / partes.size).toFloat()

    /** Por quanto multiplicar a musica para ela ficar de fundo. */
    fun ganho(voz: Float?, musica: Float): Float {
        if (musica <= 0f) return 0f
        // Sem fala no video, a musica fica num volume moderado.
        val alvo = if (voz == null) 0.1f else voz * 10f.pow(-ABAIXO_DA_VOZ_DB / 20)
        return min(alvo / musica, 4f)
    }

    /**
     * Onde o video deve terminar, em milissegundos, ou nulo para nao cortar.
     * [saiuHaMs]: quanto antes do fim a pessoa saiu do lugar para parar a
     * gravacao. Depois disso, um barulho curto e a cadeira ou o botao, nao fala.
     */
    fun novoFim(niveis: FloatArray, duracaoMs: Long, saiuHaMs: Long?): Long? {
        val corte = limiar(niveis) ?: return null
        val saiu = if (saiuHaMs == null) Int.MAX_VALUE else ((duracaoMs - saiuHaMs) / JANELA_MS).toInt()
        var fimDaFala = -1
        var comeco = -1
        var ultimo = -1
        var ativos = 0
        fun fecharTrecho() {
            val minimo = if (comeco >= saiu) 12 else 4
            if (ativos >= minimo) fimDaFala = ultimo
        }
        niveis.forEachIndexed { i, nivel ->
            if (nivel <= corte) return@forEachIndexed
            // Pausas de ate 300 ms fazem parte da mesma frase.
            if (comeco < 0 || i - ultimo > 6) {
                if (comeco >= 0) fecharTrecho()
                comeco = i
                ativos = 0
            }
            ultimo = i
            ativos++
        }
        if (comeco >= 0) fecharTrecho()
        if (fimDaFala < 0) return null
        val novo = max((fimDaFala + 1L) * JANELA_MS + RESPIRO_MS, duracaoMs - CORTE_MAXIMO_MS)
        return novo.takeIf { duracaoMs - it >= CORTE_MINIMO_MS }
    }
}

/** Junta as amostras e devolve a forca do som em cada pedaco de [Som.JANELA_MS]. */
class Medidor {
    private val niveis = ArrayList<Float>()
    private var soma = 0.0
    private var contadas = 0

    fun somar(bloco: ShortArray, taxa: Int, canais: Int) {
        val porJanela = taxa * Som.JANELA_MS / 1000 * canais
        for (amostra in bloco) {
            val v = amostra / 32768.0
            soma += v * v
            if (++contadas >= porJanela) {
                niveis += sqrt(soma / contadas).toFloat()
                soma = 0.0
                contadas = 0
            }
        }
    }

    val milissegundos get() = niveis.size.toLong() * Som.JANELA_MS

    fun resultado() = niveis.toFloatArray()
}

/**
 * A trilha repetida ate o video acabar, convertida para a taxa de som do video.
 * [ler] devolve o proximo bloco ou nulo no fim; [reiniciar] volta para o comeco.
 */
class Trilha(
    private val ler: () -> ShortArray?,
    private val reiniciar: () -> Unit,
    taxa: () -> Int,
    canais: () -> Int,
    taxaDoVideo: Int,
) {
    private var bloco = ShortArray(0)
    private var posicao = 0
    private var fracao = 0.0
    private val agora = FloatArray(2)
    private val depois = FloatArray(2)
    private val canais: Int
    private val passo: Double

    init {
        // A taxa certa so aparece depois de decodificar o primeiro bloco.
        bloco = ler() ?: ShortArray(0)
        this.canais = canais().coerceAtLeast(1)
        passo = taxa().toDouble() / taxaDoVideo
        avancar()
        avancar()
    }

    private fun avancar() {
        depois.copyInto(agora)
        if (posicao + canais > bloco.size) {
            posicao = 0
            bloco = ler() ?: run {
                reiniciar()
                ler() ?: ShortArray(0)
            }
        }
        if (bloco.size < canais) {
            depois.fill(0f)
            return
        }
        depois[0] = bloco[posicao].toFloat()
        depois[1] = bloco[posicao + if (canais > 1) 1 else 0].toFloat()
        posicao += canais
    }

    /** Poe em [saida] o proximo instante da trilha, esquerda e direita. */
    fun proximo(saida: FloatArray) {
        val f = fracao.toFloat()
        saida[0] = agora[0] + (depois[0] - agora[0]) * f
        saida[1] = agora[1] + (depois[1] - agora[1]) * f
        fracao += passo
        while (fracao >= 1) {
            avancar()
            fracao -= 1
        }
    }
}

/** A trilha entra em 1 segundo e vai sumindo nos 2 ultimos. */
fun entradaESaida(ms: Long, fimMs: Long): Float =
    min(ms / 1000f, (fimMs - ms) / 2000f).coerceIn(0f, 1f)