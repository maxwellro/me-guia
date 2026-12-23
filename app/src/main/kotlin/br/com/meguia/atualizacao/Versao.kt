package br.com.meguia.atualizacao

/** Contas com o numero da versao. Sem Android, para poder testar. */
object Versao {
    private val noFim = Regex("""/releases/tag/v?(\d+(?:\.\d+){0,3})/?$""")

    /** O GitHub responde ".../releases/latest" apontando para ".../releases/tag/v0.26". */
    fun doEndereco(endereco: String?): String? =
        endereco?.takeIf { '?' !in it && '#' !in it }?.let(noFim::find)?.groupValues?.get(1)

    /** Segundo caminho para saber a ultima versao, se o primeiro nao responder. */
    fun consulta(lancamentos: String) =
        lancamentos.trimEnd('/').replaceFirst("https://github.com/", "https://api.github.com/repos/") + "/latest"

    private val naResposta = Regex(""""tag_name"\s*:\s*"v?(\d+(?:\.\d+){0,3})"""")

    fun daResposta(texto: String?): String? = texto?.let(naResposta::find)?.groupValues?.get(1)

    fun maisNova(nova: String, atual: String): Boolean {
        val a = partes(nova) ?: return false
        val b = partes(atual) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun partes(versao: String): List<Int>? {
        val numeros = versao.trim().split('.').map { it.toIntOrNull() }
        return if (numeros.any { it == null || it < 0 }) null else numeros.filterNotNull()
    }

    /** O arquivo de cada versao tem sempre o mesmo nome. */
    fun arquivo(lancamentos: String, versao: String) = "${lancamentos.trimEnd('/')}/download/v$versao/MeGuia.apk"

    /** Pergunta uma vez por dia para cada versao. Depois disso, fica so o botao. */
    fun jaOfereceu(guardado: String?, versao: String, dia: Long) = guardado == marca(versao, dia)

    fun marca(versao: String, dia: Long) = "$versao $dia"
}
