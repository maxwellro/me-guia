package br.com.meguia.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComandoTest {
    private fun confere(esperado: Comando, vararg frases: String) =
        frases.forEach { assertEquals(it, esperado, Comando.achar(it)) }

    @Test fun `entende gravar`() = confere(
        Comando.GRAVAR,
        "pode gravar", "Pode gravar.", "ok então pode gravar agora", "gravar", "grava", "gravar agora",
        "inicie gravação", "inicia a gravação", "iniciar gravação", "começar a gravar", "comece a gravar",
        "gravar vídeo", "grava um vídeo", "pode filmar", "vamos gravar", "ligar a gravação",
        "pode iniciar a gravação", "iniciar a gravação", "pode começar a gravar",
    )

    @Test fun `entende sim e nao`() {
        for (frase in listOf("sim", "Sim.", "sim, quero", "quero", "claro que sim", "pode colocar"))
            assertEquals(frase, Comando.SIM, Comando.resposta(frase))
        for (frase in listOf("não", "Não quero", "não, obrigado", "sem trilha", "hoje não"))
            assertEquals(frase, Comando.NAO, Comando.resposta(frase))
        for (frase in listOf("", "o que", "assim", "sinal")) assertEquals(frase, null, Comando.resposta(frase))
    }

    @Test fun `o leitor de tela lendo um botao nao vira comando`() {
        for (lido in listOf("Foto agora", "Modo: foto", "Tirar foto", null)) {
            assertEquals("$lido", true, Comando.eco(Comando.FOTO, lido, 3000))
        }
        assertEquals(true, Comando.eco(Comando.SIM, "Está escuro. Ligar o flash?", 3000))
        // Passou o tempo, ou o item lido nao tem nada a ver: foi a pessoa.
        assertEquals(false, Comando.eco(Comando.FOTO, "Tirar foto", 7000))
        assertEquals(false, Comando.eco(Comando.FOTO, "Pausar orientação", 3000))
    }

    @Test fun `os nomes dos botoes de foto e de video nao sao comandos`() {
        assertNull(Comando.achar("Foto agora, botão"))
        assertNull(Comando.achar("Vídeo agora, botão, toque duas vezes para ativar"))
    }

    @Test fun `o ouvido fecha quando o programa diz palavra de comando`() {
        for (frase in listOf("Foto salva.", "Modo foto.", "Vídeo salvo.", "Flash ligado.")) {
            assertEquals(frase, true, Comando.podeConfundir(frase))
        }
        assertEquals(false, Comando.podeConfundir("Um pouco para a direita."))
    }

    @Test fun `entende a caixa de sugestao`() {
        confere(Comando.SUGESTAO, "caixa de sugestão", "abre a caixa de sugestões", "Sugestão", "mandar uma sugestão")
        assertNull(Comando.achar("essa sugestão ficou boa"))
    }

    @Test fun `entende a resposta sobre o video original`() {
        for (frase in listOf("sim", "pode guardar", "guarda", "quero guardar os dois", "salva também")) {
            assertEquals(frase, Comando.SIM, Comando.resposta(frase))
        }
        for (frase in listOf("não", "não precisa", "pode apagar", "apaga", "não quero guardar", "não precisa salvar")) {
            assertEquals(frase, Comando.NAO, Comando.resposta(frase))
        }
        assertNull(Comando.resposta("o vídeo original"))
    }

    @Test fun `entende o pedido de doacao`() {
        confere(Comando.DOACAO, "quero doar", "como doar", "fazer uma doação", "doação", "qual é a chave pix")
        assertNull(Comando.achar("não quero doar"))
        assertEquals(true, Comando.podeConfundir("Toque em Doação, ou diga: quero doar."))
    }

    @Test fun `entende selfie ou tripe`() {
        for (frase in listOf("selfie", "Selfie.", "na mão", "vou usar na mão", "pau de selfie", "com o braço")) {
            assertEquals(frase, Comando.SELFIE, Comando.uso(frase))
        }
        for (frase in listOf("tripé", "Tripé.", "no tripé", "vou usar o tripé", "tri pé", "no suporte")) {
            assertEquals(frase, Comando.TRIPE, Comando.uso(frase))
        }
        assertNull(Comando.uso("selfie ou tripé"))
        assertNull(Comando.uso("não sei"))
        confere(Comando.SELFIE, "modo selfie", "usar na mão", "quero o modo selfie")
        confere(Comando.TRIPE, "modo tripé", "usar o tripé", "tripé")
        // "Selfie" sozinho continua sendo o pedido de foto.
        confere(Comando.FOTO, "selfie", "tirar uma selfie")
        assertEquals(true, Comando.podeConfundir("Selfie ou tripé?"))
        assertEquals(true, Comando.podeConfundir("Tripé."))
    }

    @Test fun `entende o pedido de foto de rosto e de corpo inteiro`() {
        confere(Comando.FOTO_ROSTO, "tirar foto do rosto", "foto de rosto", "quero uma foto só do rosto", "foto do meu rosto")
        confere(Comando.FOTO_CORPO, "tirar foto de corpo inteiro", "foto do corpo inteiro", "foto de corpo todo")
        confere(Comando.FOTO_MEIO, "tirar foto de meio corpo", "foto de busto")
        confere(Comando.FOTO, "tirar foto", "tira uma foto")
        // A voz do programa fala de rosto o tempo todo: isso nao pode virar comando nem fechar o ouvido.
        assertNull(Comando.achar("Não estou vendo seu rosto."))
        assertNull(Comando.achar("seu rosto está cortado"))
        assertEquals(false, Comando.podeConfundir("Seu rosto está cortado."))
        assertEquals(true, Comando.podeConfundir("Enquadramento de corpo inteiro."))
    }

    @Test fun `entende o pedido de atualizacao`() {
        confere(
            Comando.VERSAO, "procurar atualização", "Procura atualização.", "qual é a versão", "qual a versão do aplicativo",
            "atualizar o aplicativo", "pode verificar a atualização", "atualizar", "versão",
        )
        assertNull(Comando.achar("não quero atualizar o aplicativo"))
        assertNull(Comando.achar("essa versão ficou boa"))
        assertEquals(Comando.SIM, Comando.resposta("atualizar"))
        assertEquals(Comando.NAO, Comando.resposta("não atualiza"))
        assertEquals(true, Comando.podeConfundir("Para atualizar depois, toque no botão Atualizar."))
        assertEquals(true, Comando.podeConfundir("Você está na versão 0.31. Procurando atualização."))
    }

    @Test fun `entende o flash`() {
        confere(Comando.LIGAR_FLASH, "ligar o flash", "Liga o flash.", "pode ligar o flash", "acende a luz", "flash")
        confere(Comando.DESLIGAR_FLASH, "desligar o flash", "desliga o flash", "apaga a luz", "pode desligar o flash")
        assertNull(Comando.achar("não liga o flash"))
        assertEquals(Comando.SIM, Comando.resposta("pode ligar"))
        assertEquals(Comando.SIM, Comando.resposta("liga o flash"))
        assertEquals(Comando.NAO, Comando.resposta("não liga"))
        assertEquals(Comando.NAO, Comando.resposta("desliga o flash"))
    }

    @Test fun `entende foto`() = confere(
        Comando.FOTO,
        "tirar foto", "Tira uma foto", "pode tirar a foto", "bate foto", "bate uma foto", "faz uma foto",
        "pode fotografar", "foto", "tira uma selfie", "tira outra foto",
    )

    @Test fun `entende comecar no modo atual`() = confere(
        Comando.COMECAR, "pode começar", "inicia", "iniciar", "começa agora", "vamos começar",
    )

    @Test fun `palavra solta espera a pessoa terminar`() {
        assertNull(Comando.achar("grava", terminou = false))
        assertEquals(Comando.GRAVAR, Comando.achar("pode gravar", terminou = false))
    }

    @Test fun `ignora negacao e conversa`() {
        for (frase in listOf("", "não pode gravar", "ainda não grava", "a foto ficou boa",
            "eu gravei ontem", "a gravação ficou boa")) {
            assertNull(frase, Comando.achar(frase))
        }
    }

    @Test fun `frases do proprio programa nao viram comando`() {
        for (frase in listOf("Foto salva.", "Vou gravar.", "Vou fotografar.", "Vídeo salvo, com 10 segundos.",
            "Uns 20 centímetros para a sua direita.", "Modo foto.", "Modo vídeo.", "Celular deitado.",
            "Flash ligado.", "Flash desligado.", "O flash já está ligado.")) {
            assertNull(frase, Comando.achar(frase))
        }
    }
}
