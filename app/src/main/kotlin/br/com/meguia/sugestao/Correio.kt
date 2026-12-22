package br.com.meguia.sugestao

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Manda a sugestao direto para a planilha da equipe. Nao usar na thread principal. */
class Correio(private val endereco: String) {

    /** Devolve verdadeiro so quando a planilha confirma que guardou. */
    fun mandar(campos: Map<String, String>): Boolean {
        val corpo = campos.entries.joinToString("&") { (nome, valor) -> "$nome=${URLEncoder.encode(valor, "UTF-8")}" }
            .toByteArray()
        val ligacao = URL(endereco).openConnection() as HttpURLConnection
        return try {
            ligacao.requestMethod = "POST"
            ligacao.connectTimeout = 15_000
            // O Google guarda o audio antes de responder.
            ligacao.readTimeout = 60_000
            ligacao.doOutput = true
            // O Google responde apontando para outro endereco, que se le com GET.
            ligacao.instanceFollowRedirects = true
            ligacao.setFixedLengthStreamingMode(corpo.size)
            ligacao.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            ligacao.outputStream.use { it.write(corpo) }
            var resposta = ligacao
            if (resposta.responseCode in 300..399) {
                val destino = URL(URL(endereco), resposta.getHeaderField("Location") ?: return false)
                resposta = destino.openConnection() as HttpURLConnection
                resposta.connectTimeout = 15_000
                resposta.readTimeout = 30_000
            }
            resposta.responseCode == 200 &&
                resposta.inputStream.bufferedReader().use { it.readText() }.replace(" ", "").contains("\"ok\":true")
        } finally {
            ligacao.disconnect()
        }
    }
}