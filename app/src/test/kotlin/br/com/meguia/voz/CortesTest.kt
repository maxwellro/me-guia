package br.com.meguia.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CortesTest {

    @Test fun `aviso cortado pela primeira vez e repetido`() {
        assertEquals("A luz está fraca.", Cortes().cortou("A luz está fraca.", 1000))
    }

    @Test fun `aviso cortado de novo nao e repetido outra vez`() {
        val cortes = Cortes()
        cortes.cortou("A luz está fraca.", 1000)
        assertNull(cortes.cortou("A luz está fraca.", 5000))
        assertNull(cortes.cortou("A luz está fraca.", 9000))
    }

    @Test fun `aviso diferente comeca a contar do zero`() {
        val cortes = Cortes()
        cortes.cortou("A luz está fraca.", 1000)
        cortes.cortou("A luz está fraca.", 5000)
        assertEquals("Vídeo salvo.", cortes.cortou("Vídeo salvo.", 6000))
    }

    @Test fun `o mesmo aviso, bem mais tarde, vale como novo`() {
        val cortes = Cortes()
        cortes.cortou("Flash ligado.", 1000)
        cortes.cortou("Flash ligado.", 3000)
        assertEquals("Flash ligado.", cortes.cortou("Flash ligado.", 120_000))
    }

    @Test fun `orientacao cortada nao e repetida`() {
        // A orientacao nao fica guardada: e refeita com a imagem do momento.
        assertNull(Cortes().cortou(null, 1000))
    }
}
