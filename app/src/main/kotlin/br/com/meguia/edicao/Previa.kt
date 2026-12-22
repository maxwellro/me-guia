package br.com.meguia.edicao

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log

/** Toca a musica para a pessoa conhecer antes de escolher. Usar na thread principal. */
class Previa(
    private val contexto: Context,
    private val aoMudar: (tocando: Boolean) -> Unit,
    private val aoFalhar: () -> Unit,
) {
    private var tocador: MediaPlayer? = null
    private var preparado = false
    private var volume = 1f

    /** O que a pessoa pediu; a musica pode ainda estar abrindo. */
    var tocando = false
        private set

    /** De 0 a 100. */
    val porcento: Int
        get() {
            val t = tocador?.takeIf { preparado } ?: return 0
            return if (t.duration > 0) (t.currentPosition * 100L / t.duration).toInt() else 0
        }

    fun abrir(musica: Uri) {
        fechar()
        val novo = MediaPlayer()
        tocador = novo
        novo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        novo.setOnPreparedListener {
            preparado = true
            it.setVolume(volume, volume)
            if (tocando) it.start()
        }
        novo.setOnCompletionListener { mudar(false) }
        novo.setOnErrorListener { _, erro, extra ->
            Log.w("MeGuia", "Previa falhou: $erro $extra")
            falhar()
            true
        }
        try {
            novo.setDataSource(contexto, musica)
            novo.prepareAsync()
            mudar(true)
        } catch (erro: Exception) {
            Log.w("MeGuia", "Previa nao abriu", erro)
            falhar()
        }
    }

    fun tocarOuPausar() = if (tocando) pausar() else tocar()

    private fun tocar() {
        val t = tocador ?: return
        if (preparado) t.start()
        mudar(true)
    }

    fun pausar() {
        if (!tocando) return
        if (preparado) tocador?.pause()
        mudar(false)
    }

    fun avancar(segundos: Int) {
        val t = tocador?.takeIf { preparado } ?: return
        // Perto do fim volta para o comeco, em vez de acabar de repente.
        val novo = t.currentPosition + segundos * 1000
        t.seekTo(if (novo < t.duration - 2000) novo else 0)
    }

    /** Musica baixinha enquanto alguem fala. */
    fun baixar(sim: Boolean) {
        val novo = if (sim) 0.15f else 1f
        if (novo == volume) return
        volume = novo
        if (preparado) tocador?.setVolume(novo, novo)
    }

    fun fechar() {
        tocador?.release()
        tocador = null
        preparado = false
        tocando = false
    }

    private fun falhar() {
        fechar()
        aoMudar(false)
        aoFalhar()
    }

    private fun mudar(novo: Boolean) {
        tocando = novo
        aoMudar(novo)
    }
}