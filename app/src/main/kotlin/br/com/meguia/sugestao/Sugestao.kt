package br.com.meguia.sugestao

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import br.com.meguia.BuildConfig
import java.util.UUID

/** Entrega o texto da sugestao, so quando a pessoa toca em Enviar. */
class Sugestao(private val contexto: Context) {
    private var ultima: Pair<String, String>? = null
    private val celular = "${Build.MANUFACTURER} ${Build.MODEL}"

    /** [aoTerminar] roda na thread principal e diz se a planilha guardou. */
    fun mandarDireto(texto: String, aoTerminar: (Boolean) -> Unit) {
        // Se a internet falhar e a pessoa tentar de novo, a planilha reconhece que e a mesma.
        val id = ultima?.takeIf { it.first == texto }?.second ?: UUID.randomUUID().toString()
        ultima = texto to id
        Thread {
            val foi = try {
                Correio(BuildConfig.CAIXA_DE_SUGESTAO).mandar(
                    mapOf(
                        "app" to "meguia",
                        "id" to id,
                        "texto" to texto,
                        "versao" to BuildConfig.VERSION_NAME,
                        "celular" to celular,
                        "android" to Build.VERSION.RELEASE,
                    )
                )
            } catch (erro: Exception) {
                Log.w("MeGuia", "A sugestao nao foi", erro)
                false
            }
            Handler(Looper.getMainLooper()).post { aoTerminar(foi) }
        }.start()
    }

    /** Enquanto a planilha nao tem endereco: abre o WhatsApp, ou a lista de programas do Android. */
    fun abrirWhatsApp(texto: String): Boolean {
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Sugestão do Me Guia ${BuildConfig.VERSION_NAME}, $celular:\n$texto")
        val jeitos = listOf("com.whatsapp", "com.whatsapp.w4b").map { Intent(envio).setPackage(it) } +
            Intent.createChooser(envio, null)
        return jeitos.any {
            try {
                contexto.startActivity(it)
                true
            } catch (erro: ActivityNotFoundException) {
                false
            }
        }
    }

    companion object {
        val vaiDireto = BuildConfig.CAIXA_DE_SUGESTAO.isNotEmpty()
    }
}