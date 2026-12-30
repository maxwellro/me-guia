package br.com.meguia.edicao

/** Uma pasta do celular que tem musica. [caminho] e como o Android guarda, por exemplo "Music/Louvores/". */
data class Pasta(val caminho: String, val nome: String, val quantas: Int) {
    /** Como aparece na lista e como o leitor de tela diz. */
    val linha get() = "$nome, ${if (quantas == 1) "1 música" else "$quantas músicas"}"
}

/** Junta as musicas pelas pastas em que estao. Sem Android, para poder testar. */
object Pastas {

    /**
     * [caminhos] tem uma entrada por musica. O nome mostrado e o ultimo pedaco do caminho;
     * quando duas pastas tem o mesmo nome, entra tambem a pasta de cima, para dar para saber qual e qual.
     * A pasta de [primeiro], que e a da ultima trilha usada, vem na frente; as outras, em ordem de nome.
     */
    fun agrupar(caminhos: List<String>, primeiro: String? = null): List<Pasta> {
        val contagem = caminhos.groupingBy { it.trim('/') }.eachCount()
        val repetidos = contagem.keys.groupingBy { curto(it).lowercase() }.eachCount()
        return contagem
            .map { (caminho, quantas) ->
                val nome = curto(caminho)
                val pedacos = caminho.split('/')
                val completo = if (repetidos[nome.lowercase()]!! > 1 && pedacos.size > 1) {
                    "$nome, em ${pedacos[pedacos.size - 2]}"
                } else nome
                Pasta(caminho, completo, quantas)
            }
            .sortedWith(compareBy<Pasta> { it.caminho != primeiro?.trim('/') }.thenBy { it.nome.lowercase() })
    }

    fun daPasta(caminho: String, pasta: Pasta) = caminho.trim('/') == pasta.caminho

    private fun curto(caminho: String) = caminho.substringAfterLast('/').ifBlank { "Memória do celular" }
}
