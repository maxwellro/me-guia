package br.com.meguia.orientacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LuzTest {
    private val a = AvaliadorDeLuz()
    private var agora = 0L

    private fun medir(
        direita: Float, esquerda: Float, fundo: Float? = 90f, estourado: Float = 0f, ms: Long = 6000,
    ): DicaDeLuz? {
        val fim = agora + ms
        while (agora < fim) {
            agora += 100
            a.atualizar(LuzDoRosto(direita, esquerda, fundo, estourado), agora)
        }
        return a.dica
    }

    @Test fun `luz parecida dos dois lados esta boa`() {
        assertEquals(DicaDeLuz.BOA, medir(100f, 110f))
        assertEquals(DicaDeLuz.BOA, medir(80f, 105f)) // sombra leve
    }

    @Test fun `diz qual lado da pessoa esta escuro`() {
        assertEquals(DicaDeLuz.DIREITA_ESCURA, medir(50f, 130f))
        assertEquals(DicaDeLuz.ESQUERDA_ESCURA, medir(130f, 50f))
    }

    @Test fun `luz atras e diferente de quarto escuro`() {
        assertEquals(DicaDeLuz.ATRAS, medir(60f, 65f, fundo = 210f))
        assertEquals(DicaDeLuz.ESCURA, medir(35f, 40f, fundo = 30f))
    }

    @Test fun `rosto estourado`() = assertEquals(DicaDeLuz.FORTE, medir(230f, 240f, estourado = 0.4f))

    @Test fun `no lugar diz a luz e o que falar`() {
        val base = "Você está centralizado."
        assertEquals("$base A iluminação está boa. Diga: pode gravar.", fraseNoLugar(base, DicaDeLuz.BOA, false))
        assertEquals(
            "$base Mas a iluminação ainda não está muito boa. Procure outro lugar ou diga: iniciar a gravação.",
            fraseNoLugar(base, DicaDeLuz.ESCURA, false),
        )
        assertEquals("$base Diga: tirar foto.", fraseNoLugar(base, null, true))
        assertEquals(base, fraseNoLugar(base, null, null))
    }

    @Test fun `espera confirmar antes de falar`() {
        assertNull(medir(100f, 110f, ms = 500))
        assertEquals(DicaDeLuz.BOA, medir(100f, 110f, ms = 2000))
        assertEquals(DicaDeLuz.BOA, medir(30f, 30f, ms = 600)) // a mao passou na frente
    }
}
