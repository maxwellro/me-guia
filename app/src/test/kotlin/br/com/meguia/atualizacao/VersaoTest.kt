package br.com.meguia.atualizacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersaoTest {
    @Test fun `le a versao no endereco que o GitHub devolve`() {
        assertEquals("0.26", Versao.doEndereco("https://github.com/maxwellro/me-guia/releases/tag/v0.26"))
        assertEquals("1.2.3", Versao.doEndereco("https://github.com/x/y/releases/tag/1.2.3/"))
    }

    @Test fun `sem lancamento ou com endereco estranho nao ha versao`() {
        assertNull(Versao.doEndereco(null))
        assertNull(Versao.doEndereco("https://github.com/maxwellro/me-guia/releases"))
        assertNull(Versao.doEndereco("https://github.com/maxwellro/me-guia/releases/tag/teste"))
        assertNull(Versao.doEndereco("https://github.com/x/y/releases/tag/v0.26/outro"))
        assertNull(Versao.doEndereco("https://github.com/login?return_to=/releases/tag/v9.9"))
        assertNull(Versao.doEndereco("https://github.com/x/y#/releases/tag/v9.9"))
    }

    @Test fun `o segundo caminho le a versao na lista de lancamentos`() {
        assertEquals(
            "https://api.github.com/repos/maxwellro/me-guia/releases/latest",
            Versao.consulta("https://github.com/maxwellro/me-guia/releases"),
        )
        assertEquals("0.31", Versao.daResposta("""{"url":"x","tag_name":"v0.31","name":"Me Guia 0.31"}"""))
        assertEquals("1.2", Versao.daResposta("{\n  \"tag_name\": \"1.2\"\n}"))
        assertNull(Versao.daResposta("""{"message":"API rate limit exceeded"}"""))
        assertNull(Versao.daResposta("""{"tag_name":"teste"}"""))
        assertNull(Versao.daResposta(null))
    }

    @Test fun `compara pelos numeros e nao pelas letras`() {
        assertTrue(Versao.maisNova("0.26", "0.25"))
        assertTrue(Versao.maisNova("0.100", "0.26"))
        assertTrue(Versao.maisNova("1.0", "0.99"))
        assertTrue(Versao.maisNova("0.26.1", "0.26"))
        assertFalse(Versao.maisNova("0.9", "0.25"))
    }

    @Test fun `a mesma versao ou uma mais antiga nao e novidade`() {
        assertFalse(Versao.maisNova("0.26", "0.26"))
        assertFalse(Versao.maisNova("0.26.0", "0.26"))
        assertFalse(Versao.maisNova("0.25", "0.26"))
    }

    @Test fun `numero que nao da para entender nao atualiza`() {
        assertFalse(Versao.maisNova("", "0.26"))
        assertFalse(Versao.maisNova("nova", "0.26"))
        assertFalse(Versao.maisNova("0.27", "debug"))
        assertFalse(Versao.maisNova("99999999999999999999", "0.26"))
    }

    @Test fun `o arquivo vem do lancamento daquela versao`() {
        assertEquals(
            "https://github.com/maxwellro/me-guia/releases/download/v0.26/MeGuia.apk",
            Versao.arquivo("https://github.com/maxwellro/me-guia/releases/", "0.26"),
        )
    }

    @Test fun `pergunta uma vez por dia para cada versao`() {
        val guardado = Versao.marca("0.26", 20_000)
        assertTrue(Versao.jaOfereceu(guardado, "0.26", 20_000))
        assertFalse(Versao.jaOfereceu(guardado, "0.26", 20_001))
        assertFalse(Versao.jaOfereceu(guardado, "0.27", 20_000))
        assertFalse(Versao.jaOfereceu(null, "0.26", 20_000))
    }
}
