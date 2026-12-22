package br.com.meguia.sugestao

import org.junit.Assert.assertEquals
import org.junit.Test

class RascunhoTest {
    @Test fun `junta os pedacos e nao perde o fim cortado`() {
        val r = Rascunho()
        r.ouvindo("a voz")
        assertEquals("a voz", r.texto())
        assertEquals(true, r.fechar("a voz está baixa"))
        assertEquals(false, r.fechar(null))
        r.ouvindo("queria letras maiores")
        assertEquals(true, r.fechar(null))
        assertEquals("A voz está baixa. Queria letras maiores", r.texto())
    }

    @Test fun `texto muito longo e cortado`() {
        val r = Rascunho()
        r.fechar("a".repeat(5000))
        assertEquals(Rascunho.MAXIMO, r.texto().length)
    }
}