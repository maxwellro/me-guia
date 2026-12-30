package br.com.meguia.orientacao

/**
 * O que dizer para a pessoa. Direita e esquerda sao sempre as DELA.
 * As frases com medida (centimetros, muito ou pouco) e as que mandam subir ou descer o celular sao completadas no Orientador.
 */
enum class Orientacao(val frase: String) {
    PROCURANDO("Não estou vendo você. Fique na frente do celular."),
    SAIU_POR_CIMA("Seu rosto saiu por cima da imagem."),
    SAIU_POR_BAIXO("Seu rosto saiu por baixo da imagem."),

    // Aparece o corpo, mas nao o rosto.
    SO_CORPO_ESQUERDA("Vejo seu corpo, mas seu rosto está fora da imagem. Vá para a sua esquerda."),
    SO_CORPO_DIREITA("Vejo seu corpo, mas seu rosto está fora da imagem. Vá para a sua direita."),
    SO_CORPO_CIMA("Vejo seu corpo, mas sua cabeça está cortada."),
    SO_CORPO_BAIXO("Seu rosto está fora da imagem, embaixo."),
    SEM_FRENTE("Vejo você, mas não vejo seu rosto. Fique de frente para o celular."),

    // Aparece o rosto, mas com um pedaco fora. O que fazer e completado no Orientador.
    ROSTO_CORTADO_ESQUERDA("Seu rosto está cortado."),
    ROSTO_CORTADO_DIREITA("Seu rosto está cortado."),
    CABECA_CORTADA("Sua cabeça está cortada em cima."),
    QUEIXO_CORTADO("Seu rosto está cortado embaixo."),
    PES_CORTADOS("Seus pés estão fora da imagem. Vá um pouco para trás."),
    CORPO_CORTADO_ESQUERDA("O lado direito do seu corpo está cortado."),
    CORPO_CORTADO_DIREITA("O lado esquerdo do seu corpo está cortado."),
    OMBROS_CORTADOS("Seus ombros estão cortados. Vá um pouco para trás."),
    SAIU_VOLTE_ESQUERDA("Você saiu da imagem. Volte para a sua esquerda."),
    SAIU_VOLTE_DIREITA("Você saiu da imagem. Volte para a sua direita."),
    ESQUERDA("Vá para a sua esquerda."),
    DIREITA("Vá para a sua direita."),
    MAIS_PERTO("Chegue mais perto."),
    MAIS_LONGE("Vá para trás."),
    INCLINAR_CIMA("O celular está inclinado para baixo. Incline um pouco para cima."),
    INCLINAR_BAIXO("O celular está inclinado para cima. Incline um pouco para baixo."),
    SUBIR_CELULAR("Suba um pouco o celular."),
    DESCER_CELULAR("Abaixe um pouco o celular."),
    CELULAR_TORTO_DIREITA("O celular está torto. Levante um pouco o lado direito dele."),
    CELULAR_TORTO_ESQUERDA("O celular está torto. Levante um pouco o lado esquerdo dele."),
    GIRAR_DIREITA("Seu corpo está de lado para o celular. Gire o corpo um pouco para a sua direita."),
    GIRAR_ESQUERDA("Seu corpo está de lado para o celular. Gire o corpo um pouco para a sua esquerda."),
    OMBRO_DIREITO_ALTO("Seu ombro direito está mais alto. Abaixe um pouco."),
    OMBRO_ESQUERDO_ALTO("Seu ombro esquerdo está mais alto. Abaixe um pouco."),
    OMBROS_LEVANTADOS("Seus ombros estão levantados. Relaxe os ombros."),
    CENTRALIZADO("Você está centralizado.");

    val torto get() = this == CELULAR_TORTO_DIREITA || this == CELULAR_TORTO_ESQUERDA

    /** A pessoa esta no lugar, mas o corpo nao esta de frente para o celular. */
    val girar get() = this == GIRAR_DIREITA || this == GIRAR_ESQUERDA

    /** Vejo o corpo, mas nao o rosto. */
    val soCorpo get() = this in SO_CORPO_ESQUERDA..SEM_FRENTE

    val semRosto get() = soCorpo || this == PROCURANDO || this in SAIU_POR_CIMA..SAIU_POR_BAIXO ||
        this == SAIU_VOLTE_ESQUERDA || this == SAIU_VOLTE_DIREITA

    /** Um pedaco da pessoa ficou fora da imagem. */
    val cortado get() = this in ROSTO_CORTADO_ESQUERDA..OMBROS_CORTADOS
}