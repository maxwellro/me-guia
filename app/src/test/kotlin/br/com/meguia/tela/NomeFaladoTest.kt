package br.com.meguia.tela

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NomeFaladoTest {

    @Test
    fun `nome simples e dito como esta`() {
        assertEquals("Gravar vídeo", NomeFalado.de("Gravar vídeo"))
    }

    @Test
    fun `botao de duas linhas vira uma frase so`() {
        assertEquals("Uso: tripé", NomeFalado.de("Uso:\n  tripé "))
    }

    @Test
    fun `botao desligado avisa que nao da para usar`() {
        assertEquals("Usar esta. Indisponível.", NomeFalado.de("Usar esta", ativo = false))
    }

    @Test
    fun `item escolhido da lista avisa que esta marcado`() {
        assertEquals("Alta, Full HD. Marcado.", NomeFalado.de("Alta, Full HD.", marcado = true))
    }

    @Test
    fun `campo de texto diz o que e antes do que tem escrito`() {
        assertEquals("Campo de texto. Escreva aqui a sua sugestão.", NomeFalado.de("Escreva aqui a sua sugestão", campo = true))
    }

    @Test
    fun `a explicacao de como ativar vem depois do nome`() {
        assertEquals("Flash: desligado. Para ativar, segure o dedo.", NomeFalado.juntar(listOf("Flash: desligado", "Para ativar, segure o dedo.")))
    }

    @Test
    fun `segurar so ativa depois de o nome ter sido dito`() {
        val curto = NomeFalado.prazoDeSegurar("Parar".length)
        val longo = NomeFalado.prazoDeSegurar("Qualidade do vídeo: alta, Full HD".length)
        assertTrue(curto >= NomeFalado.tempoDaVoz("Parar".length) + 1000)
        assertTrue(longo > curto)
    }

    @Test
    fun `nome muito longo nao deixa o prazo sem fim`() {
        assertTrue(NomeFalado.prazoDeSegurar(5000) <= 10_000)
    }

    @Test
    fun `dedo parado depois de ativar nao ativa o que aparece embaixo dele`() {
        assertFalse(NomeFalado.podeSegurar(desdeAtivarMs = 300, trocouDeJanela = false))
        assertTrue(NomeFalado.podeSegurar(desdeAtivarMs = 5000, trocouDeJanela = false))
    }

    @Test
    fun `janela que abre debaixo do dedo nao e ativada por ele`() {
        assertFalse(NomeFalado.podeSegurar(desdeAtivarMs = 60_000, trocouDeJanela = true))
    }
}
