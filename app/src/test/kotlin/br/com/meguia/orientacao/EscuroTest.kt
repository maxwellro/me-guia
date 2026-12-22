package br.com.meguia.orientacao

import org.junit.Assert.assertEquals
import org.junit.Test

class EscuroTest {
    private fun depois(ms: Long, lux: Float?, imagem: Float?, rosto: Boolean = false): Boolean {
        val e = Escuro()
        var r = false
        for (agora in 0..ms step 100) r = e.atualizar(lux, imagem, rosto, agora)
        return r
    }

    @Test fun `lugar escuro oferece o flash so depois de confirmar`() {
        assertEquals(false, depois(2000, lux = 5f, imagem = 90f))
        assertEquals(true, depois(3500, lux = 5f, imagem = 90f))
    }

    @Test fun `sala normal nao pergunta`() = assertEquals(false, depois(9000, lux = 80f, imagem = 90f))

    @Test fun `sem sensor vale a imagem`() {
        assertEquals(true, depois(3500, lux = null, imagem = 20f))
        assertEquals(false, depois(9000, lux = null, imagem = 90f))
    }

    @Test fun `dedo na camera em lugar claro nao e escuro`() = assertEquals(false, depois(9000, lux = 200f, imagem = 5f))

    @Test fun `rosto escuro ja vem confirmado`() = assertEquals(true, depois(0, lux = 100f, imagem = 90f, rosto = true))
}