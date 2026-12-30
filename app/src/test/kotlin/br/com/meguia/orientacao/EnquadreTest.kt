package br.com.meguia.orientacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnquadreTest {
    private var agora = 0L

    private fun mostrar(o: Orientador, p: Pessoa?, ms: Long): Resultado {
        val fim = agora + ms
        var r = o.atual
        while (agora < fim) { agora += 50; r = o.atualizar(p, agora) }
        return r
    }

    private fun selfie() = Orientador(Enquadre.medidas(naMao = true, enquadre = Enquadre.MEIO_CORPO))
    private fun tripe(e: Enquadre) = Orientador(Enquadre.medidas(naMao = false, enquadre = e))

    @Test fun `o tripe sem escolha continua com as medidas de sempre`() {
        assertEquals(Enquadramento(), Enquadre.medidas(naMao = false, enquadre = Enquadre.MEIO_CORPO))
        assertEquals(Enquadre.MEIO_CORPO, Enquadre.doNome(null))
        assertEquals(Enquadre.CORPO_INTEIRO, Enquadre.doNome("CORPO_INTEIRO"))
        assertEquals(Enquadre.MEIO_CORPO, Enquadre.CORPO_INTEIRO.proximo())
    }

    @Test fun `na selfie quem se mexe e o celular, para o lado contrario`() {
        // Rosto a esquerda da imagem: no tripe a pessoa iria para a esquerda dela; na mao, o celular vai para a direita.
        val r = mostrar(selfie(), Pessoa(0.15f, 0.42f, 0.30f), 1500)
        assertEquals(Orientacao.ESQUERDA, r.orientacao)
        assertEquals("Leve o celular para a sua direita.", r.frase)
        assertEquals("Leve o celular só um pouquinho para a sua esquerda.", mostrar(selfie(), Pessoa(0.65f, 0.42f, 0.30f), 1500).frase)
    }

    @Test fun `na selfie a distancia e do braco e as folgas sao maiores`() {
        // Braco esticado e pau de selfie valem; mao tremendo um pouco tambem.
        for (p in listOf(Pessoa(0.5f, 0.42f, 0.30f), Pessoa(0.58f, 0.50f, 0.18f), Pessoa(0.42f, 0.33f, 0.40f))) {
            assertEquals("$p", Orientacao.CENTRALIZADO, mostrar(selfie(), p, 2000).orientacao)
        }
        assertEquals("Afaste um pouco o celular. Estique mais o braço.", mostrar(selfie(), Pessoa(0.5f, 0.42f, 0.55f), 1500).frase)
        assertEquals("Aproxime um pouco o celular do rosto.", mostrar(selfie(), Pessoa(0.5f, 0.42f, 0.08f), 1500).frase)
    }

    @Test fun `na selfie ombro cortado ou torto nao atrapalha`() {
        val p = Pessoa(
            0.5f, 0.42f, 0.32f,
            ombroDireito = Ponto(-0.2f, 0.80f), ombroEsquerdo = Ponto(1.2f, 0.95f), orelhasY = 0.42f,
            corpo = Corpo(Ponto(0.5f, 0.45f), Ponto(-0.2f, 0.80f), Ponto(1.2f, 0.95f)), corpoVirado = 40f,
        )
        assertEquals(Orientacao.CENTRALIZADO, mostrar(selfie(), p, 2500).orientacao)
        // No tripe, os mesmos ombros fora da imagem sao avisados.
        assertTrue(mostrar(Orientador(), p.copy(tamanho = 0.25f), 2500).orientacao != Orientacao.CENTRALIZADO)
    }

    @Test fun `na selfie sem rosto manda apontar o celular`() {
        val o = selfie()
        assertEquals("Não estou vendo seu rosto. Aponte a tela do celular para você.", o.atual.frase)
        mostrar(o, Pessoa(0.10f, 0.42f, 0.30f), 1000)
        assertEquals("Seu rosto saiu da imagem. Leve o celular para a sua direita.", mostrar(o, null, 2000).frase)
    }

    @Test fun `enquadramento de rosto pede a pessoa perto`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(tripe(Enquadre.ROSTO), Pessoa(0.5f, 0.45f, 0.35f), 2000).orientacao)
        // O que no meio corpo e o lugar certo, aqui e longe.
        assertEquals(Orientacao.MAIS_PERTO, mostrar(tripe(Enquadre.ROSTO), Pessoa(0.5f, 0.45f, 0.20f), 1500).orientacao)
        assertEquals(Orientacao.MAIS_LONGE, mostrar(tripe(Enquadre.ROSTO), Pessoa(0.5f, 0.45f, 0.50f), 1500).orientacao)
        // Celular deitado.
        val deitado = Pessoa(0.5f, 0.50f, 0.55f * 0.5625f, larguraImagem = 1f, alturaImagem = 0.5625f)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(tripe(Enquadre.ROSTO), deitado, 2000).orientacao)
    }

    @Test fun `corpo inteiro pede a pessoa longe, com a cabeca no alto e os pes dentro`() {
        // Rosto de 9% da altura, perto do alto, pes a 90% da altura.
        val boa = Pessoa(0.5f, 0.16f, 0.09f, pesY = 0.90f)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(tripe(Enquadre.CORPO_INTEIRO), boa, 2000).orientacao)
        // Perto como no meio corpo: longe de caber.
        assertEquals(Orientacao.MAIS_LONGE, mostrar(tripe(Enquadre.CORPO_INTEIRO), Pessoa(0.5f, 0.38f, 0.20f), 1500).orientacao)
        assertEquals(Orientacao.MAIS_PERTO, mostrar(tripe(Enquadre.CORPO_INTEIRO), Pessoa(0.5f, 0.16f, 0.04f), 1500).orientacao)
        // Cabeca no lugar, mas os pes passaram da borda de baixo.
        val semPes = mostrar(tripe(Enquadre.CORPO_INTEIRO), boa.copy(pesY = 1.08f), 2000)
        assertEquals(Orientacao.PES_CORTADOS, semPes.orientacao)
        assertEquals("Seus pés estão fora da imagem. Vá um pouco para trás.", semPes.frase)
        // Sem saber onde estao os pes, nao inventa.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(tripe(Enquadre.CORPO_INTEIRO), boa.copy(pesY = null), 2000).orientacao)
        // No meio corpo os pes nunca aparecem, e isso nao e erro.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(Orientador(), Pessoa(0.5f, 0.38f, 0.20f, pesY = 1.6f), 2000).orientacao)
    }

    @Test fun `corpo inteiro com o celular deitado`() {
        // Rosto de 8% da altura da imagem, com 20 cm de sobra em cima.
        val f = 0.08f
        val p = Pessoa(0.5f, (1.0f + 0.7f) * f, f * 0.5625f, larguraImagem = 1f, alturaImagem = 0.5625f, pesY = 0.85f)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(tripe(Enquadre.CORPO_INTEIRO), p, 2000).orientacao)
    }
}
