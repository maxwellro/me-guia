package br.com.meguia.camera

import android.view.KeyEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisparoTest {

    @Test fun `botao do pau de selfie dispara no tripe e na selfie`() {
        for (naMao in listOf(false, true)) {
            assertTrue(Disparo.dispara(KeyEvent.KEYCODE_VOLUME_UP, externo = true, teclado = false, naMao = naMao))
            assertTrue(Disparo.dispara(KeyEvent.KEYCODE_ENTER, externo = true, teclado = false, naMao = naMao))
            assertTrue(Disparo.dispara(KeyEvent.KEYCODE_CAMERA, externo = false, teclado = false, naMao = naMao))
        }
    }

    @Test fun `volume do proprio celular so dispara na selfie`() {
        assertFalse(Disparo.dispara(KeyEvent.KEYCODE_VOLUME_UP, externo = false, teclado = false, naMao = false))
        assertFalse(Disparo.dispara(KeyEvent.KEYCODE_VOLUME_DOWN, externo = false, teclado = false, naMao = false))
        assertTrue(Disparo.dispara(KeyEvent.KEYCODE_VOLUME_UP, externo = false, teclado = false, naMao = true))
        assertTrue(Disparo.dispara(KeyEvent.KEYCODE_VOLUME_DOWN, externo = false, teclado = false, naMao = true))
    }

    @Test fun `enter de um teclado de verdade nao dispara`() {
        assertFalse(Disparo.dispara(KeyEvent.KEYCODE_ENTER, externo = true, teclado = true, naMao = true))
        assertFalse(Disparo.dispara(KeyEvent.KEYCODE_ENTER, externo = false, teclado = false, naMao = true))
        assertFalse(Disparo.dispara(KeyEvent.KEYCODE_A, externo = true, teclado = false, naMao = true))
    }

    @Test fun `duas teclas no mesmo aperto contam uma vez`() {
        assertFalse(Disparo.repetido(1000, null))
        assertTrue(Disparo.repetido(1100, 1000))
        assertFalse(Disparo.repetido(2000, 1000))
    }
}
