package br.com.meguia.camera

/**
 * Em algumas marcas a entrada USB so aceita microfone com a opcao OTG ligada, e ela
 * se desliga sozinha depois de 10 minutos sem uso. Com ela desligada o programa nem
 * enxerga o microfone, entao so resta lembrar a pessoa.
 */
object Otg {
    private val marcas = setOf("xiaomi", "redmi", "poco", "oppo", "realme", "oneplus")

    const val AO_SAIR = "Se você não tirou o microfone, a opção OTG do celular pode ter desligado. Ligue de novo nas configurações."

    fun precisa(vararg nomes: String) = nomes.any { it.trim().lowercase() in marcas }

    /** O que dizer ao abrir o programa sem microfone externo. */
    fun aoAbrir(jaExplicou: Boolean, jaUsouExterno: Boolean): String? = when {
        !jaExplicou -> "Neste celular, o microfone por cabo só funciona com a opção OTG ligada. " +
            "Procure por OTG nas configurações. Ela desliga sozinha depois de 10 minutos sem uso."
        jaUsouExterno -> "O microfone externo não está conectado. Se ele estiver no cabo, ligue a opção OTG nas configurações."
        else -> null
    }
}