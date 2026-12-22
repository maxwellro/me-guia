package br.com.meguia.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrofoneTest {
    @Test fun `confirma quando o som veio do externo`() {
        assertEquals("O som veio do microfone externo.", SomUsado(externo = true, doCelular = false).aviso(true))
    }

    @Test fun `avisa quando gravou com o celular tendo externo`() {
        val so = SomUsado(externo = false, doCelular = true)
        assertTrue(so.aviso(true)!!.startsWith("Atenção"))
        // Sem microfone externo, o do celular e o normal: nao precisa dizer nada.
        assertNull(so.aviso(false))
    }

    @Test fun `avisa quando o externo caiu no meio`() {
        assertTrue(SomUsado(externo = true, doCelular = true).aviso(true)!!.contains("falhou"))
    }

    @Test fun `sem informacao nao inventa`() {
        assertNull(SomUsado(externo = false, doCelular = false).aviso(true))
        assertNull(Sinal.FALHOU.aviso)
    }
}