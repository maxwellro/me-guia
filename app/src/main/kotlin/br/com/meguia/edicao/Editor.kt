package br.com.meguia.edicao

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** [cortouMs] e quanto saiu do final. [novo] e falso quando nao havia nada para mudar. [arquivo] e o video pronto. */
data class VideoEditado(
    val novo: Boolean,
    val segundos: Long,
    val cortouMs: Long,
    val mudo: Boolean = false,
    val arquivo: Uri? = null,
)

/**
 * Corta o final e coloca a trilha. A imagem e copiada como esta, sem gravar de
 * novo, entao nao perde qualidade. O resultado e outro arquivo: aqui o original nao e tocado.
 * Demora: chamar fora da thread principal.
 */
class Editor(private val contexto: Context) {

    /** [aoAndar] recebe de 0 a 100, na mesma thread de quem chamou. */
    fun editar(video: Uri, musica: Uri?, saiuHaMs: Long?, aoAndar: (Int) -> Unit): VideoEditado {
        val duracaoMs = duracao(video)
        // Ouvir o video, ouvir a trilha e montar: cada parte ocupa um pedaco da porcentagem.
        val fimDaMedida = if (musica == null) 80 else 30
        val comecoDaMontagem = if (musica == null) 80 else 40
        val niveis = medir(video, Long.MAX_VALUE) { aoAndar(parte(it, duracaoMs, 0, fimDaMedida)) }
        val mudo = niveis != null && Som.mudo(niveis)
        val novoFimMs = if (niveis == null) null else Som.novoFim(niveis, duracaoMs, saiuHaMs)
        val fimMs = novoFimMs ?: duracaoMs
        Log.i("MeGuia", "Edicao: duracao=$duracaoMs fim=$fimMs saiuHa=$saiuHaMs trilha=${musica != null}")
        // Para conferir o corte: forca do som nos ultimos 6 segundos, em milesimos.
        Log.i("MeGuia", "Final do som: " + niveis?.takeLast(120)?.joinToString(" ") { (it * 1000).toInt().toString() })
        if (musica == null && novoFimMs == null) return VideoEditado(false, duracaoMs / 1000, 0, mudo)

        val ganho = if (musica == null) 0f else {
            val voz = niveis?.let(Som::nivelDaFala)
            val trilha = Som.nivelDaMusica(medir(musica, 45_000) { aoAndar(parte(it, 45_000, fimDaMedida, comecoDaMontagem)) } ?: throw IOException("Trilha sem som"))
            Som.ganho(voz, trilha).also { Log.i("MeGuia", "Som: voz=$voz trilha=$trilha ganho=$it") }
        }

        val galeria = contexto.contentResolver
        val destino = galeria.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${nome(video)}_pronto")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Me Guia")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }) ?: throw IOException("A galeria nao aceitou o video")
        try {
            galeria.openFileDescriptor(destino, "rw")!!.use { saida ->
                val montou = { us: Long -> aoAndar(parte(us / 1000, fimMs, comecoDaMontagem, 100)) }
                val montador = MediaMuxer(saida.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                try {
                    if (musica == null) copiar(video, montador, fimMs * 1000, montou)
                    else misturar(video, musica, ganho, montador, fimMs * 1000, temVoz = niveis != null, montou)
                    montador.stop()
                } finally {
                    montador.release()
                }
            }
            galeria.update(destino, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (erro: Throwable) {
            // So apaga o arquivo incompleto que acabou de criar.
            galeria.delete(destino, null, null)
            throw erro
        }
        return VideoEditado(true, fimMs / 1000, duracaoMs - fimMs, mudo, destino)
    }

    /** Para antes de apagar o original: o video pronto abre, tem imagem e tem a duracao que deveria. */
    fun inteiro(pronto: Uri, segundos: Long): Boolean = try {
        val colunas = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.IS_PENDING)
        val achado = contexto.contentResolver.query(pronto, colunas, null, null, null)?.use {
            if (it.moveToFirst()) it.getLong(0) to (it.getInt(1) != 0) else null
        }
        val tem = if (achado == null) -1 else duracao(pronto) / 1000
        Log.i("MeGuia", "Conferencia do video pronto: $achado, $tem s de $segundos s")
        achado != null && Conferencia.inteiro(achado.first, achado.second, tem, segundos)
    } catch (erro: Exception) {
        Log.e("MeGuia", "Nao deu para conferir o video pronto", erro)
        false
    }

    /** Leva [feito] de [total] para a faixa de [de] ate [ate] por cento. */
    private fun parte(feito: Long, total: Long, de: Int, ate: Int): Int =
        de + ((ate - de) * feito.coerceIn(0, total.coerceAtLeast(1)) / total.coerceAtLeast(1)).toInt()

    private fun duracao(video: Uri): Long = abrir(video).let { arquivo ->
        try {
            val faixa = arquivo.faixa("video/") ?: throw IOException("Sem imagem em $video")
            arquivo.getTrackFormat(faixa).getLong(MediaFormat.KEY_DURATION) / 1000
        } finally {
            arquivo.release()
        }
    }

    private fun abrir(uri: Uri) = MediaExtractor().apply { setDataSource(contexto, uri, null) }

    private fun nome(video: Uri): String {
        contexto.contentResolver.query(video, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0).substringBeforeLast('.')
        }
        return "MeGuia"
    }

    /** Forca do som ao longo do tempo, ou nulo se nao houver som. */
    private fun medir(uri: Uri, ateMs: Long, aoAndar: (ms: Long) -> Unit): FloatArray? {
        val arquivo = abrir(uri)
        val temSom = try { arquivo.faixa("audio/") != null } finally { arquivo.release() }
        if (!temSom) return null
        return LeitorDeSom(contexto, uri).use { som ->
            val medidor = Medidor()
            while (medidor.milissegundos < ateMs) {
                val bloco = som.ler() ?: break
                medidor.somar(bloco, som.taxa, som.canais)
                aoAndar(medidor.milissegundos)
            }
            medidor.resultado()
        }
    }

    /** Uma faixa que passa para o video novo sem mudar nada. */
    private inner class Copia(uri: Uri, tipo: String, private val fimUs: Long) {
        private val arquivo = abrir(uri)
        val formato: MediaFormat
        private val info = MediaCodec.BufferInfo()
        private val dados: ByteBuffer
        var saida = -1

        init {
            val faixa = arquivo.faixa(tipo) ?: throw IOException("Sem $tipo em $uri")
            arquivo.selectTrack(faixa)
            formato = arquivo.getTrackFormat(faixa)
            val maior = if (formato.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) formato.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            dados = ByteBuffer.allocateDirect(maxOf(maior, 8 shl 20))
        }

        /** Tempo do proximo pedaco; o maior numero possivel quando acabou. */
        val proximoUs get() = arquivo.sampleTime.let { if (it < 0 || it >= fimUs) Long.MAX_VALUE else it }

        fun passar(montador: MediaMuxer) {
            val tamanho = arquivo.readSampleData(dados, 0)
            val chave = arquivo.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
            info.set(0, tamanho, arquivo.sampleTime, if (chave) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
            montador.writeSampleData(saida, dados, info)
            arquivo.advance()
        }

        fun fechar() = arquivo.release()
    }

    private fun MediaMuxer.entrar(imagem: Copia) {
        if (imagem.formato.containsKey(MediaFormat.KEY_ROTATION)) {
            setOrientationHint(imagem.formato.getInteger(MediaFormat.KEY_ROTATION))
        }
        imagem.saida = addTrack(imagem.formato)
    }

    private fun copiar(video: Uri, montador: MediaMuxer, fimUs: Long, aoAndar: (us: Long) -> Unit) {
        val imagem = Copia(video, "video/", fimUs)
        val som = Copia(video, "audio/", fimUs)
        try {
            montador.entrar(imagem)
            som.saida = montador.addTrack(som.formato)
            montador.start()
            while (true) {
                val proxima = if (imagem.proximoUs <= som.proximoUs) imagem else som
                if (proxima.proximoUs == Long.MAX_VALUE) break
                aoAndar(proxima.proximoUs)
                proxima.passar(montador)
            }
        } finally {
            imagem.fechar()
            som.fechar()
        }
    }

    private fun misturar(
        video: Uri, musica: Uri, ganho: Float, montador: MediaMuxer, fimUs: Long, temVoz: Boolean,
        aoAndar: (us: Long) -> Unit,
    ) {
        val imagem = Copia(video, "video/", fimUs)
        var voz: LeitorDeSom? = null
        var som: LeitorDeSom? = null
        var codificador: MediaCodec? = null
        try {
            if (temVoz) voz = LeitorDeSom(contexto, video)
            som = LeitorDeSom(contexto, musica)
            var blocoDaVoz = voz?.ler()
            var posicao = 0
            val taxa = voz?.taxa ?: 48_000
            val canaisDaVoz = voz?.canais ?: 1
            val inicioUs = voz?.inicioUs ?: 0
            val trilha = Trilha(som::ler, som::reiniciar, som::taxa, som::canais, taxa)

            val formato = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, taxa, 2).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                // Acima dos 256 mil que a camera do A54 usa: juntar a trilha nao pode piorar a voz.
                setInteger(MediaFormat.KEY_BIT_RATE, 320_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            codificador = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codificador.configure(formato, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codificador.start()

            val totalDeQuadros = (fimUs - inicioUs).coerceAtLeast(0) * taxa / 1_000_000
            var quadros = 0L
            val instante = FloatArray(2)
            val info = MediaCodec.BufferInfo()
            var faixaDoSom = -1
            var fimDaEntrada = false
            while (true) {
                var entregou = false
                if (!fimDaEntrada) {
                    val i = codificador.dequeueInputBuffer(0)
                    if (i >= 0) {
                        entregou = true
                        val entrada = codificador.getInputBuffer(i)!!.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val quandoUs = inicioUs + quadros * 1_000_000 / taxa
                        val cabem = minOf((entrada.remaining() / 2).toLong(), totalDeQuadros - quadros).toInt()
                        repeat(cabem) {
                            var esquerda = 0f
                            var direita = 0f
                            var bloco = blocoDaVoz
                            if (bloco != null && posicao + canaisDaVoz > bloco.size) {
                                bloco = voz?.ler()
                                blocoDaVoz = bloco
                                posicao = 0
                            }
                            if (bloco != null) {
                                esquerda = bloco[posicao].toFloat()
                                direita = bloco[posicao + if (canaisDaVoz > 1) 1 else 0].toFloat()
                                posicao += canaisDaVoz
                            }
                            trilha.proximo(instante)
                            val g = ganho * entradaESaida(quadros * 1000 / taxa, totalDeQuadros * 1000 / taxa)
                            entrada.put((esquerda + instante[0] * g).toInt().coerceIn(-32768, 32767).toShort())
                            entrada.put((direita + instante[1] * g).toInt().coerceIn(-32768, 32767).toShort())
                            quadros++
                        }
                        fimDaEntrada = cabem == 0
                        codificador.queueInputBuffer(
                            i, 0, cabem * 4, quandoUs, if (fimDaEntrada) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                        )
                    }
                }
                val o = codificador.dequeueOutputBuffer(info, if (entregou) 0 else ESPERA_US)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    montador.entrar(imagem)
                    faixaDoSom = montador.addTrack(codificador.outputFormat)
                    montador.start()
                } else if (o >= 0) {
                    val configuracao = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (info.size > 0 && !configuracao) {
                        while (imagem.proximoUs <= info.presentationTimeUs) imagem.passar(montador)
                        montador.writeSampleData(faixaDoSom, codificador.getOutputBuffer(o)!!, info)
                        aoAndar(info.presentationTimeUs)
                    }
                    codificador.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            while (imagem.proximoUs != Long.MAX_VALUE) imagem.passar(montador)
        } finally {
            imagem.fechar()
            voz?.close()
            som?.close()
            codificador?.release()
        }
    }

    private companion object {
        const val ESPERA_US = 5_000L
    }
}