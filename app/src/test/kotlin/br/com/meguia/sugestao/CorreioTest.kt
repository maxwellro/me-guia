package br.com.meguia.sugestao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

/** Imita o Google: recebe o envio, aponta para outro endereco e la entrega a resposta. */
class CorreioTest {
    private val pedidos = mutableListOf<String>()

    private fun servidor(resposta: String, usar: (String) -> Unit) = ServerSocket(0).use { porta ->
        val base = "http://127.0.0.1:${porta.localPort}"
        thread(isDaemon = true) {
            runCatching {
                while (true) porta.accept().use { atender(it, base, resposta) }
            }
        }
        usar("$base/exec")
    }

    private fun atender(cliente: Socket, base: String, resposta: String) {
        val entrada = cliente.getInputStream().bufferedReader()
        val linhas = generateSequence { entrada.readLine() }.takeWhile { it.isNotEmpty() }.toList()
        val tamanho = linhas.firstOrNull { it.startsWith("Content-Length", true) }?.substringAfter(":")?.trim()?.toInt() ?: 0
        val corpo = CharArray(tamanho)
        var lidas = 0
        while (lidas < tamanho) lidas += entrada.read(corpo, lidas, tamanho - lidas)
        pedidos += "${linhas[0]}\n${String(corpo)}"
        val texto = if (linhas[0].startsWith("POST")) {
            "HTTP/1.1 302 Found\r\nLocation: $base/eco\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        } else {
            "HTTP/1.1 200 OK\r\nContent-Length: ${resposta.length}\r\nConnection: close\r\n\r\n$resposta"
        }
        cliente.getOutputStream().apply { write(texto.toByteArray()); flush() }
    }

    @Test fun `manda tudo e entende a confirmacao`() = servidor("""{"ok":true,"motivo":"guardado"}""") { endereco ->
        val audio = "ab+/=".repeat(200_000)
        assertTrue(Correio(endereco).mandar(mapOf("app" to "meguia", "audio" to audio, "celular" to "Galaxy S25 & FE")))
        assertTrue(pedidos[0].startsWith("POST /exec"))
        val campos = pedidos[0].substringAfter("\n").split("&").associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        assertEquals(audio, campos["audio"])
        assertEquals("Galaxy S25 & FE", campos["celular"])
        assertTrue(pedidos[1].startsWith("GET /eco"))
    }

    @Test fun `recusa e pagina de erro nao contam como enviado`() {
        servidor("""{"ok":false,"motivo":"cheio"}""") { assertEquals(false, Correio(it).mandar(mapOf("app" to "meguia"))) }
        servidor("<html>Entre na sua conta</html>") { assertEquals(false, Correio(it).mandar(mapOf("app" to "meguia"))) }
    }
}