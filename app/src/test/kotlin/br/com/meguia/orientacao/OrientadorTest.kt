package br.com.meguia.orientacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientadorTest {
    private val o = Orientador()
    private var agora = 0L

    private fun mostrar(p: Pessoa?, ms: Long, horizonte: Float = 0f, torto: Float = 0f): Resultado {
        val fim = agora + ms
        var r = o.atual
        while (agora < fim) { agora += 50; r = o.atualizar(p, agora, horizonte, torto) }
        return r
    }

    /** [dirY] e [esqY]: altura de cada ombro da pessoa na imagem (maior e mais baixo). */
    private fun pessoa(
        x: Float = 0.5f, y: Float = 0.38f, t: Float = 0.20f,
        dirY: Float = 0.55f, esqY: Float = 0.55f, orelhas: Float = 0.38f,
    ) = Pessoa(
        x, y, t,
        ombroDireito = Ponto(x - 0.28f, dirY), ombroEsquerdo = Ponto(x + 0.28f, esqY), orelhasY = orelhas,
    )

    @Test fun `rosto a esquerda da imagem manda para a esquerda da pessoa`() {
        assertEquals(Orientacao.ESQUERDA, mostrar(pessoa(x = 0.15f), 1000).orientacao)
        assertEquals(Orientacao.ESQUERDA, mostrar(pessoa(x = 0.42f), 1500).orientacao)
    }

    @Test fun `rosto a direita da imagem manda para a direita da pessoa`() {
        assertEquals(Orientacao.DIREITA, mostrar(pessoa(x = 0.85f), 1000).orientacao)
        assertEquals(Orientacao.DIREITA, mostrar(pessoa(x = 0.58f), 1500).orientacao)
    }

    @Test fun `pequenos desajeitos contam como centralizado`() {
        // Um pouco para o lado, um pouco mais alto e um ombro uns 5 graus mais baixo, como quem segura um violao.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(x = 0.54f, y = 0.44f, esqY = 0.52f), 2500).orientacao)
        o.reiniciar()
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(x = 0.46f, y = 0.31f, t = 0.28f, dirY = 0.52f), 2500).orientacao)
        o.reiniciar()
        // Deitado: fora do meio, mais perto e com mais sobra em cima do que o ideal.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = 0.44f, sobraCm = 13f, x = 0.54f), 2500).orientacao)
        o.reiniciar()
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = 0.32f, sobraCm = 3f, x = 0.46f), 2500).orientacao)
        o.reiniciar()
        // Celular 3 graus torto ainda passa.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(), 2500, torto = 3f).orientacao)
    }

    @Test fun `diz quanto andar em centimetros`() {
        // 0,30 da largura (0,5625) com rosto de 20 cm ocupando 0,20: perto de 17 cm.
        assertEquals("Uns 20 centímetros para a sua direita.", mostrar(pessoa(x = 0.80f), 2000).frase)
        assertEquals("Só um pouquinho para a sua direita.", mostrar(pessoa(x = 0.60f), 2000).frase)
    }

    @Test fun `distancia`() {
        assertEquals(Orientacao.MAIS_PERTO, mostrar(pessoa(t = 0.06f), 1500).orientacao)
        assertEquals(Orientacao.MAIS_LONGE, mostrar(pessoa(t = 0.45f), 1500).orientacao)
    }

    @Test fun `mais perto do que no primeiro teste com uma pessoa cega`() {
        // Onde a versao anterior ja dizia centralizado, agora pede para chegar perto.
        assertEquals(Orientacao.MAIS_PERTO, mostrar(inteira(t = 0.13f), 1500).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira(t = 0.20f), 2500).orientacao)
        assertEquals(Orientacao.MAIS_PERTO, mostrar(deitado(f = 0.27f), 2500).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = 0.40f, sobraCm = 9f), 2500).orientacao)
    }

    @Test fun `deitado corta perto dos mamilos`() {
        // Rosto de 20 cm e 10 cm de sobra: mamilos uns 46 cm abaixo do alto da cabeca.
        val f = 20f / (46f + 10f)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = f, sobraCm = 10f), 1500).orientacao)
        // Ate o umbigo, uns 65 cm abaixo, agora e longe demais.
        assertEquals(Orientacao.MAIS_PERTO, mostrar(deitado(f = 20f / 75f, sobraCm = 10f), 2500).orientacao)
    }

    @Test fun `em pe como na pesquisa de lives e vlogs`() {
        // Olhos a 35% do alto, cabeca (cabelo ao queixo, 24 cm) com 25% da altura.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira(y = 0.37f, t = 0.25f / 1.2f), 1500).orientacao)
    }

    @Test fun `em pe o queixo nunca passa de 70 por cento`() {
        val e = Enquadramento()
        val maisBaixo = e.alvoY + e.folgaY * e.folgaCentralizado + e.tamanhoMaximo / 2
        assertTrue("$maisBaixo", maisBaixo <= 0.70f)
    }

    @Test fun `deitado como na pesquisa`() {
        // Cabelo a 9% e cabeca com 44% da altura.
        val f = 0.44f / 1.2f
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = f, sobraCm = 0.09f / f * 20f), 1500).orientacao)
    }

    @Test fun `altura move o celular`() {
        assertEquals(Orientacao.SUBIR_CELULAR, mostrar(pessoa(y = 0.15f), 1000).orientacao)
        assertEquals(Orientacao.DESCER_CELULAR, mostrar(pessoa(y = 0.75f), 1500).orientacao)
    }

    @Test fun `ombro mais alto e o da pessoa`() {
        assertEquals(Orientacao.OMBRO_ESQUERDO_ALTO, mostrar(pessoa(esqY = 0.46f), 2500).orientacao)
        assertEquals(Orientacao.OMBRO_DIREITO_ALTO, mostrar(pessoa(dirY = 0.46f), 4000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(), 4000).orientacao)
    }

    @Test fun `celular torto nao vira ombro torto`() {
        // Linha dos ombros 9 graus inclinada na imagem, igual ao horizonte.
        val p = pessoa(dirY = 0.525f, esqY = 0.575f)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(p, 2500, horizonte = 9f).orientacao)
        assertEquals(Orientacao.CELULAR_TORTO_DIREITA, mostrar(p, 2500, horizonte = 9f, torto = 9f).orientacao)
    }

    @Test fun `ombros levantados em relacao ao normal da pessoa`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(), 3000).orientacao)
        assertEquals(Orientacao.OMBROS_LEVANTADOS, mostrar(pessoa(dirY = 0.49f, esqY = 0.49f), 3000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(), 3000).orientacao)
    }

    @Test fun `sem ombros na imagem ainda centraliza pelo rosto`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(Pessoa(0.5f, 0.38f, 0.20f), 1500).orientacao)
    }

    @Test fun `centralizado aguenta um balanco pequeno e corrige um grande`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(), 1000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(pessoa(x = 0.57f), 1500).orientacao)
        assertEquals(Orientacao.DIREITA, mostrar(pessoa(x = 0.62f), 1500).orientacao)
    }

    @Test fun `uma imagem perdida nao muda a frase`() {
        mostrar(pessoa(), 1000)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(null, 500).orientacao)
        assertEquals(Orientacao.PROCURANDO, mostrar(null, 1500).orientacao)
    }

    @Test fun `quem sai pela borda ouve para que lado voltar`() {
        mostrar(pessoa(x = 0.1f), 1000)
        assertEquals(Orientacao.SAIU_VOLTE_ESQUERDA, mostrar(null, 2000).orientacao)
        mostrar(pessoa(x = 0.9f), 1000)
        assertEquals(Orientacao.SAIU_VOLTE_DIREITA, mostrar(null, 2000).orientacao)
    }

    @Test fun `proximidade cresce perto do centro`() {
        val longe = mostrar(pessoa(x = 0.9f), 1000).proximidade
        val perto = mostrar(pessoa(x = 0.6f), 1500).proximidade
        assertTrue(perto > longe)
    }

    /** Celular deitado. [f]: altura do rosto na imagem. [sobraCm]: espaco acima da cabeca. */
    private fun deitado(f: Float = 0.37f, sobraCm: Float = 7f, x: Float = 0.5f) = Pessoa(
        x = x, y = (sobraCm / 20f + 0.7f) * f, tamanho = f * 0.5625f, larguraImagem = 1f, alturaImagem = 0.5625f,
    )

    @Test fun `deitado como na foto do primeiro teste nao centraliza mais`() {
        // Medidas de 21 de dezembro: a cabeca quase saiu por cima.
        val p = Pessoa(0.48f, 0.30f, 0.23f, larguraImagem = 1f, alturaImagem = 0.5625f)
        assertEquals(Orientacao.SUBIR_CELULAR, mostrar(p, 1500).orientacao)
        assertEquals(0.6f, o.medidas!!.sobraCm, 1f)
    }

    @Test fun `deitado deixa sobra acima da cabeca`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(), 1500).orientacao)
        assertEquals(Orientacao.SUBIR_CELULAR, mostrar(deitado(sobraCm = 0.5f), 2000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(), 2000).orientacao)
        assertEquals(Orientacao.DESCER_CELULAR, mostrar(deitado(sobraCm = 28f), 2000).orientacao)
    }

    @Test fun `deitado depois de centralizar aceita um balanco`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(), 1500).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(sobraCm = 4f), 2000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(sobraCm = 16f), 2000).orientacao)
    }

    @Test fun `deitado aceita onde a pessoa do teste conseguiu ficar`() {
        // Registro das 18:22 e 18:23: rosto de 0,34 a 0,37, com 8 a 10 cm de sobra.
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = 0.37f, sobraCm = 8f), 1500).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado(f = 0.34f, sobraCm = 10f), 1500).orientacao)
    }

    @Test fun `deitado longe ou perto demais`() {
        assertEquals(Orientacao.MAIS_LONGE, mostrar(deitado(f = 0.52f), 1500).orientacao)
        assertEquals(Orientacao.MAIS_PERTO, mostrar(deitado(f = 0.22f), 2500).orientacao)
    }

    @Test fun `so manda inclinar quando o celular esta inclinado errado`() {
        fun ver(sobraCm: Float, paraCima: Float): Orientacao {
            repeat(50) { agora += 50; o.atualizar(deitado(sobraCm = sobraCm), agora, cameraParaCima = paraCima) }
            return o.atual.orientacao
        }
        // Cabeca cortada.
        assertEquals(Orientacao.SUBIR_CELULAR, ver(0f, 0f))
        assertEquals(Orientacao.SUBIR_CELULAR, ver(0f, 20f))
        assertEquals(Orientacao.INCLINAR_CIMA, ver(0f, -20f))
        // Sobra demais em cima.
        assertEquals(Orientacao.DESCER_CELULAR, ver(28f, 0f))
        assertEquals(Orientacao.DESCER_CELULAR, ver(28f, -20f))
        assertEquals(Orientacao.INCLINAR_BAIXO, ver(28f, 20f))
    }

    @Test fun `sem o rosto tambem manda subir`() {
        val corpo = Corpo(Ponto(0.5f, -0.1f), Ponto(0.3f, 0.1f), Ponto(0.7f, 0.1f))
        fun ver(paraCima: Float): String {
            repeat(40) { agora += 50; o.atualizar(null, agora, cameraParaCima = paraCima, soCorpo = corpo) }
            return o.atual.frase
        }
        assertEquals("Vejo seu corpo, mas sua cabeça está cortada. Vá para trás ou suba o celular.", ver(0f))
        assertTrue(ver(-20f).endsWith("O celular está inclinado para baixo. Incline um pouco para cima."))
    }

    @Test fun `endireitar o celular vem antes e so termina bem reto`() {
        val p = pessoa(x = 0.15f)
        assertEquals(Orientacao.CELULAR_TORTO_DIREITA, mostrar(p, 2000, torto = 6f).orientacao)
        assertEquals(Orientacao.CELULAR_TORTO_DIREITA, mostrar(p, 2000, torto = 3f).orientacao)
        assertEquals(Orientacao.ESQUERDA, mostrar(p, 2500, torto = 0.5f).orientacao)
    }

    @Test fun `avisa celular torto mesmo sem ninguem na imagem`() {
        assertEquals(Orientacao.PROCURANDO, mostrar(null, 1000, torto = -8f).orientacao)
        assertEquals(Orientacao.CELULAR_TORTO_ESQUERDA, mostrar(null, 1500, torto = -8f).orientacao)
        assertEquals(Orientacao.PROCURANDO, mostrar(null, 2500).orientacao)
    }

    /** Pessoa em pe com as bordas do rosto e os ombros coerentes com a posicao. */
    private fun inteira(x: Float = 0.5f, y: Float = 0.38f, t: Float = 0.20f): Pessoa {
        val meiaLargura = t * 0.75f / 0.5625f / 2
        val ombro = t / 0.5625f // uns 20 cm para cada lado
        return pessoa(x, y, t).copy(
            bordas = Bordas(x - meiaLargura, y - t / 2, x + meiaLargura, y + t / 2),
            corpo = Corpo(Ponto(x, y), Ponto(x - ombro, y + t), Ponto(x + ombro, y + t)),
        )
    }

    @Test fun `pessoa inteira centraliza, tambem no mais perto permitido`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira(), 1500).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira(t = 0.27f), 1500).orientacao)
    }

    @Test fun `rosto cortado de lado diz para onde ir`() {
        val r = mostrar(inteira(x = 0.05f), 1500)
        assertEquals(Orientacao.ROSTO_CORTADO_ESQUERDA, r.orientacao)
        assertTrue(r.frase, r.frase.startsWith("Seu rosto está cortado. ") && r.frase.endsWith("para a sua esquerda."))
        assertEquals(Orientacao.ROSTO_CORTADO_DIREITA, mostrar(inteira(x = 0.95f), 2000).orientacao)
    }

    @Test fun `cabeca cortada em cima`() {
        assertEquals("Sua cabeça está cortada em cima. Suba um pouco o celular.",
            mostrar(inteira(y = 0.08f), 1500).frase)
        assertEquals("Sua cabeça está cortada em cima. Vá um pouco para trás.",
            mostrar(inteira(y = 0.2f, t = 0.36f), 2500).frase)
        assertEquals(Orientacao.QUEIXO_CORTADO, mostrar(inteira(y = 0.95f), 2500).orientacao)
    }

    @Test fun `corpo cortado de um lado`() {
        val r = mostrar(inteira(x = 0.22f), 1500)
        assertEquals(Orientacao.CORPO_CORTADO_ESQUERDA, r.orientacao)
        assertTrue(r.frase, r.frase.startsWith("O lado direito do seu corpo está cortado. "))
        assertEquals(Orientacao.CORPO_CORTADO_DIREITA, mostrar(inteira(x = 0.78f), 2000).orientacao)
    }

    @Test fun `ombros cortados com o rosto no meio manda para tras`() {
        assertEquals(Orientacao.OMBROS_CORTADOS, mostrar(inteira(t = 0.33f), 1500).orientacao)
    }

    @Test fun `ve o corpo mas nao o rosto`() {
        fun corpo(x: Float, y: Float) = Corpo(Ponto(x, y), Ponto(x - 0.2f, y + 0.2f), Ponto(x + 0.2f, y + 0.2f))
        fun ver(c: Corpo?, ms: Long): Orientacao {
            val fim = agora + ms
            while (agora < fim) { agora += 50; o.atualizar(null, agora, soCorpo = c) }
            return o.atual.orientacao
        }
        assertEquals(Orientacao.SO_CORPO_CIMA, ver(corpo(0.5f, -0.1f), 1500))
        assertEquals(Orientacao.SO_CORPO_ESQUERDA, ver(corpo(-0.1f, 0.4f), 1500))
        // O corpo tambem saiu: lembra o lado.
        assertEquals(Orientacao.SAIU_VOLTE_ESQUERDA, ver(null, 1500))
        assertEquals(Orientacao.SEM_FRENTE, ver(corpo(0.5f, 0.4f), 1500))
        assertEquals(Orientacao.PROCURANDO, ver(null, 1500))
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira(), 1500).orientacao)
    }

    @Test fun `quem some por cima ouve que saiu por cima`() {
        mostrar(inteira(y = 0.08f), 1000)
        assertEquals(Orientacao.SAIU_POR_CIMA, mostrar(null, 2500).orientacao)
    }

    @Test fun `corpo de lado pede para girar o corpo`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira().copy(corpoVirado = 12f), 2500).orientacao)
        assertEquals(Orientacao.GIRAR_DIREITA, mostrar(inteira().copy(corpoVirado = 40f), 3000).orientacao)
        // Melhorou pouco: continua pedindo. De frente: centraliza.
        assertEquals(Orientacao.GIRAR_DIREITA, mostrar(inteira().copy(corpoVirado = 23f), 3000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira().copy(corpoVirado = 3f), 4000).orientacao)
        assertEquals(Orientacao.GIRAR_ESQUERDA, mostrar(inteira().copy(corpoVirado = -40f), 4000).orientacao)
    }

    @Test fun `rosto virado junto confirma o corpo de lado`() {
        assertEquals(Orientacao.CENTRALIZADO, mostrar(inteira().copy(corpoVirado = 19f, rostoVirado = -15f), 3000).orientacao)
        o.reiniciar()
        assertEquals(Orientacao.GIRAR_DIREITA, mostrar(inteira().copy(corpoVirado = 19f, rostoVirado = 15f), 3000).orientacao)
    }

    @Test fun `quem nao consegue girar grava assim mesmo`() {
        val p = inteira().copy(corpoVirado = 40f)
        assertEquals(Orientacao.GIRAR_DIREITA, mostrar(p, 8000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(p, 8000).orientacao)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(p, 20_000).orientacao)
    }

    @Test fun `de frente e fora do meio e o celular que esta virado`() {
        val r = mostrar(pessoa(x = 0.2f).copy(corpoVirado = 2f), 2500)
        assertEquals(Orientacao.ESQUERDA, r.orientacao)
        assertEquals("O celular está virado. Puxe o lado esquerdo dele um pouquinho para você.", r.frase)
        val d = mostrar(deitado(x = 0.9f).copy(corpoVirado = 2f), 2500)
        assertEquals("O celular está virado. Puxe o lado direito dele dois dedos para você.", d.frase)
        assertEquals(Orientacao.CENTRALIZADO, mostrar(deitado().copy(corpoVirado = 2f), 2500).orientacao)
    }

    @Test fun `fora do meio sem estar de frente, ou longe do celular, anda para o lado`() {
        assertTrue(mostrar(pessoa(x = 0.2f).copy(corpoVirado = 18f), 2500).frase.endsWith("para a sua esquerda."))
        o.reiniciar()
        assertTrue(mostrar(pessoa(x = 0.2f, t = 0.10f).copy(corpoVirado = 2f), 2500).frase.endsWith("para a sua esquerda."))
        o.reiniciar()
        assertTrue(mostrar(pessoa(x = 0.2f), 2500).frase.endsWith("para a sua esquerda."))
    }

    @Test fun `narrador so fala a orientacao que se manteve`() {
        val n = Narrador()
        assertNull(n.proxima(Orientacao.DIREITA, false, 10_000))
        assertNull(n.proxima(Orientacao.DIREITA, false, 10_700))
        assertEquals(Orientacao.DIREITA, n.proxima(Orientacao.DIREITA, false, 10_800))
    }

    @Test fun `narrador nao fala a orientacao que fica trocando`() {
        val n = Narrador()
        for (i in 0 until 20) {
            val qual = if (i % 2 == 0) Orientacao.DIREITA else Orientacao.MAIS_PERTO
            assertNull(n.proxima(qual, false, 10_000 + i * 500L))
        }
    }

    @Test fun `narrador deixa um silencio depois de cada frase, mesmo quando a orientacao muda`() {
        val n = Narrador()
        n.proxima(Orientacao.DIREITA, false, 10_000)
        assertEquals(Orientacao.DIREITA, n.proxima(Orientacao.DIREITA, false, 11_000))
        // A voz fala ate 12_500, e a pessoa ja mudou de lugar.
        assertNull(n.proxima(Orientacao.ESQUERDA, true, 11_500))
        assertNull(n.proxima(Orientacao.ESQUERDA, true, 12_500))
        assertNull(n.proxima(Orientacao.ESQUERDA, false, 13_000))
        assertNull(n.proxima(Orientacao.ESQUERDA, false, 14_200))
        assertEquals(Orientacao.ESQUERDA, n.proxima(Orientacao.ESQUERDA, false, 14_300))
    }

    @Test fun `narrador repete a mesma orientacao com uma pausa maior`() {
        val n = Narrador()
        n.proxima(Orientacao.ESQUERDA, false, 10_000)
        assertEquals(Orientacao.ESQUERDA, n.proxima(Orientacao.ESQUERDA, false, 11_000))
        assertNull(n.proxima(Orientacao.ESQUERDA, true, 12_000))
        assertNull(n.proxima(Orientacao.ESQUERDA, false, 15_900))
        assertEquals(Orientacao.ESQUERDA, n.proxima(Orientacao.ESQUERDA, false, 16_000))
    }

    @Test fun `narrador diz centralizado logo, sem esperar o silencio`() {
        val n = Narrador()
        n.proxima(Orientacao.DIREITA, false, 10_000)
        assertEquals(Orientacao.DIREITA, n.proxima(Orientacao.DIREITA, false, 11_000))
        assertNull(n.proxima(Orientacao.DIREITA, true, 12_000))
        // A voz acabou de calar e a pessoa chegou ao lugar.
        assertNull(n.proxima(Orientacao.CENTRALIZADO, false, 12_100))
        assertEquals(Orientacao.CENTRALIZADO, n.proxima(Orientacao.CENTRALIZADO, false, 12_400))
    }

    @Test fun `chegar ao lugar corta a orientacao antiga, mas nao corta um aviso`() {
        val n = Narrador()
        n.proxima(Orientacao.DIREITA, false, 10_000)
        assertEquals(Orientacao.DIREITA, n.proxima(Orientacao.DIREITA, false, 11_000))
        assertNull(n.proxima(Orientacao.CENTRALIZADO, true, 11_500, podeCortar = true))
        assertEquals(Orientacao.CENTRALIZADO, n.proxima(Orientacao.CENTRALIZADO, true, 11_800, podeCortar = true))

        val aviso = Narrador()
        aviso.proxima(Orientacao.CENTRALIZADO, true, 10_000)
        assertNull(aviso.proxima(Orientacao.CENTRALIZADO, true, 11_000))
        assertEquals(Orientacao.CENTRALIZADO, aviso.proxima(Orientacao.CENTRALIZADO, false, 11_100))
    }

    @Test fun `narrador diz centralizado uma vez so`() {
        val n = Narrador()
        n.proxima(Orientacao.CENTRALIZADO, false, 10_000)
        assertEquals(Orientacao.CENTRALIZADO, n.proxima(Orientacao.CENTRALIZADO, false, 11_000))
        assertNull(n.proxima(Orientacao.CENTRALIZADO, false, 60_000))
    }
}