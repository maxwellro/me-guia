package br.com.meguia.edicao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AndamentoTest {
    @Test fun `fala de dez em dez e com pausa`() {
        val a = Andamento()
        a.comecar(1000)
        assertNull(a.frase(30, 3000))
        assertEquals("30 por cento.", a.frase(30, 5000))
        assertNull(a.frase(60, 7000))
        assertNull(a.frase(35, 9500))
        assertEquals("41 por cento.", a.frase(41, 10_000))
    }

    @Test fun `parado avisa que ainda esta trabalhando`() {
        val a = Andamento()
        a.comecar(0)
        assertNull(a.frase(3, 8000))
        assertEquals("Ainda preparando. 3 por cento.", a.frase(3, 12_000))
    }

    @Test fun `no fim quem fala e o aviso de pronto`() {
        val a = Andamento()
        a.comecar(0)
        assertNull(a.frase(100, 20_000))
    }
}