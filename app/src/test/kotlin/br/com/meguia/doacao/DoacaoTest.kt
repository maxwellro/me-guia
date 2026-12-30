package br.com.meguia.doacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoacaoTest {
    // CNPJ de exemplo, com os digitos certos. Nao e a chave de ninguem do projeto.
    private val exemplo = "11222333000181"

    @Test fun `confere os digitos do CNPJ`() {
        assertTrue(Doacao.cnpjValido(exemplo))
        assertTrue(Doacao.cnpjValido("11.222.333/0001-81"))
        assertFalse(Doacao.cnpjValido("11.222.333/0001-82"))
        assertFalse(Doacao.cnpjValido("11.222.333/1000-81"))
        assertFalse(Doacao.cnpjValido("00000000000000"))
        assertFalse(Doacao.cnpjValido("1122233300018"))
        assertFalse(Doacao.cnpjValido(""))
    }

    @Test fun `escreve e fala a chave`() {
        assertEquals("11.222.333/0001-81", Doacao.escrita(exemplo))
        assertEquals("1 1, 2 2 2, 3 3 3, 0 0 0 1, 8 1", Doacao.falada("11.222.333/0001-81"))
        assertEquals(exemplo, Doacao.soNumeros("11.222.333/0001-81"))
        // Chave de outro tipo fica como veio.
        assertEquals("contato@exemplo.com", Doacao.escrita(" contato@exemplo.com "))
    }

    @Test fun `o texto traz a chave e o nome para conferir`() {
        val tela = Doacao.naTela(exemplo, "Fulano de Tal")
        assertTrue(tela.contains("11.222.333/0001-81"))
        assertTrue(tela.contains("Fulano de Tal"))
        assertFalse(Doacao.naTela(exemplo, "").contains("nome"))
        assertTrue(Doacao.naVoz(exemplo, "Fulano de Tal").contains("1 1, 2 2 2"))
    }

    @Test fun `o apelo e dito uma vez por dia e so se houver chave`() {
        assertTrue(Doacao.horaDoApelo(exemplo, ultimoDia = 100, hoje = 101))
        assertFalse(Doacao.horaDoApelo(exemplo, ultimoDia = 101, hoje = 101))
        assertFalse(Doacao.horaDoApelo("", ultimoDia = 100, hoje = 101))
    }
}
