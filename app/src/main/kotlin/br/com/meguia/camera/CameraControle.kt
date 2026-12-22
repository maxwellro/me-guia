package br.com.meguia.camera

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.content.ContentValues
import android.media.MediaRecorder
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.os.SystemClock
import android.util.Range
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import br.com.meguia.orientacao.LuzDoRosto
import br.com.meguia.orientacao.Ponto
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.math.roundToInt

data class Ajuste(
    val frontal: Boolean, val foto: Boolean, val qualidade: Qualidade, val microfoneExterno: Boolean = false,
)

data class VideoPronto(
    val salvo: Boolean, val segundos: Long, val comSom: Boolean, val semEspaco: Boolean, val uri: Uri? = null,
)

/** Liga a camera, grava video e tira foto. Tudo vai para as pastas "Me Guia" da galeria. */
class CameraControle(
    private val tela: ComponentActivity,
    /** Troca quando o celular gira, porque a tela e montada de novo. */
    var visor: PreviewView,
    private val analisador: ImageAnalysis.Analyzer,
    /** Avisa as qualidades que esta camera aceita e a que ficou em uso. */
    private val aoLigar: (disponiveis: List<Qualidade>, emUso: Qualidade) -> Unit,
    private val aoFalhar: () -> Unit,
) {
    private val fila = Executors.newSingleThreadExecutor()
    private val principal = ContextCompat.getMainExecutor(tela)

    private var estadoAtual: LiveData<CameraState>? = null
    private var video: VideoCapture<Recorder>? = null
    private var foto: ImageCapture? = null
    private var gravacao: Recording? = null
    private var ligada: Camera? = null
    private var previaAtual: Preview? = null

    /** Meio do rosto usado para medir a luz, na imagem como sai do sensor. */
    private var medido: Ponto? = null

    /** Quanto clarear ou escurecer alem do automatico, em passos da camera. */
    private var claridade = 0
    private var ajustouMs = 0L

    /**
     * Alguns celulares aceitam imagem, analise e video juntos e depois nao mandam
     * imagem nenhuma, sem dar erro. 1: grava por etapas. 2: tambem deixa o
     * celular escolher o tamanho da imagem analisada.
     */
    var cuidado = 0

    private var luzAcesa = false

    /** A camera da frente costuma nao ter flash. */
    val temFlash get() = ligada?.cameraInfo?.hasFlashUnit() == true

    /** Luz continua, que serve para video e para foto. */
    fun acender(sim: Boolean) {
        luzAcesa = sim
        if (temFlash) ligada?.cameraControl?.enableTorch(sim)
    }

    /**
     * Alguns celulares nao conseguem gravar em 2K ou 4K e procurar o rosto ao
     * mesmo tempo. Neles, a camera orienta primeiro e troca para a gravacao na
     * hora de gravar. Guarda como refazer a ligacao em cada momento.
     */
    private var trocar: ((gravando: Boolean) -> Unit)? = null

    fun ligar(ajuste: Ajuste) {
        medido = null
        claridade = 0
        val pedido = ProcessCameraProvider.getInstance(tela)
        pedido.addListener({
            if (tela.isDestroyed) return@addListener
            try {
                conectar(pedido.get(), ajuste)
            } catch (erro: Exception) {
                Log.e("MeGuia", "Falha ao ligar a camera", erro)
                aoFalhar()
            }
        }, principal)
    }

    private fun conectar(provedor: ProcessCameraProvider, ajuste: Ajuste) {
        val lente = if (ajuste.frontal) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val aceitas = Recorder.getVideoCapabilities(
            provedor.getCameraInfo(lente), Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES
        ).getSupportedQualities(DynamicRange.SDR)
        val todas = Qualidade.entries.filter { it.video in aceitas }
        val disponiveis = todas.filter { it != Qualidade.MINIMA }.ifEmpty { todas }
        Log.i("MeGuia", "Camera ${if (ajuste.frontal) "frente" else "tras"} aceita $disponiveis")

        // Se o celular nao der conta da qualidade junto com a orientacao, tenta a de baixo.
        val tentativas = disponiveis.filter { it <= ajuste.qualidade }.reversed().ifEmpty { disponiveis.take(1) }
        for (qualidade in tentativas) {
            // Video com 30 imagens por segundo constantes fica mais fluido. Se nao der, deixa o celular escolher.
            for (fixo in if (ajuste.foto) listOf(false) else listOf(true, false)) {
                trocar = null
                val junto = (cuidado == 0 || ajuste.foto) && tentar {
                    juntar(provedor, lente, ajuste, qualidade, fixo, orientar = true, capturar = true)
                }
                val porEtapas = !junto && !ajuste.foto && tentar {
                    // Testa a gravacao sozinha antes de prometer a qualidade.
                    juntar(provedor, lente, ajuste, qualidade, fixo, orientar = false, capturar = true)
                    juntar(provedor, lente, ajuste, qualidade, fixo, orientar = true, capturar = false)
                    trocar = { gravando ->
                        juntar(provedor, lente, ajuste, qualidade, fixo, orientar = !gravando, capturar = gravando)
                    }
                }
                if (junto || porEtapas) {
                    Log.i("MeGuia", "Em uso: $qualidade, foto=${ajuste.foto}, porEtapas=$porEtapas, 30 fixo=$fixo")
                    aoLigar(disponiveis, qualidade)
                    return
                }
            }
            Log.w("MeGuia", "$qualidade nao funciona nesta camera")
        }
        aoFalhar()
    }

    private fun tentar(ligacao: () -> Unit): Boolean = try {
        ligacao()
        true
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun juntar(
        provedor: ProcessCameraProvider,
        lente: CameraSelector,
        ajuste: Ajuste,
        qualidade: Qualidade,
        fixo: Boolean,
        orientar: Boolean,
        capturar: Boolean,
    ) {
        val giro = ContextCompat.getDisplayOrDefault(tela).rotation
        val previa = Preview.Builder().setTargetRotation(giro).setResolutionSelector(tamanho(null)).build()
            .also { it.surfaceProvider = visor.surfaceProvider }
        // Imagem pequena para achar a pessoa depressa; nao muda a qualidade do video.
        val analise = if (!orientar) null else ImageAnalysis.Builder().setTargetRotation(giro)
            .apply { if (cuidado < 2) setResolutionSelector(tamanho(Size(640, 360))) }
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { it.setAnalyzer(fila, analisador) }

        video = null
        foto = null
        val captura: UseCase? = if (!capturar) {
            null
        } else if (ajuste.foto) {
            ImageCapture.Builder().setTargetRotation(giro)
                .setResolutionSelector(tamanho(qualidade.foto))
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build().also { foto = it }
        } else {
            val gravador = Recorder.Builder()
                .setVideoCapabilitiesSource(Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES)
                .setQualitySelector(QualitySelector.from(qualidade.video))
                // O som normal de video usa sempre o microfone do celular, mesmo com outro
                // ligado no cabo. O tipo MIC e o que da preferencia ao externo.
                .apply { if (ajuste.microfoneExterno) setAudioSource(MediaRecorder.AudioSource.MIC) }
                .build()
            VideoCapture.Builder(gravador).setTargetRotation(giro)
                .apply { if (fixo && TRINTA in provedor.getCameraInfo(lente).supportedFrameRateRanges) setTargetFrameRate(TRINTA) }
                .build().also { video = it }
        }

        provedor.unbindAll()
        val camera = provedor.bindToLifecycle(
            tela, lente, *listOfNotNull(previa, analise, captura).toTypedArray()
        )
        ligada = camera
        previaAtual = previa
        // Religar a camera apaga o flash.
        if (luzAcesa) acender(true)
        medirLuz()
        aplicarClaridade()
        estadoAtual?.removeObservers(tela)
        estadoAtual = camera.cameraInfo.cameraState.also { estado ->
            estado.observe(tela) {
                it.error?.let { erro ->
                    Log.w("MeGuia", "Camera com erro ${erro.code}")
                    aoFalhar()
                }
            }
        }
    }

    /**
     * Ajusta a claridade pelo rosto, e nao pela imagem toda. Sem isso, uma
     * janela atras da pessoa deixaria o rosto escuro. O ISO e a velocidade
     * continuam automaticos, porque muitos celulares nao deixam um programa
     * comum mexer neles, e o foco continua seguindo a pessoa.
     */
    fun olharRosto(noSensor: Ponto) {
        val antes = medido
        if (gravacao != null || (antes != null && hypot(antes.x - noSensor.x, antes.y - noSensor.y) < 0.08f)) return
        medido = noSensor
        medirLuz()
    }

    private fun medirLuz() {
        val camera = ligada ?: return
        val previa = previaAtual ?: return
        val rosto = medido ?: return
        try {
            val ponto = SurfaceOrientedMeteringPointFactory(1f, 1f, previa).createPoint(rosto.x, rosto.y, 0.2f)
            val acao = FocusMeteringAction.Builder(ponto, FocusMeteringAction.FLAG_AE).disableAutoCancel().build()
            if (camera.cameraInfo.isFocusMeteringSupported(acao)) camera.cameraControl.startFocusAndMetering(acao)
        } catch (erro: IllegalStateException) {
            Log.w("MeGuia", "Nao mediu a luz no rosto", erro)
        }
    }

    /**
     * Quando so o automatico nao basta, clareia ou escurece aos poucos pelo que
     * o scanner mediu no rosto. O limite e pequeno, para nao mudar o tom de pele
     * nem encher a imagem de ruido. Durante o video nao mexe.
     */
    fun ajustarClaridade(luz: LuzDoRosto) {
        val agora = SystemClock.elapsedRealtime()
        if (gravacao != null || agora - ajustouMs < 1500) return
        val estado = ligada?.cameraInfo?.exposureState ?: return
        if (!estado.isExposureCompensationSupported) return
        val porPasso = estado.exposureCompensationStep.toFloat()
        val passo = (0.3f / porPasso).roundToInt().coerceAtLeast(1)
        val limite = (0.7f / porPasso).roundToInt().coerceAtLeast(1)
        val nova = when {
            luz.estourado > 0.05f || luz.rosto > 160 -> claridade - passo
            luz.rosto < 95 -> claridade + passo
            else -> claridade
        }.coerceIn(
            maxOf(-limite, estado.exposureCompensationRange.lower), minOf(limite, estado.exposureCompensationRange.upper)
        )
        ajustouMs = agora
        if (nova == claridade) return
        claridade = nova
        aplicarClaridade()
        Log.i("MeGuia", "Claridade %+.1f, rosto em %.0f".format(nova * porPasso, luz.rosto))
    }

    private fun aplicarClaridade() {
        if (claridade != 0 || ajustouMs != 0L) ligada?.cameraControl?.setExposureCompensationIndex(claridade)
    }

    /** Durante o video a cor nao pode ir mudando sozinha: trava a que estava boa ao comecar. */
    @Suppress("DEPRECATION")
    @OptIn(ExperimentalCamera2Interop::class)
    private fun travarCor(travar: Boolean) {
        val camera = ligada ?: return
        try {
            val aceita = Camera2CameraInfo.from(camera.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE) == true
            if (!aceita) return
            val controle = Camera2CameraControl.from(camera.cameraControl)
            if (travar) {
                controle.setCaptureRequestOptions(
                    CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true).build()
                )
            } else {
                controle.clearCaptureRequestOptions()
            }
            Log.i("MeGuia", "Cor travada: $travar")
        } catch (erro: IllegalArgumentException) {
            Log.w("MeGuia", "Nao travou a cor", erro)
        }
    }

    /** Sempre 16:9, para a orientacao, o video e a foto terem o mesmo centro. */
    private fun tamanho(alvo: Size?): ResolutionSelector {
        val seletor = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
        if (alvo != null) {
            seletor.setResolutionStrategy(
                ResolutionStrategy(alvo, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
            )
        }
        return seletor.build()
    }

    /** Chamar enquanto a voz ainda fala, para a camera ja estar pronta no sinal. */
    fun prepararGravacao() = trocarPara(gravando = true)

    fun voltarAOrientar() = trocarPara(gravando = false)

    private fun trocarPara(gravando: Boolean) {
        val troca = trocar ?: return
        if (tela.isDestroyed) return
        if (!tentar { troca(gravando) }) aoFalhar()
    }

    /** A tela so chama depois de a pessoa permitir o microfone. */
    @SuppressLint("MissingPermission")
    fun gravar(aoAndar: (segundos: Long) -> Unit, aoTerminar: (VideoPronto) -> Unit): Boolean {
        val captura = video ?: return false
        val destino = MediaStoreOutputOptions
            .Builder(tela.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(ficha("video/mp4", "Movies/Me Guia"))
            .build()
        var comSom = false
        travarCor(true)
        gravacao = captura.output.prepareRecording(tela.applicationContext, destino)
            .withAudioEnabled()
            .start(principal) { evento ->
                val dados = evento.recordingStats
                if (dados.audioStats.audioState == AudioStats.AUDIO_STATE_ACTIVE) comSom = true
                val segundos = dados.recordedDurationNanos / 1_000_000_000
                if (evento is VideoRecordEvent.Finalize) {
                    gravacao = null
                    travarCor(false)
                    Log.i("MeGuia", "Video: erro=${evento.error} segundos=$segundos som=$comSom")
                    // Nestes casos a gravacao parou antes, mas o que foi gravado esta salvo.
                    val salvo = dados.numBytesRecorded > 0 && evento.error in listOf(
                        VideoRecordEvent.Finalize.ERROR_NONE,
                        VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE,
                        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE,
                        VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
                    )
                    val semEspaco = evento.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE
                    aoTerminar(VideoPronto(salvo, segundos, comSom, semEspaco, evento.outputResults.outputUri))
                } else {
                    aoAndar(segundos)
                }
            }
        return true
    }

    /** Devolve falso se nao havia nada gravando. */
    fun parar(): Boolean {
        val atual = gravacao ?: return false
        atual.stop()
        return true
    }

    /** [aoClicar] roda no instante em que a imagem e capturada. */
    fun tirarFoto(aoClicar: () -> Unit, aoTerminar: (salva: Boolean) -> Unit) {
        val captura = foto ?: return aoTerminar(false)
        val destino = ImageCapture.OutputFileOptions.Builder(
            tela.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            ficha("image/jpeg", "Pictures/Me Guia"),
        ).build()
        captura.takePicture(destino, principal, object : ImageCapture.OnImageSavedCallback {
            override fun onCaptureStarted() = aoClicar()
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = aoTerminar(true)
            override fun onError(exception: ImageCaptureException) {
                Log.e("MeGuia", "Falha na foto", exception)
                aoTerminar(false)
            }
        })
    }

    private fun ficha(tipo: String, pasta: String) = ContentValues().apply {
        val hora = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        put(MediaStore.MediaColumns.DISPLAY_NAME, "MeGuia_$hora")
        put(MediaStore.MediaColumns.MIME_TYPE, tipo)
        put(MediaStore.MediaColumns.RELATIVE_PATH, pasta)
    }

    fun fechar() = fila.shutdown()

    private companion object {
        val TRINTA = Range(30, 30)
    }
}
