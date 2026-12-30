package br.com.meguia.rosto

import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import br.com.meguia.orientacao.Bordas
import br.com.meguia.orientacao.Corpo
import br.com.meguia.orientacao.LuzDoRosto
import br.com.meguia.orientacao.Pessoa
import br.com.meguia.orientacao.Ponto
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.facemesh.FaceMesh
import com.google.mlkit.vision.facemesh.FaceMeshDetection
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlin.math.atan2

/** Pontos para desenhar na tela, na imagem em pe e sem espelhar, de 0 a 1. */
data class Marcas(
    val proporcao: Float,
    val esquerda: Float,
    val topo: Float,
    val direita: Float,
    val base: Float,
    val rosto: List<Ponto>,
    val ombroDireito: Ponto?,
    val ombroEsquerdo: Ponto?,
    /** Meio do rosto na imagem como sai do sensor, antes de girar. */
    val noSensor: Ponto,
    /** Pontos do scanner facial (x, y, x, y...) e quais se ligam entre si. */
    val malha: FloatArray?,
    val ligacoes: IntArray?,
)

/** Desfaz o giro: leva um ponto da imagem em pe para a imagem como sai do sensor. */
private fun semGiro(x: Float, y: Float, giro: Int) = when (giro) {
    90 -> Ponto(y, 1 - x)
    180 -> Ponto(1 - x, 1 - y)
    270 -> Ponto(1 - y, x)
    else -> Ponto(x, y)
}

/**
 * Acha o maior rosto e os ombros da mesma pessoa, e escaneia o rosto em 468
 * pontos para medir a luz. Tudo dentro do celular, sem saber quem e a pessoa.
 * [aoAnalisar] roda na thread principal.
 */
class DetectorDePessoa(private val aoAnalisar: (Pessoa?, Marcas?, LuzDoRosto?, soCorpo: Corpo?) -> Unit) : ImageAnalysis.Analyzer {

    private val detectorRosto = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setMinFaceSize(0.08f)
            .build()
    )
    /** No corpo inteiro, com o celular deitado, o rosto fica bem pequeno na imagem. So e criado se for usado. */
    private val detectorRostoLonge by lazy {
        usouLonge = true
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.03f)
                .build()
        )
    }
    private var usouLonge = false

    /** Procurar tambem rostos pequenos, de quem esta longe para aparecer de corpo inteiro. */
    @Volatile
    var longe = false

    private val detectorCorpo = PoseDetection.getClient(
        PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
    )

    private val detectorMalha = FaceMeshDetection.getClient(
        FaceMeshDetectorOptions.Builder().setUseCase(FaceMeshDetectorOptions.FACE_MESH).build()
    )
    private var ligacoes: IntArray? = null
    private var tempoMs = 0L
    private var quadros = 0
    private var mediaMs = 0f
    private var contagem = 0

    /** Quando chegou a ultima imagem da camera, mesmo que a analise dela demore. */
    @Volatile
    var ultimoQuadroMs = 0L
        private set

    /** Claridade da imagem toda, de 0 a 255, mesmo sem ninguem nela. */
    var claridade: Float? = null
        private set

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(quadro: ImageProxy) {
        ultimoQuadroMs = SystemClock.elapsedRealtime()
        val imagem = quadro.image
        if (imagem == null) {
            quadro.close()
            return
        }
        val giro = quadro.imageInfo.rotationDegrees
        val deitada = giro == 90 || giro == 270
        val largura = (if (deitada) quadro.height else quadro.width).toFloat()
        val altura = (if (deitada) quadro.width else quadro.height).toFloat()
        val entrada = InputImage.fromMediaImage(imagem, giro)

        val rostos = (if (longe) detectorRostoLonge else detectorRosto).process(entrada)
        val corpo = detectorCorpo.process(entrada)
        // Em celular lento, o scanner da luz roda so de vez em quando, para a orientacao nao atrasar.
        val escanear = mediaMs < LENTO_MS || contagem++ % 4 == 0
        val malhas = if (escanear) detectorMalha.process(entrada) else Tasks.forResult(emptyList())
        val comecouMs = SystemClock.elapsedRealtime()
        Tasks.whenAllComplete(rostos, corpo, malhas).addOnCompleteListener {
            // Com mais de uma pessoa, vale quem esta mais perto do celular.
            val rosto = rostos.takeIf { it.isSuccessful }?.result
                ?.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            val caixa = rosto?.boundingBox
            val malha = caixa?.let { c ->
                malhas.takeIf { it.isSuccessful }?.result
                    ?.firstOrNull { it.boundingBox.contains(c.centerX(), c.centerY()) }
            }
            claridade = Brilho(quadro, largura, altura).geral()
            val luz = malha?.let { medirLuz(Brilho(quadro, largura, altura), it, caixa) }
            quadro.close()
            cronometrar(SystemClock.elapsedRealtime() - comecouMs)
            if (caixa == null) {
                aoAnalisar(null, null, null, corpo.takeIf { it.isSuccessful }?.result?.corpo(largura, altura))
                return@addOnCompleteListener
            }

            val pose = corpo.takeIf { it.isSuccessful }?.result?.takeIf { p ->
                // O corpo precisa ser o do mesmo rosto.
                val nariz = p.getPoseLandmark(PoseLandmark.NOSE)?.position
                nariz != null &&
                    nariz.x > caixa.left - caixa.width() * 0.3f && nariz.x < caixa.right + caixa.width() * 0.3f &&
                    nariz.y > caixa.top - caixa.height() * 0.3f && nariz.y < caixa.bottom + caixa.height() * 0.3f
            }
            fun ponto(tipo: Int) = pose?.ponto(tipo, largura, altura)
            val ombroDireito = ponto(PoseLandmark.RIGHT_SHOULDER)
            val ombroEsquerdo = ponto(PoseLandmark.LEFT_SHOULDER)
            val orelhas = listOfNotNull(ponto(PoseLandmark.RIGHT_EAR), ponto(PoseLandmark.LEFT_EAR))
            val maior = maxOf(largura, altura)

            aoAnalisar(
                Pessoa(
                    x = caixa.exactCenterX() / largura,
                    y = caixa.exactCenterY() / altura,
                    tamanho = caixa.height() / maior,
                    larguraImagem = largura / maior,
                    alturaImagem = altura / maior,
                    ombroDireito = ombroDireito,
                    ombroEsquerdo = ombroEsquerdo,
                    orelhasY = if (orelhas.size == 2) (orelhas[0].y + orelhas[1].y) / 2 else null,
                    bordas = Bordas(
                        caixa.left / largura, caixa.top / altura, caixa.right / largura, caixa.bottom / altura,
                    ),
                    corpo = pose?.corpo(largura, altura),
                    corpoVirado = pose?.virado(largura, altura),
                    // No ML Kit, positivo e olhando para a direita da imagem, que e a esquerda da pessoa.
                    rostoVirado = rosto.headEulerAngleY,
                    pesY = pose?.pes(altura),
                ),
                Marcas(
                    proporcao = largura / altura,
                    esquerda = caixa.left / largura,
                    topo = caixa.top / altura,
                    direita = caixa.right / largura,
                    base = caixa.bottom / altura,
                    rosto = LINHA_DO_ROSTO.mapNotNull(::ponto),
                    ombroDireito = ombroDireito,
                    ombroEsquerdo = ombroEsquerdo,
                    noSensor = semGiro(
                        (caixa.exactCenterX() / largura).coerceIn(0f, 1f),
                        (caixa.exactCenterY() / altura).coerceIn(0f, 1f), giro,
                    ),
                    malha = malha?.let { m -> pontosDaMalha(m, largura, altura) },
                    ligacoes = malha?.let(::ligacoesDaMalha),
                ),
                luz,
                null,
            )
        }
    }

    /** Le a claridade em um ponto da imagem em pe, em pixels. */
    private class Brilho(private val quadro: ImageProxy, val largura: Float, val altura: Float) {
        private val plano = quadro.planes[0]
        private val giro = quadro.imageInfo.rotationDegrees

        fun geral(): Float = (0 until 192)
            .mapNotNull { em(largura * (it % 16 + 0.5f) / 16, altura * (it / 16 + 0.5f) / 12) }.average().toFloat()

        fun em(x: Float, y: Float): Int? {
            if (x < 0 || y < 0 || x >= largura || y >= altura) return null
            val p = semGiro(x / largura, y / altura, giro)
            val coluna = (p.x * (quadro.width - 1)).toInt()
            val linha = (p.y * (quadro.height - 1)).toInt()
            return plano.buffer.get(linha * plano.rowStride + coluna * plano.pixelStride).toInt() and 0xFF
        }
    }

    private fun medirLuz(brilho: Brilho, malha: FaceMesh, caixa: Rect): LuzDoRosto? {
        val pontos = malha.allPoints
        val passo = caixa.width() * 0.03f
        fun lado(quais: IntArray): Float? {
            val valores = quais.flatMap { i ->
                val p = pontos[i].position
                (-1..1).flatMap { a -> (-1..1).mapNotNull { b -> brilho.em(p.x + a * passo, p.y + b * passo) } }
            }
            return if (valores.isEmpty()) null else valores.average().toFloat()
        }
        val direita = lado(LADO_DIREITO) ?: return null
        val esquerda = lado(LADO_ESQUERDO) ?: return null

        val noRosto = pontos.mapNotNull { brilho.em(it.position.x, it.position.y) }
        // Em volta da pessoa, da altura do queixo para cima, longe do cabelo.
        val volta = (0 until 24).flatMap { i ->
            (0 until 12).mapNotNull { j ->
                val x = brilho.largura * (i + 0.5f) / 24
                val y = caixa.bottom * (j + 0.5f) / 12
                val perto = x > caixa.left - caixa.width() * 0.4f && x < caixa.right + caixa.width() * 0.4f &&
                    y > caixa.top - caixa.height() * 0.5f
                if (perto) null else brilho.em(x, y)
            }
        }
        return LuzDoRosto(
            direita, esquerda,
            fundo = if (volta.size < 20) null else volta.average().toFloat(),
            estourado = noRosto.count { it > 245 } / noRosto.size.coerceAtLeast(1).toFloat(),
        )
    }

    private fun pontosDaMalha(malha: FaceMesh, largura: Float, altura: Float): FloatArray {
        val pontos = malha.allPoints
        return FloatArray(pontos.size * 2) { i ->
            val p = pontos[i / 2].position
            if (i % 2 == 0) p.x / largura else p.y / altura
        }
    }

    /** As ligacoes sao sempre as mesmas: calcula uma vez. */
    private fun ligacoesDaMalha(malha: FaceMesh): IntArray = ligacoes ?: malha.allTriangles
        .flatMap { t ->
            val (a, b, c) = t.allPoints.map { it.index }
            listOf(minOf(a, b) to maxOf(a, b), minOf(b, c) to maxOf(b, c), minOf(a, c) to maxOf(a, c))
        }
        .distinct().flatMap { listOf(it.first, it.second) }.toIntArray().also { ligacoes = it }

    private fun cronometrar(ms: Long) {
        tempoMs += ms
        mediaMs = if (mediaMs == 0f) ms.toFloat() else mediaMs + (ms - mediaMs) * 0.1f
        if (++quadros < 50) return
        Log.i("MeGuia", "Analise: ${tempoMs / quadros} ms por imagem")
        tempoMs = 0
        quadros = 0
    }

    /** So vale se pelo menos um ombro aparece mesmo: assim o detector nao inventa gente. */
    private fun Pose.corpo(largura: Float, altura: Float): Corpo? {
        val nariz = getPoseLandmark(PoseLandmark.NOSE) ?: return null
        val direito = getPoseLandmark(PoseLandmark.RIGHT_SHOULDER) ?: return null
        val esquerdo = getPoseLandmark(PoseLandmark.LEFT_SHOULDER) ?: return null
        if (maxOf(direito.inFrameLikelihood, esquerdo.inFrameLikelihood) < 0.7f) return null
        fun onde(marca: PoseLandmark) = Ponto(marca.position.x / largura, marca.position.y / altura)
        return Corpo(onde(nariz), onde(direito), onde(esquerdo))
    }

    /**
     * Quanto os ombros estao virados, em graus. O z e experimental no ML Kit:
     * vem em pixels como o x, e quanto menor, mais perto da camera.
     * So vale com os dois ombros dentro da imagem: no A54, com um ombro de fora, uma
     * pessoa de frente chegou a dar 42 graus.
     */
    private fun Pose.virado(larguraImagem: Float, altura: Float): Float? {
        val direito = getPoseLandmark(PoseLandmark.RIGHT_SHOULDER) ?: return null
        val esquerdo = getPoseLandmark(PoseLandmark.LEFT_SHOULDER) ?: return null
        if (ponto(PoseLandmark.RIGHT_SHOULDER, larguraImagem, altura) == null) return null
        if (ponto(PoseLandmark.LEFT_SHOULDER, larguraImagem, altura) == null) return null
        val largura = esquerdo.position3D.x - direito.position3D.x
        if (largura <= 0) return null
        // Virar para a propria esquerda traz o ombro direito para a frente.
        return Math.toDegrees(atan2(esquerdo.position3D.z - direito.position3D.z, largura).toDouble()).toFloat()
    }

    private fun Pose.ponto(tipo: Int, largura: Float, altura: Float): Ponto? {
        val marca = getPoseLandmark(tipo) ?: return null
        if (marca.inFrameLikelihood < 0.6f) return null
        val p = Ponto(marca.position.x / largura, marca.position.y / altura)
        return p.takeIf { it.x in 0f..1f && it.y in 0f..1f }
    }

    /** O pe mais baixo. O detector calcula onde ele esta mesmo quando ficou fora da imagem. */
    private fun Pose.pes(altura: Float): Float? = PES.mapNotNull { getPoseLandmark(it)?.position?.y }.maxOrNull()?.div(altura)

    fun fechar() {
        detectorRosto.close()
        if (usouLonge) detectorRostoLonge.close()
        detectorCorpo.close()
        detectorMalha.close()
    }

    private companion object {
        val PES = listOf(
            PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE, PoseLandmark.LEFT_HEEL,
            PoseLandmark.RIGHT_HEEL, PoseLandmark.LEFT_FOOT_INDEX, PoseLandmark.RIGHT_FOOT_INDEX,
        )
        const val LENTO_MS = 200f

        /** De uma orelha a outra, passando pelos olhos. */
        val LINHA_DO_ROSTO = listOf(
            PoseLandmark.RIGHT_EAR, PoseLandmark.RIGHT_EYE, PoseLandmark.NOSE,
            PoseLandmark.LEFT_EYE, PoseLandmark.LEFT_EAR,
        )

        /** Pontos da malha nas macas do rosto, dos dois lados da pessoa. */
        val LADO_DIREITO = intArrayOf(50, 101, 117)
        val LADO_ESQUERDO = intArrayOf(280, 330, 346)
    }
}