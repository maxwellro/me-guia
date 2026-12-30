package br.com.meguia.orientacao

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ponto na imagem em pe e SEM espelhar, de 0 a 1 em cada direcao. */
data class Ponto(val x: Float, val y: Float)

/** Bordas do rosto na imagem, de 0 a 1. Pode passar de 0 ou de 1 quando um pedaco esta fora. */
data class Bordas(val esquerda: Float, val topo: Float, val direita: Float, val base: Float)

/**
 * Onde o detector de corpo calcula que estao o nariz e os ombros da pessoa,
 * mesmo fora da imagem (menor que 0 ou maior que 1).
 */
data class Corpo(val nariz: Ponto, val ombroDireito: Ponto, val ombroEsquerdo: Ponto)

/**
 * O que a camera viu da pessoa.
 * [tamanho] e a altura do rosto dividida pelo lado maior da imagem, para a
 * distancia certa ser a mesma com o celular em pe ou deitado.
 * [ombroDireito] e [ombroEsquerdo] sao os da pessoa, nao os da imagem.
 */
data class Pessoa(
    val x: Float,
    val y: Float,
    val tamanho: Float,
    val larguraImagem: Float = 0.5625f, // em relacao ao lado maior (9:16)
    val alturaImagem: Float = 1f,
    val ombroDireito: Ponto? = null,
    val ombroEsquerdo: Ponto? = null,
    val orelhasY: Float? = null,
    val bordas: Bordas? = null,
    val corpo: Corpo? = null,
    /**
     * Quanto os ombros e o rosto estao virados, em graus, vistos do celular.
     * Zero e de frente; positivo e virado para a esquerda da pessoa.
     */
    val corpoVirado: Float? = null,
    val rostoVirado: Float? = null,
    /** Altura do pe mais baixo na imagem, calculada pelo detector de corpo. Maior que 1 e fora da imagem. */
    val pesY: Float? = null,
)

/**
 * Medidas do enquadramento. E aqui que se ajusta depois dos testes.
 * Com o celular deitado a imagem e baixa, entao a conta e outra: mostrar a
 * pessoa do peito ou da barriga para cima, com uma sobra acima da cabeca. Mostrar
 * sempre ate o umbigo (rosto de 0,22 a 0,29) ficou longe demais no primeiro teste, e de novo
 * no teste com uma pessoa cega (0,27 a 0,38 deitado, 0,11 a 0,24 em pe). As medidas
 * sao em rostos: um rosto tem uns 20 cm, e o alto da cabeca fica uns 4 cm
 * acima do que o detector marca.
 */
data class Enquadramento(
    val alvoX: Float = 0.50f,
    val alvoY: Float = 0.38f,
    val folgaX: Float = 0.05f,
    val folgaY: Float = 0.09f,
    /**
     * Em pe, a pesquisa sobre lives e vlogs pede cabeca de 22 a 30%
     * da altura, que da rosto de 0,18 a 0,25. Vai ate 0,28 porque no teste a pessoa ficou
     * longe demais: quem para um pouco mais perto nao e mandado para tras.
     */
    val tamanhoMinimo: Float = 0.17f,
    val tamanhoMaximo: Float = 0.30f,
    val ombroTortoGraus: Float = 8f,
    /**
     * Altura do rosto dividida pela altura da imagem, com o celular deitado.
     * O pedido foi a imagem ate os mamilos, que ficam uns 46 cm abaixo do alto
     * da cabeca. Com uns 7 cm de sobra em cima, isso da um rosto perto de 0,37.
     */
    val deitadoRostoMinimo: Float = 0.31f,
    val deitadoRostoMaximo: Float = 0.46f,
    /** Sobra acima da cabeca, em rostos, para dizer que centralizou: de 2 a 15 cm. */
    val deitadoSobraMinima: Float = 0.12f,
    val deitadoSobraMaxima: Float = 0.75f,
    /** Depois de centralizar, aceita de 2 a 22 cm. */
    val deitadoSobraMinimaFolgada: Float = 0.08f,
    val deitadoSobraMaximaFolgada: Float = 1.10f,
    val altoDaCabeca: Float = 0.20f,
    val celularTortoGraus: Float = 3.5f,
    /** Depois de avisar que esta torto, so aceita quando ficar bem reto. */
    val celularRetoGraus: Float = 2.5f,
    /** So a partir daqui o celular esta mesmo inclinado errado. Menos que isso, a voz manda subir ou descer. */
    val inclinadoErradoGraus: Float = 10f,
    /** Rosto a menos disso da borda da imagem conta como cortado. */
    val beirada: Float = 0.01f,
    /** O detector calcula onde esta o ombro: so conta como cortado se passar disso para fora. */
    val beiradaOmbro: Float = 0.04f,
    /** Corpo de lado para avisar. O angulo vem de uma estimativa, entao so vale quando e grande. */
    val corpoViradoGraus: Float = 25f,
    /** Basta este angulo se o rosto tambem esta virado para o mesmo lado. */
    val corpoViradoComRostoGraus: Float = 15f,
    /** Se a pessoa nao consegue corrigir, o aviso desiste e deixa gravar. */
    val desistirDeGirarMs: Long = 12_000,
    /** Ate este angulo a pessoa esta de frente para o celular: se saiu do meio, quem virou foi ele. */
    val deFrenteGraus: Float = 10f,
    /** Celular virado menos que isso e so um passinho para o lado. */
    val celularViradoGraus: Float = 6f,
    /** Longe demais a pessoa nao alcanca o celular para girar. */
    val alcancaCelular: Float = 0.8f,
    /** Distancia da lente em relacao ao lado maior da imagem: camera da frente do A54 e do S25 FE, 26 mm. */
    val lente: Float = 0.75f,
    /** Do meio do celular ate a lateral que a pessoa puxa, em pe e deitado. */
    val meioCelularEmPeCm: Float = 3.9f,
    val meioCelularDeitadoCm: Float = 8f,
    /** Ombros levantados: distancia ate a orelha menor que esta parte da normal da pessoa. */
    val ombroLevantado: Float = 0.72f,
    /** Depois de centralizar, aceita um desvio maior antes de voltar a corrigir. */
    val folgaCentralizado: Float = 1.6f,
    /** Altura media de um rosto, para transformar a imagem em centimetros. */
    val rostoCm: Float = 20f,
    /** Selfie: o celular esta na mao ou no pau de selfie, entao as frases mandam mexer o celular. */
    val naMao: Boolean = false,
    /** So o rosto conta: ombros e corpo ficam fora da imagem ou perto demais da borda. */
    val semCorpo: Boolean = false,
    /** A pessoa aparece da cabeca aos pes. */
    val corpoInteiro: Boolean = false,
    /** Pe a menos disso da borda de baixo conta como cortado. */
    val pesMargem: Float = 0.02f,
)

data class Resultado(
    val orientacao: Orientacao,
    val frase: String,
    /** De 0 (longe do ponto certo) a 1 (no ponto certo). Controla o bipe. */
    val proximidade: Float,
)

/** Medidas do momento, usadas na decisao e no registro para calibrar. */
data class Medidas(
    val x: Float,
    val y: Float,
    val tamanho: Float,
    /** Positivo: ombro direito da pessoa mais alto. */
    val ombrosGraus: Float?,
    /** Distancia orelha-ombro dividida pela largura dos ombros. */
    val pescoco: Float?,
    val pescocoNormal: Float?,
    val deitado: Boolean,
    /** Altura do rosto dividida pela altura da imagem. */
    val rosto: Float,
    /** Espaco acima da cabeca, em centimetros aproximados. */
    val sobraCm: Float,
    val cameraParaCima: Float,
    val bordas: Bordas?,
    val corpo: Corpo?,
    val corpoVirado: Float?,
    val rostoVirado: Float?,
    /** Quantos graus a pessoa esta fora do meio da camera; positivo e para a direita da imagem. */
    val foraDoMeioGraus: Float,
    val pesY: Float? = null,
)

/** Transforma o que a camera viu em uma orientacao estavel, sem ficar trocando de frase. */
class Orientador(
    private val e: Enquadramento = Enquadramento(),
    private val confirmarMs: Long = 400,
    private val perdeuRostoMs: Long = 1200,
) {
    private val x = Suave(200f)
    private val y = Suave(200f)
    private val tamanho = Suave(300f)
    private val ombros = Suave(500f)
    private val pescoco = Suave(500f)
    private val torto = Suave(300f)
    private val corpoVirado = Suave(1500f)
    private val rostoVirado = Suave(500f)
    private val pes = Suave(300f)
    private var girandoMs = 0L

    /** A pessoa esta de frente, mas fora do meio: o celular e que aponta para o lado. */
    var celularVirado = false
        private set
    private var ultimoGiroMs = 0L
    private var paraCima = 0f
    private var tortoDesdeMs: Long? = null
    private var pescocoNormal: Float? = null
    private var pescocoAmostras = 0

    private var ultimoRostoMs: Long? = null
    private var ultimaVezMs = 0L
    private var candidata: Orientacao? = null
    private var candidataDesdeMs = 0L

    var medidas: Medidas? = null
        private set
    var atual = parado()
        private set

    fun reiniciar() {
        esquecerPessoa()
        ultimoRostoMs = null
        atual = parado()
    }

    /**
     * [horizonteGraus] e a inclinacao que uma linha nivelada tem na imagem,
     * medida pelo sensor do celular. Sem ela, um celular torto no tripe
     * pareceria um ombro torto. [celularTorto] segue o lado de quem olha
     * para a camera: positivo quando o lado direito do celular esta mais baixo.
     * [cameraParaCima] e quanto a camera em uso aponta para o teto, em graus.
     */
    fun atualizar(
        p: Pessoa?,
        agoraMs: Long,
        horizonteGraus: Float = 0f,
        celularTorto: Float = 0f,
        cameraParaCima: Float = 0f,
        soCorpo: Corpo? = null,
    ): Resultado {
        torto.somar(celularTorto, agoraMs - ultimoGiroMs)
        ultimoGiroMs = agoraMs
        paraCima = cameraParaCima
        if (p == null) return semRosto(agoraMs, soCorpo)
        tortoDesdeMs = null

        val dt = agoraMs - ultimaVezMs
        ultimaVezMs = agoraMs
        ultimoRostoMs = agoraMs
        medir(p, dt, horizonteGraus, cameraParaCima)
        val m = medidas!!
        celularVirado = viuCelularVirado(m)
        if (ladoVirado(m, atual.orientacao) == null) girandoMs = 0
        else if (atual.orientacao.girar) girandoMs += dt.coerceIn(0, 1000)

        val nova = decidir(m, atual.orientacao)
        if (nova != candidata) {
            candidata = nova
            candidataDesdeMs = agoraMs
        }
        val vale = if (agoraMs - candidataDesdeMs >= confirmarMs) nova else atual.orientacao
        atual = Resultado(vale, frase(vale, m, p), if (vale.torto) retidao() else proximidade(m))
        return atual
    }

    private fun medir(p: Pessoa, dt: Long, horizonteGraus: Float, cameraParaCima: Float) {
        x.somar(p.x, dt)
        y.somar(p.y, dt)
        tamanho.somar(p.tamanho, dt)

        val dir = p.ombroDireito
        val esq = p.ombroEsquerdo
        if (dir != null && esq != null) {
            // Ombro direito da pessoa fica a esquerda da imagem sem espelhar.
            val largura = (esq.x - dir.x) * p.larguraImagem
            val desnivel = (esq.y - dir.y) * p.alturaImagem
            // De lado para a camera a linha dos ombros nao diz nada.
            if (largura > p.tamanho * 0.8f) {
                val graus = Math.toDegrees(atan2(desnivel, largura).toDouble()).toFloat()
                ombros.somar(graus - horizonteGraus, dt)
                if (p.orelhasY != null) {
                    val altura = ((dir.y + esq.y) / 2 - p.orelhasY) * p.alturaImagem
                    val proporcao = altura / largura
                    pescoco.somar(proporcao, dt)
                    aprenderPescoco(pescoco.valor!!, dt)
                }
            } else {
                ombros.limpar()
                pescoco.limpar()
            }
        } else {
            ombros.limpar()
            pescoco.limpar()
        }
        if (p.corpoVirado != null) corpoVirado.somar(p.corpoVirado, dt) else corpoVirado.limpar()
        if (p.rostoVirado != null) rostoVirado.somar(p.rostoVirado, dt) else rostoVirado.limpar()
        if (p.pesY != null) pes.somar(p.pesY, dt) else pes.limpar()
        val rosto = tamanho.valor!! / p.alturaImagem
        medidas = Medidas(
            x.valor!!, y.valor!!, tamanho.valor!!, ombros.valor, pescoco.valor,
            pescocoNormal.takeIf { pescocoAmostras >= 20 },
            deitado = p.larguraImagem > p.alturaImagem,
            rosto = rosto,
            sobraCm = (y.valor!! / rosto - 0.5f - e.altoDaCabeca) * e.rostoCm,
            cameraParaCima = cameraParaCima,
            bordas = p.bordas,
            corpo = p.corpo,
            corpoVirado = corpoVirado.valor,
            rostoVirado = rostoVirado.valor,
            foraDoMeioGraus = Math.toDegrees(
                atan2((x.valor!! - e.alvoX) * p.larguraImagem, e.lente).toDouble()
            ).toFloat(),
            pesY = pes.valor,
        )
    }

    /** O normal da pessoa e o pescoco mais comprido visto ha pouco, com os ombros soltos. */
    private fun aprenderPescoco(agora: Float, dt: Long) {
        val esquecer = 1f - 0.005f * (dt.coerceIn(0, 1000) / 1000f)
        pescocoNormal = max(agora, (pescocoNormal ?: agora) * esquecer)
        pescocoAmostras++
    }

    private fun semRosto(agoraMs: Long, corpo: Corpo?): Resultado {
        val visto = ultimoRostoMs
        if (visto != null && agoraMs - visto < perdeuRostoMs) return atual
        val ultimoX = x.valor
        val ultimoY = y.valor
        if (ultimoX != null && ultimoY != null) {
            // So da para saber para que lado a pessoa saiu se ela estava perto da borda.
            val saida = when {
                ultimoX < 0.25f -> Orientacao.SAIU_VOLTE_ESQUERDA
                ultimoX > 0.75f -> Orientacao.SAIU_VOLTE_DIREITA
                ultimoY < 0.18f -> Orientacao.SAIU_POR_CIMA
                ultimoY > 0.85f -> Orientacao.SAIU_POR_BAIXO
                else -> Orientacao.PROCURANDO
            }
            atual = Resultado(saida, fraseSemRosto(saida), 0f)
            esquecerPessoa()
        }
        val pedaco = corpo?.let(::ondeEstaORosto) ?: depoisDoCorpo(atual.orientacao)
        if (pedaco != null) {
            if (pedaco != candidata) {
                candidata = pedaco
                candidataDesdeMs = agoraMs
            }
            if (agoraMs - candidataDesdeMs >= 800) atual = Resultado(pedaco, fraseSemRosto(pedaco), 0f)
            return atual
        }
        candidata = null
        // Sem ninguem na imagem, a pessoa ainda pode estar arrumando o celular.
        val estavaTorto = atual.orientacao.torto
        if (estavaTorto || atual.orientacao == Orientacao.PROCURANDO) {
            val lado = ladoTorto(atual.orientacao)
            val desde = tortoDesdeMs
            when {
                lado == null -> {
                    tortoDesdeMs = null
                    if (estavaTorto) atual = parado()
                }
                desde == null -> tortoDesdeMs = agoraMs
                // Espera parar de mexer antes de reclamar.
                agoraMs - desde >= 1500 -> atual = Resultado(lado, lado.frase, retidao())
            }
        }
        return atual
    }

    /** Vendo so o corpo, diz por que lado o rosto ficou de fora. */
    private fun ondeEstaORosto(c: Corpo): Orientacao = when {
        c.nariz.x < 0.03f -> Orientacao.SO_CORPO_ESQUERDA
        c.nariz.x > 0.97f -> Orientacao.SO_CORPO_DIREITA
        c.nariz.y < 0.03f -> Orientacao.SO_CORPO_CIMA
        c.nariz.y > 0.97f -> Orientacao.SO_CORPO_BAIXO
        else -> Orientacao.SEM_FRENTE
    }

    /** O corpo tambem sumiu: agora a pessoa esta toda fora da imagem. */
    private fun depoisDoCorpo(antes: Orientacao): Orientacao? = when (antes) {
        Orientacao.SO_CORPO_ESQUERDA -> Orientacao.SAIU_VOLTE_ESQUERDA
        Orientacao.SO_CORPO_DIREITA -> Orientacao.SAIU_VOLTE_DIREITA
        Orientacao.SO_CORPO_CIMA -> Orientacao.SAIU_POR_CIMA
        Orientacao.SO_CORPO_BAIXO -> Orientacao.SAIU_POR_BAIXO
        Orientacao.SEM_FRENTE -> Orientacao.PROCURANDO
        else -> null
    }

    /** Que pedaco da pessoa esta fora da imagem, ou nada. */
    private fun cortado(m: Medidas, dx: Float, folga: Float): Orientacao? {
        val b = m.bordas
        if (b != null) {
            // O detector marca o rosto da testa ao queixo: a cabeca vai um pouco alem.
            val alto = b.topo - (b.base - b.topo) * e.altoDaCabeca
            when {
                b.esquerda < e.beirada -> return Orientacao.ROSTO_CORTADO_ESQUERDA
                b.direita > 1 - e.beirada -> return Orientacao.ROSTO_CORTADO_DIREITA
                alto < 0 -> return Orientacao.CABECA_CORTADA
                b.base > 1 - e.beirada -> return Orientacao.QUEIXO_CORTADO
            }
        }
        if (e.semCorpo) return null
        val c = m.corpo ?: return null
        // Sem espelhar, o ombro direito da pessoa fica a esquerda da imagem.
        val foraEsquerda = c.ombroDireito.x < -e.beiradaOmbro
        val foraDireita = c.ombroEsquerdo.x > 1 + e.beiradaOmbro
        return when {
            foraEsquerda && !foraDireita && dx < -folga -> Orientacao.CORPO_CORTADO_ESQUERDA
            foraDireita && !foraEsquerda && dx > folga -> Orientacao.CORPO_CORTADO_DIREITA
            // Com o rosto no meio, andar para o lado so trocaria o ombro cortado.
            foraEsquerda || foraDireita -> Orientacao.OMBROS_CORTADOS
            else -> null
        }
    }

    private fun ladoTorto(antes: Orientacao): Orientacao? {
        val graus = torto.valor ?: 0f
        val limite = when {
            antes.torto -> e.celularRetoGraus
            antes == Orientacao.CENTRALIZADO -> e.celularTortoGraus * e.folgaCentralizado
            else -> e.celularTortoGraus
        }
        return when {
            graus > limite -> Orientacao.CELULAR_TORTO_DIREITA
            graus < -limite -> Orientacao.CELULAR_TORTO_ESQUERDA
            else -> null
        }
    }

    /** O bipe acelera conforme o celular fica reto. */
    private fun retidao() = (1f - abs(torto.valor ?: 0f) / 20f).coerceIn(0f, 1f)

    /** Entre que alturas da imagem o meio do rosto pode ficar. */
    private fun alturasBoas(m: Medidas, centralizado: Boolean): ClosedFloatingPointRange<Float> {
        if (!m.deitado) {
            val folga = e.folgaY * (if (centralizado) e.folgaCentralizado else 1f)
            return (e.alvoY - folga)..(e.alvoY + folga)
        }
        val minima = if (centralizado) e.deitadoSobraMinimaFolgada else e.deitadoSobraMinima
        val maxima = if (centralizado) e.deitadoSobraMaximaFolgada else e.deitadoSobraMaxima
        val ateOAlto = 0.5f + e.altoDaCabeca
        return ((minima + ateOAlto) * m.rosto)..((maxima + ateOAlto) * m.rosto)
    }

    /** Tamanho do rosto em relacao ao permitido: menor que 1 falta, maior que 1 sobra. */
    private fun faltaTamanho(m: Medidas) = if (m.deitado) m.rosto / e.deitadoRostoMinimo else m.tamanho / e.tamanhoMinimo
    private fun sobraTamanho(m: Medidas) = if (m.deitado) m.rosto / e.deitadoRostoMaximo else m.tamanho / e.tamanhoMaximo
    private fun decidir(m: Medidas, antes: Orientacao): Orientacao {
        val centralizado = antes == Orientacao.CENTRALIZADO
        val folga = if (centralizado) e.folgaCentralizado else 1f
        val margem = if (centralizado) 0.09f else 0f
        val alturas = alturasBoas(m, centralizado)
        val dx = m.x - e.alvoX
        val ombro = if (e.semCorpo) 0f else m.ombrosGraus ?: 0f
        val levantado = if (!e.semCorpo && m.pescoco != null && m.pescocoNormal != null) {
            m.pescoco < m.pescocoNormal * (if (centralizado) e.ombroLevantado - 0.05f else e.ombroLevantado)
        } else false

        // Primeiro o celular reto: endireitar depois tiraria a pessoa do lugar.
        ladoTorto(antes)?.let { return it }
        cortado(m, dx, e.folgaX * folga)?.let { return it }
        return when {
            // A camera olha de frente para a pessoa: o lado esquerdo da imagem
            // sem espelhar e o lado direito dela. Se aparece a esquerda, ela
            // precisa ir para a propria esquerda para voltar ao centro.
            // Vale para a camera da frente e para a de tras.
            dx < -e.folgaX * folga -> Orientacao.ESQUERDA
            dx > e.folgaX * folga -> Orientacao.DIREITA
            faltaTamanho(m) < 1 - margem -> Orientacao.MAIS_PERTO
            sobraTamanho(m) > 1 + margem -> Orientacao.MAIS_LONGE
            m.y < alturas.start ->
                if (apontaParaBaixo) Orientacao.INCLINAR_CIMA else Orientacao.SUBIR_CELULAR
            m.y > alturas.endInclusive ->
                if (apontaParaCima) Orientacao.INCLINAR_BAIXO else Orientacao.DESCER_CELULAR
            // A cabeca ja esta no alto da imagem: se os pes nao cabem, so indo para tras.
            e.corpoInteiro && (m.pesY ?: 0f) > 1 - e.pesMargem + margem / 2 -> Orientacao.PES_CORTADOS
            girandoMs < e.desistirDeGirarMs && ladoVirado(m, antes) != null -> ladoVirado(m, antes)!!
            // Postura por ultimo: so faz sentido com a pessoa ja no lugar.
            ombro > e.ombroTortoGraus * folga -> Orientacao.OMBRO_DIREITO_ALTO
            ombro < -e.ombroTortoGraus * folga -> Orientacao.OMBRO_ESQUERDO_ALTO
            levantado -> Orientacao.OMBROS_LEVANTADOS
            else -> Orientacao.CENTRALIZADO
        }
    }

    /**
     * Com a pessoa no meio da imagem, a camera ja aponta para ela. Se mesmo
     * assim uma lateral do celular esta mais perto, quem precisa girar e o corpo.
     */
    private fun ladoVirado(m: Medidas, antes: Orientacao): Orientacao? {
        if (e.semCorpo) return null
        val corpo = m.corpoVirado ?: return null
        val rosto = m.rostoVirado ?: 0f
        val junto = abs(rosto) > 8 && (rosto > 0) == (corpo > 0)
        // Depois de avisar, so aceita quando ficar bem de frente; depois de centralizar, aguenta mais.
        val ajuste = if (antes.girar) -5f else if (antes == Orientacao.CENTRALIZADO) 6f else 0f
        val limite = (if (junto) e.corpoViradoComRostoGraus else e.corpoViradoGraus) + ajuste
        return when {
            corpo > limite -> Orientacao.GIRAR_DIREITA
            corpo < -limite -> Orientacao.GIRAR_ESQUERDA
            else -> null
        }
    }

    private fun viuCelularVirado(m: Medidas): Boolean {
        if (e.semCorpo) return false
        val corpo = m.corpoVirado ?: return false
        if (faltaTamanho(m) < e.alcancaCelular) return false
        // Quem ja ouviu uma das duas explicacoes nao fica trocando a toda hora.
        val deFrente = e.deFrenteGraus + if (celularVirado) 5f else 0f
        val fora = e.celularViradoGraus - if (celularVirado) 3f else 0f
        return abs(corpo) <= deFrente && abs(m.foraDoMeioGraus) >= fora
    }

    /** O que fazer para voltar ao meio: girar o celular ou andar para o [lado]. */
    private fun voltar(lado: String, m: Medidas, p: Pessoa): String {
        if (e.naMao) return levar(lado, m)
        if (!celularVirado) return andar(lado, m, p)
        // A camera precisa olhar para o outro lado: a lateral do lado para onde a pessoa iria vem para perto dela.
        val meio = if (m.deitado) e.meioCelularDeitadoCm else e.meioCelularEmPeCm
        val dedos = meio * sin(Math.toRadians(abs(m.foraDoMeioGraus).toDouble())) / 1.8
        val quanto = when {
            dedos < 0.5 -> "um pouquinho"
            dedos < 1.5 -> "um dedo"
            else -> "${if (dedos < 2.5) "dois" else "três"} dedos"
        }
        return "O celular está virado. Puxe o lado ${if (lado == "esquerda") "esquerdo" else "direito"} dele $quanto para você."
    }

    private val apontaParaBaixo get() = paraCima < -e.inclinadoErradoGraus
    private val apontaParaCima get() = paraCima > e.inclinadoErradoGraus

    /** A cabeca ficou de fora em cima: inclinar so se o celular estiver inclinado para o lado errado. */
    private fun verMaisAlto() = (if (apontaParaBaixo) Orientacao.INCLINAR_CIMA else Orientacao.SUBIR_CELULAR).frase
    private fun verMaisBaixo() = (if (apontaParaCima) Orientacao.INCLINAR_BAIXO else Orientacao.DESCER_CELULAR).frase

    /**
     * Na selfie quem se mexe e o celular. Para a pessoa voltar ao meio indo para a [lado] dela,
     * o celular tem que ir para o lado contrario.
     */
    private fun levar(lado: String, m: Medidas?): String {
        val para = if (lado == "esquerda") "direita" else "esquerda"
        val pouco = m != null && abs(m.x - e.alvoX) < e.folgaX * 2
        return if (pouco) "Leve o celular só um pouquinho para a sua $para." else "Leve o celular para a sua $para."
    }

    private fun fraseSemRosto(o: Orientacao): String = if (e.naMao) when (o) {
        Orientacao.PROCURANDO -> "Não estou vendo seu rosto. Aponte a tela do celular para você."
        Orientacao.SEM_FRENTE -> "Não vejo seu rosto. Vire o rosto para o celular."
        Orientacao.SAIU_POR_CIMA, Orientacao.SO_CORPO_CIMA -> "Seu rosto saiu por cima da imagem. ${verMaisAlto()}"
        Orientacao.SAIU_POR_BAIXO, Orientacao.SO_CORPO_BAIXO -> "Seu rosto saiu por baixo da imagem. ${verMaisBaixo()}"
        Orientacao.SAIU_VOLTE_ESQUERDA, Orientacao.SO_CORPO_ESQUERDA -> "Seu rosto saiu da imagem. ${levar("esquerda", null)}"
        Orientacao.SAIU_VOLTE_DIREITA, Orientacao.SO_CORPO_DIREITA -> "Seu rosto saiu da imagem. ${levar("direita", null)}"
        else -> o.frase
    } else when (o) {
        Orientacao.SAIU_POR_CIMA, Orientacao.SO_CORPO_CIMA ->
            "${o.frase} ${if (apontaParaBaixo) verMaisAlto() else "Vá para trás ou suba o celular."}"
        Orientacao.SAIU_POR_BAIXO, Orientacao.SO_CORPO_BAIXO -> "${o.frase} ${verMaisBaixo()}"
        else -> o.frase
    }

    private fun frase(o: Orientacao, m: Medidas, p: Pessoa): String = when (o) {
        Orientacao.ESQUERDA -> voltar("esquerda", m, p)
        Orientacao.DIREITA -> voltar("direita", m, p)
        Orientacao.ROSTO_CORTADO_ESQUERDA, Orientacao.CORPO_CORTADO_ESQUERDA -> "${o.frase} ${voltar("esquerda", m, p)}"
        Orientacao.ROSTO_CORTADO_DIREITA, Orientacao.CORPO_CORTADO_DIREITA -> "${o.frase} ${voltar("direita", m, p)}"
        Orientacao.CABECA_CORTADA -> o.frase + when {
            sobraTamanho(m) > 1 -> if (e.naMao) " Afaste um pouco o celular." else " Vá um pouco para trás."
            else -> " " + verMaisAlto()
        }
        Orientacao.QUEIXO_CORTADO -> "${o.frase} ${verMaisBaixo()}"
        Orientacao.MAIS_PERTO ->
            if (e.naMao) "Aproxime um pouco o celular do rosto."
            else if (faltaTamanho(m) < 0.6f) "Chegue bem mais perto." else "Chegue um pouco mais perto."
        Orientacao.MAIS_LONGE ->
            if (e.naMao) "Afaste um pouco o celular. Estique mais o braço."
            else if (sobraTamanho(m) > 1.6f) "Vá um passo para trás." else "Vá um pouco para trás."
        else -> o.frase
    }

    private fun andar(lado: String, m: Medidas, p: Pessoa): String {
        val cm = abs(m.x - e.alvoX) * p.larguraImagem * e.rostoCm / m.tamanho
        return when {
            cm < 10 -> "Só um pouquinho para a sua $lado."
            cm < 50 -> "Uns ${(cm / 10).roundToInt() * 10} centímetros para a sua $lado."
            cm < 90 -> "Um passo para a sua $lado."
            else -> "Dois passos para a sua $lado."
        }
    }

    private fun proximidade(m: Medidas): Float {
        val erroX = abs(m.x - e.alvoX) / 0.5f
        val alturas = alturasBoas(m, centralizado = false)
        val erroY = abs(m.y - (alturas.start + alturas.endInclusive) / 2) / 0.6f
        val erroT = when {
            faltaTamanho(m) < 1 -> 1 - faltaTamanho(m)
            sobraTamanho(m) > 1 -> sobraTamanho(m) - 1
            else -> 0f
        }
        return (1f - maxOf(erroX, erroY, erroT)).coerceIn(0f, 1f)
    }

    private fun esquecerPessoa() {
        listOf(x, y, tamanho, ombros, pescoco, corpoVirado, rostoVirado, pes).forEach { it.limpar() }
        girandoMs = 0
        celularVirado = false
        pescocoNormal = null
        pescocoAmostras = 0
        candidata = null
        medidas = null
    }

    private fun parado() = Resultado(Orientacao.PROCURANDO, fraseSemRosto(Orientacao.PROCURANDO), 0f)
}

/** Media que da mais peso ao que e recente, igual em celular rapido ou lento. */
internal class Suave(private val tempoMs: Float) {
    var valor: Float? = null
        private set

    fun somar(novo: Float, dtMs: Long) {
        val antes = valor
        valor = if (antes == null) novo
        else antes + (novo - antes) * (1f - exp(-dtMs.coerceIn(0, 2000) / tempoMs))
    }

    fun limpar() {
        valor = null
    }
}