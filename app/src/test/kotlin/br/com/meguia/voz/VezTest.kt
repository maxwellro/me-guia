package br.com.meguia.voz

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VezTest {
    @Test fun `quando a pessoa comeca a falar a voz espera`() {
        val v = Vez()
        assertFalse(v.daPessoa(10_000))
        v.comecouAFalar(10_000)
        assertTrue(v.daPessoa(10_100))
        assertTrue(v.daPessoa(13_900))
    }

    @Test fun `a espera tem limite`() {
        val v = Vez()
        v.comecouAFalar(10_000)
        assertFalse(v.daPessoa(14_000))
    }

    @Test fun `depois que a pessoa para a voz espera so mais um pouco`() {
        val v = Vez()
        v.comecouAFalar(10_000)
        v.parouDeFalar(11_000)
        assertTrue(v.daPessoa(12_100))
        assertFalse(v.daPessoa(12_200))
    }

    @Test fun `parar de falar nunca aumenta a espera`() {
        val v = Vez()
        v.comecouAFalar(10_000)
        v.parouDeFalar(13_500)
        assertFalse(v.daPessoa(14_000))
        v.parouDeFalar(20_000)
        assertFalse(v.daPessoa(20_100))
    }

    @Test fun `a propria voz do programa no microfone nao conta como a pessoa falando`() {
        val v = Vez()
        v.vozDoPrograma(true, 10_000)
        v.comecouAFalar(10_000)
        assertFalse(v.daPessoa(10_100))
        v.vozDoPrograma(false, 10_300)
        v.comecouAFalar(10_400)
        assertFalse(v.daPessoa(10_500))
        v.comecouAFalar(10_700)
        assertTrue(v.daPessoa(10_800))
    }

    @Test fun `com barulho em volta a voz nao fica calada para sempre`() {
        val v = Vez()
        v.comecouAFalar(10_000)
        v.comecouAFalar(13_900)
        assertFalse(v.daPessoa(14_000))
        v.comecouAFalar(14_100)
        assertFalse(v.daPessoa(14_200))
    }

    @Test fun `depois que o programa fala a pessoa pode pedir a vez de novo`() {
        val v = Vez()
        v.comecouAFalar(10_000)
        v.programaFalou()
        assertFalse(v.daPessoa(10_100))
        v.comecouAFalar(20_000)
        assertTrue(v.daPessoa(20_100))
    }
}
