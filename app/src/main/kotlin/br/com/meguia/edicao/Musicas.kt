package br.com.meguia.edicao

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns

/** [pasta] e onde o arquivo esta no celular, por exemplo "Music/Louvores/". */
data class Musica(val uri: Uri, val titulo: String, val artista: String?, val segundos: Long, val pasta: String = "")

/** Um arquivo escolhido na tela do Android, que so informa o nome. */
fun musicaDoArquivo(contexto: Context, uri: Uri): Musica {
    val nome = runCatching {
        contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
    return Musica(uri, nome?.substringBeforeLast('.').orEmpty().ifBlank { "Música escolhida" }, null, 0)
}

/** As musicas que ja estao no celular, em ordem de nome. */
fun musicasDoCelular(contexto: Context): List<Musica> {
    val colunas = arrayOf(
        MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.RELATIVE_PATH,
    )
    // Menos de 30 segundos costuma ser toque ou recado de voz.
    val filtro = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 30000"
    val achadas = mutableListOf<Musica>()
    contexto.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, colunas, filtro, null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
    )?.use { c ->
        while (c.moveToNext()) {
            achadas += Musica(
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0)),
                c.getString(1).orEmpty().ifBlank { "Sem nome" },
                c.getString(2)?.takeUnless { it.isBlank() || it == MediaStore.UNKNOWN_STRING },
                c.getLong(3) / 1000,
                c.getString(4).orEmpty(),
            )
        }
    }
    return achadas
}