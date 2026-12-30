package br.com.meguia.edicao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PastasTest {

    @Test fun `junta as musicas por pasta, em ordem de nome`() {
        val pastas = Pastas.agrupar(listOf("Music/Sertanejo/", "Music/Louvores/", "Music/Sertanejo/", "Download/", "Music/"))
        assertEquals(listOf("Download", "Louvores", "Music", "Sertanejo"), pastas.map { it.nome })
        assertEquals(listOf(1, 1, 1, 2), pastas.map { it.quantas })
        assertEquals("Sertanejo, 2 músicas", pastas.last().linha)
        assertEquals("Download, 1 música", pastas.first().linha)
    }

    @Test fun `a pasta da ultima trilha usada vem na frente`() {
        val pastas = Pastas.agrupar(listOf("Music/Abc/", "Music/Louvores/", "Music/Zeca/"), primeiro = "Music/Zeca/")
        assertEquals(listOf("Zeca", "Abc", "Louvores"), pastas.map { it.nome })
    }

    @Test fun `pastas com o mesmo nome dizem onde estao`() {
        val pastas = Pastas.agrupar(listOf("Music/Rock/", "Download/Rock/", "Music/Louvores/"))
        assertEquals(listOf("Louvores", "Rock, em Download", "Rock, em Music"), pastas.map { it.nome })
    }

    @Test fun `musica solta na memoria tambem tem pasta`() {
        val pastas = Pastas.agrupar(listOf("", "Music/"))
        assertEquals(listOf("Memória do celular", "Music"), pastas.map { it.nome })
    }

    @Test fun `sabe quais musicas sao de cada pasta`() {
        val rock = Pastas.agrupar(listOf("Music/Rock/", "Music/Rock/Antigas/")).first { it.caminho == "Music/Rock" }
        assertTrue(Pastas.daPasta("Music/Rock/", rock))
        assertFalse(Pastas.daPasta("Music/Rock/Antigas/", rock))
        assertEquals(1, rock.quantas)
    }
}
