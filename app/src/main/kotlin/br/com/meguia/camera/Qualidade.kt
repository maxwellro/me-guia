package br.com.meguia.camera

import android.util.Size
import androidx.camera.video.Quality

/** Da mais leve para a mais pesada. */
enum class Qualidade(val nome: String, val explicacao: String, val video: Quality, val foto: Size) {
    /** So aparece em camera muito simples, que nao faz nem HD. */
    MINIMA("mínima", "Mínima. Para câmera simples.", Quality.SD, Size(720, 480)),
    BAIXA("baixa, HD", "Baixa, HD. Ocupa pouco espaço.", Quality.HD, Size(1280, 720)),
    MEDIA("média, Full HD", "Média, Full HD. Ocupa espaço médio.", Quality.FHD, Size(1920, 1080)),
    MAXIMA("máxima, 2K", "Máxima, 2K. Ocupa mais espaço.", Quality.QHD, Size(2560, 1440)),
    EXTRA("extra, 4K", "Extra, 4K. Ocupa muito espaço.", Quality.UHD, Size(3840, 2160));

    /** O que aparece no icone da qualidade, no lugar do nome. */
    val sigla
        get() = when (this) {
            MINIMA -> "SD"
            BAIXA -> "HD"
            MEDIA -> "FHD"
            MAXIMA -> "2K"
            EXTRA -> "4K"
        }
}
