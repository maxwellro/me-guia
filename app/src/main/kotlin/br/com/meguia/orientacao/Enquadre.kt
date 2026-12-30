package br.com.meguia.orientacao

/** Quanto da pessoa aparece, com o celular no tripe. */
enum class Enquadre(val nome: String, val aviso: String) {
    MEIO_CORPO("meio corpo", "Enquadramento de meio corpo."),
    ROSTO("rosto", "Enquadramento de rosto. Fique perto do celular, a uns dois palmos."),
    CORPO_INTEIRO("corpo inteiro", "Enquadramento de corpo inteiro. Deixe o celular em pé e fique a uns dois metros dele.");

    fun proximo() = entries[(ordinal + 1) % entries.size]

    companion object {
        fun doNome(nome: String?) = entries.firstOrNull { it.name == nome } ?: MEIO_CORPO

        /**
         * As medidas de cada jeito de usar. [naMao] e a selfie, com o celular na mao ou no pau de
         * selfie: quem se mexe e o celular, a mao treme e o braco so vai ate certo ponto, entao as
         * folgas sao maiores e o corpo nao entra na conta. Braco esticado da um rosto perto de 0,30
         * da altura; pau de selfie de 80 cm, perto de 0,19.
         */
        fun medidas(naMao: Boolean, enquadre: Enquadre): Enquadramento = when {
            naMao -> Enquadramento(
                naMao = true, semCorpo = true,
                alvoY = 0.42f, folgaX = 0.10f, folgaY = 0.12f,
                tamanhoMinimo = 0.14f, tamanhoMaximo = 0.42f,
                deitadoRostoMinimo = 0.25f, deitadoRostoMaximo = 0.66f,
                deitadoSobraMinima = 0.06f, deitadoSobraMaxima = 1.2f,
                deitadoSobraMinimaFolgada = 0.03f, deitadoSobraMaximaFolgada = 1.5f,
                celularTortoGraus = 7f, celularRetoGraus = 5f,
            )
            // Rosto de 28 a 42% da altura: do alto da cabeca ate o comeco do peito.
            enquadre == ROSTO -> Enquadramento(
                semCorpo = true,
                alvoY = 0.45f,
                tamanhoMinimo = 0.28f, tamanhoMaximo = 0.42f,
                deitadoRostoMinimo = 0.45f, deitadoRostoMaximo = 0.62f,
                deitadoSobraMinima = 0.10f, deitadoSobraMaxima = 0.38f,
                deitadoSobraMinimaFolgada = 0.06f, deitadoSobraMaximaFolgada = 0.45f,
            )
            // Uma pessoa tem uns oito rostos e meio de altura. Com rosto de 0,10 a imagem
            // mostra 2 metros; com 0,065, 3 metros. A cabeca fica perto do alto e os pes sao conferidos.
            enquadre == CORPO_INTEIRO -> Enquadramento(
                corpoInteiro = true,
                alvoY = 0.16f, folgaY = 0.06f,
                tamanhoMinimo = 0.065f, tamanhoMaximo = 0.10f,
                deitadoRostoMinimo = 0.065f, deitadoRostoMaximo = 0.10f,
                deitadoSobraMinima = 0.3f, deitadoSobraMaxima = 2.0f,
                deitadoSobraMinimaFolgada = 0.2f, deitadoSobraMaximaFolgada = 2.6f,
            )
            else -> Enquadramento()
        }
    }
}
