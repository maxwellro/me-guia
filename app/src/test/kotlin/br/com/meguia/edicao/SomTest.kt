package br.com.meguia.edicao

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SomTest {
    /** Pares de (milissegundos, nivel). */
    private fun som(vararg partes: Pair<Int, Float>) =
        partes.flatMap { (ms, nivel) -> List(ms / Som.JANELA_MS) { nivel } }.toFloatArray()

    private val fala = 0.1f
    private val silencio = 0.004f

    @Test fun `corta o silencio do final e deixa um respiro`() {
        val s = som(500 to silencio, 6000 to fala, 2500 to silencio)
        assertEquals(6500L + 700, Som.novoFim(s, 9000, null))
    }

    @Test fun `nao corta quem parou logo depois de falar`() {
        assertNull(Som.novoFim(som(500 to silencio, 6000 to fala, 900 to silencio), 7400, null))
    }

    @Test fun `pausa no meio da fala nao corta`() {
        val s = som(3000 to fala, 3000 to silencio, 2000 to fala, 2000 to silencio)
        assertEquals(8000L + 700, Som.novoFim(s, 10_000, null))
    }

    @Test fun `palavra curta de despedida fica`() {
        val s = som(5000 to fala, 1500 to silencio, 350 to fala, 2150 to silencio)
        assertEquals(6850L + 700, Som.novoFim(s, 9000, null))
    }

    @Test fun `barulho da cadeira depois de levantar nao conta como fala`() {
        val s = som(6000 to fala, 1000 to silencio, 350 to fala, 1650 to silencio)
        assertEquals(6000L + 700, Som.novoFim(s, 9000, saiuHaMs = 2200))
        // Clique do botao, curto demais para ser fala.
        val clique = som(6000 to fala, 1900 to silencio, 100 to 0.3f)
        assertEquals(6000L + 700, Som.novoFim(clique, 8000, null))
    }

    @Test fun `continuou falando enquanto levantava`() {
        val s = som(6000 to fala, 800 to silencio, 1200 to fala, 2000 to silencio)
        assertEquals(8000L + 700, Som.novoFim(s, 10_000, saiuHaMs = 3300))
    }

    @Test fun `sem fala ou so com barulho nao corta`() {
        assertNull(Som.novoFim(som(8000 to 0.001f), 8000, null))
        assertNull(Som.novoFim(som(8000 to 0.05f), 8000, null))
    }

    @Test fun `nunca tira mais de dez segundos`() {
        assertEquals(50_000L, Som.novoFim(som(20_000 to fala, 40_000 to silencio), 60_000, null))
    }

    @Test fun `trilha fica 20 dB abaixo da voz`() {
        val s = som(5000 to fala, 2000 to silencio)
        val voz = Som.nivelDaFala(s)!!
        assertEquals(fala, voz, 0.001f)
        val musica = Som.nivelDaMusica(som(1000 to 0f, 5000 to 0.25f))
        assertEquals(0.25f, musica, 0.001f)
        assertEquals(voz / 10, musica * Som.ganho(voz, musica), 0.0005f)
        assertEquals(0f, Som.ganho(voz, 0f))
    }

    @Test fun `percebe video sem som nenhum`() {
        assertEquals(true, Som.mudo(som(3000 to 0.0002f)))
        assertEquals(false, Som.mudo(som(3000 to 0.0002f, 200 to fala)))
        assertEquals(false, Som.mudo(som(3000 to silencio)))
    }

    @Test fun `medidor`() {
        val m = Medidor()
        m.somar(ShortArray(2 * 4800) { 16384 }, 48_000, 2)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), m.resultado(), 0.001f)
        assertEquals(100L, m.milissegundos)
    }

    private fun trilha(dados: List<ShortArray>, taxa: Int, canais: Int, saida: Int): Trilha {
        var i = 0
        return Trilha({ dados.getOrNull(i++) }, { i = 0 }, { taxa }, { canais }, saida)
    }

    @Test fun `trilha repete e atravessa blocos`() {
        val t = trilha(listOf(shortArrayOf(1, 2), shortArrayOf(3)), 48_000, 1, 48_000)
        val v = FloatArray(2)
        assertEquals(listOf(1f, 2f, 3f, 1f, 2f, 3f, 1f), List(7) { t.proximo(v); v[0] })
        assertEquals(v[0], v[1])
    }

    @Test fun `trilha muda de taxa e guarda os dois lados`() {
        val t = trilha(listOf(shortArrayOf(0, 100, 10, 200, 20, 300, 30, 400)), 24_000, 2, 48_000)
        val v = FloatArray(2)
        assertEquals(listOf(0f, 5f, 10f, 15f, 20f), List(5) { t.proximo(v); v[0] })
        assertEquals(300f, v[1])
    }

    @Test fun `trilha vazia vira silencio`() {
        val v = floatArrayOf(9f, 9f)
        trilha(emptyList(), 48_000, 2, 48_000).proximo(v)
        assertEquals(0f, v[0])
    }

    @Test fun `trilha entra e sai aos poucos`() {
        assertEquals(0f, entradaESaida(0, 10_000))
        assertEquals(1f, entradaESaida(5000, 10_000))
        assertEquals(0.5f, entradaESaida(9000, 10_000))
        assertEquals(0f, entradaESaida(10_000, 10_000))
    }

    @Test fun `percebe quando a pessoa se levanta no fim`() {
        val l = SaiuDoLugar()
        var agora = 0L
        fun ver(x: Float?, t: Float?, ms: Long) { repeat((ms / 100).toInt()) { agora += 100; l.atualizar(x, t, agora) } }
        ver(0.5f, 0.2f, 5000)
        assertNull(l.haQuantoMs(agora))
        ver(null, null, 300)
        ver(0.5f, 0.2f, 1000)
        assertNull(l.haQuantoMs(agora))
        ver(0.5f, 0.35f, 1500)
        val ha = l.haQuantoMs(agora)
        assertNotNull(ha)
        assertTrue("$ha", ha!! in 1300..1600)
    }
}