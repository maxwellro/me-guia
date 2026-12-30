package br.com.meguia.edicao

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConferenciaTest {

    @Test fun `video pronto inteiro passa`() {
        assertTrue(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = 62, esperado = 62))
        assertTrue(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = 60, esperado = 62))
        assertTrue(Conferencia.inteiro(bytes = 900_000, pendente = false, segundos = 4, esperado = 5))
    }

    @Test fun `video pronto vazio, pela metade ou ainda sendo gravado nao passa`() {
        assertFalse(Conferencia.inteiro(bytes = 0, pendente = false, segundos = 62, esperado = 62))
        assertFalse(Conferencia.inteiro(bytes = 5_000_000, pendente = true, segundos = 62, esperado = 62))
        assertFalse(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = 30, esperado = 62))
        assertFalse(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = 70, esperado = 62))
        assertFalse(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = 1, esperado = 3))
        assertFalse(Conferencia.inteiro(bytes = 5_000_000, pendente = false, segundos = -1, esperado = 0))
    }

    @Test fun `corte so no finalzinho dispensa guardar os dois videos`() {
        assertTrue(Conferencia.soOFinal(cortouMs = 4_000, comTrilha = false))
        assertTrue(Conferencia.soOFinal(cortouMs = 30_000, comTrilha = false))
        // Com trilha o original tem o som limpo: a pessoa decide.
        assertFalse(Conferencia.soOFinal(cortouMs = 4_000, comTrilha = true))
        // Corte grande pode ter levado algo que a pessoa queria.
        assertFalse(Conferencia.soOFinal(cortouMs = 45_000, comTrilha = false))
        assertFalse(Conferencia.soOFinal(cortouMs = 0, comTrilha = false))
    }

    @Test fun `so apaga o original com um nao claro e o video pronto conferido`() {
        assertTrue(Conferencia.podeApagar(querGuardar = false, respostaClara = true, prontoInteiro = true))
        // Disse sim.
        assertFalse(Conferencia.podeApagar(querGuardar = true, respostaClara = true, prontoInteiro = true))
        // Nao respondeu: o silencio chega como "nao", mas nao e uma resposta.
        assertFalse(Conferencia.podeApagar(querGuardar = false, respostaClara = false, prontoInteiro = true))
        // Disse nao, mas o video pronto nao passou na conferencia.
        assertFalse(Conferencia.podeApagar(querGuardar = false, respostaClara = true, prontoInteiro = false))
    }
}
