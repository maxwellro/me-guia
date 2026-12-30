package br.com.meguia.doacao

/** Textos e contas do pedido de doacao. Sem Android, para poder testar. */
object Doacao {

    fun soNumeros(chave: String) = chave.filter(Char::isDigit)

    /** A chave e um CNPJ: confere os dois digitos do fim, para pegar numero digitado errado. */
    fun cnpjValido(chave: String): Boolean {
        val n = soNumeros(chave).map { it - '0' }
        if (n.size != 14 || n.distinct().size == 1) return false
        fun digito(ate: Int): Int {
            val pesos = (0 until ate).map { i -> (ate - i - 1) % 8 + 2 }
            val resto = (0 until ate).sumOf { n[it] * pesos[it] } % 11
            return if (resto < 2) 0 else 11 - resto
        }
        return digito(12) == n[12] && digito(13) == n[13]
    }

    /** Como se escreve: 00.000.000/0000-00. Chave de outro tipo fica como veio. */
    fun escrita(chave: String): String {
        val n = soNumeros(chave)
        if (n.length != 14) return chave.trim()
        return "${n.substring(0, 2)}.${n.substring(2, 5)}.${n.substring(5, 8)}/${n.substring(8, 12)}-${n.substring(12)}"
    }

    /** Para a voz dizer numero por numero, com pausas onde a escrita tem ponto. */
    fun falada(chave: String): String {
        val n = soNumeros(chave)
        if (n.length != 14) return chave.trim()
        return listOf(n.substring(0, 2), n.substring(2, 5), n.substring(5, 8), n.substring(8, 12), n.substring(12))
            .joinToString(", ") { it.toList().joinToString(" ") }
    }

    private const val PEDIDO =
        "O Me Guia é gratuito, mas tem custos para continuar funcionando e melhorando. " +
            "Se você sentir de ajudar, qualquer valor é bem-vindo."

    /** [nome] e o que o banco mostra antes de confirmar o Pix: serve para a pessoa conferir. */
    fun naTela(chave: String, nome: String) = listOfNotNull(
        PEDIDO,
        "Chave Pix, do tipo CNPJ: ${escrita(chave)}.",
        nome.takeIf { it.isNotBlank() }?.let { "No banco, o nome que aparece é $it." },
    ).joinToString("\n\n")

    fun naVoz(chave: String, nome: String) = listOfNotNull(
        PEDIDO,
        "A chave Pix é o CNPJ ${falada(chave)}.",
        nome.takeIf { it.isNotBlank() }?.let { "No banco, o nome que aparece é $it." },
        "Toque em Copiar a chave Pix e cole no aplicativo do seu banco.",
    ).joinToString(" ")

    const val APELO = "Se o Me Guia ajuda você, considere doar qualquer valor. Toque em Doação, ou diga: quero doar."

    /** O apelo e dito no maximo uma vez por dia, para nao cansar. */
    fun horaDoApelo(chave: String, ultimoDia: Long, hoje: Long) = chave.isNotBlank() && ultimoDia != hoje
}
