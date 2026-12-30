package br.com.meguia.voz

import android.media.AudioAttributes.CONTENT_TYPE_MUSIC
import android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION
import android.media.AudioAttributes.CONTENT_TYPE_SPEECH
import android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
import android.media.AudioAttributes.USAGE_MEDIA
import org.junit.Assert.assertEquals
import org.junit.Test

class LeitorDeTelaTest {
    private val talkBack = Som(USAGE_ASSISTANCE_ACCESSIBILITY, CONTENT_TYPE_SPEECH)
    private val outroLeitor = Som(USAGE_MEDIA, CONTENT_TYPE_SPEECH)
    private val programa = Som(USAGE_MEDIA, Voz.TIPO)

    private fun confere(esperado: Boolean, vozDoPrograma: Boolean, vararg sons: Som) =
        assertEquals(esperado, outroFalando(sons.toList(), vozDoPrograma))

    @Test fun `percebe o TalkBack e os outros leitores`() {
        confere(true, false, talkBack)
        confere(true, false, outroLeitor)
    }

    @Test fun `percebe o leitor por cima da voz do programa`() {
        confere(true, true, talkBack, programa)
        confere(true, true, outroLeitor, programa)
    }

    @Test fun `nao confunde a propria voz, estalos nem musica`() {
        confere(false, true, programa)
        confere(false, false, Som(USAGE_ASSISTANCE_ACCESSIBILITY, CONTENT_TYPE_SONIFICATION))
        confere(false, false, Som(USAGE_MEDIA, CONTENT_TYPE_MUSIC))
        confere(false, false)
    }

    @Test fun `tempo de leitura cresce com o texto e tem limite`() {
        assertEquals(2800L, tempoDeLeitura(10))
        assertEquals(7000L, tempoDeLeitura(300))
    }

    @Test fun `motor de voz que ignora o tipo pedido nao cala o programa`() = confere(false, true, outroLeitor)
}
class VezDoLeitorTest {

    @Test fun `enquanto o leitor fala, a vez e dele`() {
        assertEquals(true, vezDoLeitor(falando = true, mudou = true, passouMs = 3000))
    }

    @Test fun `leitor que nunca avisa que terminou nao deixa o programa mudo para sempre`() {
        assertEquals(false, vezDoLeitor(falando = true, mudou = true, passouMs = 25_000))
    }

    @Test fun `depois do nome do botao, espera o leitor emendar a dica de toque`() {
        // O leitor para, e meio segundo depois diz "toque duas vezes para ativar".
        assertEquals(true, vezDoLeitor(falando = false, mudou = true, passouMs = 600))
        assertEquals(true, vezDoLeitor(falando = false, mudou = true, passouMs = 1200))
    }

    @Test fun `passado o silencio, a voz do programa volta`() {
        assertEquals(false, vezDoLeitor(falando = false, mudou = true, passouMs = 1600))
    }

    @Test fun `sem leitor falando desde que o programa abriu, nao ha espera`() {
        assertEquals(false, vezDoLeitor(falando = false, mudou = false, passouMs = 100))
    }
}
