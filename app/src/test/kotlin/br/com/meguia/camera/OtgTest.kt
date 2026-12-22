package br.com.meguia.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtgTest {
    @Test fun `so algumas marcas precisam da opcao`() {
        assertTrue(Otg.precisa("Xiaomi", "POCO"))
        assertTrue(Otg.precisa("OnePlus", "OnePlus"))
        assertEquals(false, Otg.precisa("samsung", "samsung"))
        assertEquals(false, Otg.precisa("motorola", "motorola"))
    }

    @Test fun `explica uma vez e depois so lembra quem usa microfone externo`() {
        assertTrue(Otg.aoAbrir(jaExplicou = false, jaUsouExterno = false)!!.startsWith("Neste celular"))
        assertTrue(Otg.aoAbrir(jaExplicou = true, jaUsouExterno = true)!!.startsWith("O microfone externo não está"))
        assertNull(Otg.aoAbrir(jaExplicou = true, jaUsouExterno = false))
    }
}