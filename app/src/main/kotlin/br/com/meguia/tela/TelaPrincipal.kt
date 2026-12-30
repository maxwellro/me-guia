package br.com.meguia.tela

import android.Manifest
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.text.SpannableString
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import br.com.meguia.BuildConfig
import br.com.meguia.R
import br.com.meguia.atualizacao.Atualizador
import br.com.meguia.atualizacao.Versao
import br.com.meguia.camera.Ajuste
import br.com.meguia.camera.CameraControle
import br.com.meguia.camera.Disparo
import br.com.meguia.camera.Microfone
import br.com.meguia.camera.Otg
import br.com.meguia.camera.Qualidade
import br.com.meguia.camera.Sinal
import br.com.meguia.camera.VideoPronto
import br.com.meguia.doacao.Doacao
import br.com.meguia.edicao.Andamento
import br.com.meguia.edicao.Conferencia
import br.com.meguia.edicao.Editor
import br.com.meguia.edicao.Musica
import br.com.meguia.edicao.Pasta
import br.com.meguia.edicao.Pastas
import br.com.meguia.edicao.Previa
import br.com.meguia.edicao.SaiuDoLugar
import br.com.meguia.edicao.VideoEditado
import br.com.meguia.edicao.musicaDoArquivo
import br.com.meguia.edicao.musicasDoCelular
import br.com.meguia.orientacao.AvaliadorDeLuz
import br.com.meguia.orientacao.Corpo
import br.com.meguia.orientacao.DicaDeLuz
import br.com.meguia.orientacao.Enquadre
import br.com.meguia.orientacao.Escuro
import br.com.meguia.orientacao.LuzDoRosto
import br.com.meguia.orientacao.Narrador
import br.com.meguia.orientacao.Nivel
import br.com.meguia.orientacao.Orientacao
import br.com.meguia.orientacao.Orientador
import br.com.meguia.orientacao.Pessoa
import br.com.meguia.orientacao.SensorDeLuz
import br.com.meguia.orientacao.fraseNoLugar
import br.com.meguia.rosto.DetectorDePessoa
import br.com.meguia.rosto.Marcas
import br.com.meguia.voz.Bipe
import br.com.meguia.sugestao.Ditado
import br.com.meguia.sugestao.Sugestao
import br.com.meguia.voz.Comando
import br.com.meguia.voz.Ouvinte
import br.com.meguia.voz.Sinais
import br.com.meguia.voz.Vez
import br.com.meguia.voz.LeitorDeTela
import br.com.meguia.voz.Voz
import java.io.File
import java.util.concurrent.Executors

class TelaPrincipal : ComponentActivity() {

    /** PREPARANDO: a voz confirma o pedido. CONTANDO: tres segundos de bipes. Depois, silencio. */
    private enum class Estado { ORIENTANDO, PREPARANDO, CONTANDO, GRAVANDO, SALVANDO }

    private var orientador = Orientador()
    private val narrador = Narrador()
    private val vez = Vez()
    private val avaliador = AvaliadorDeLuz()
    private val relogio = Handler(Looper.getMainLooper())
    private val memoria by lazy { getSharedPreferences("ajustes", Context.MODE_PRIVATE) }

    private lateinit var situacao: TextView
    private lateinit var linhas: LinhasView
    private lateinit var botaoCamera: Button
    private lateinit var botaoModo: Button
    private lateinit var botaoQualidade: Button
    private lateinit var botaoUso: Button
    private lateinit var botaoDoacao: ImageButton
    private lateinit var botaoEnquadre: Button
    private lateinit var botaoPausar: ImageButton
    private lateinit var botaoFlash: Button
    private lateinit var botaoSugestao: ImageButton
    private lateinit var botaoAtualizar: ImageButton
    private lateinit var botaoPrincipal: Button

    private lateinit var detector: DetectorDePessoa
    private lateinit var camera: CameraControle
    private lateinit var nivel: Nivel
    private lateinit var voz: Voz
    private lateinit var bipe: Bipe
    private lateinit var sinais: Sinais
    private lateinit var ouvinte: Ouvinte
    private lateinit var leitor: LeitorDeTela
    private lateinit var toque: Toque
    private lateinit var microfone: Microfone

    private var estado = Estado.ORIENTANDO
    private var frontal = true
    private var foto = false

    /** Selfie: o celular na mao ou no pau de selfie. Falso e o tripe. */
    private var naMao = false
    private var enquadre = Enquadre.MEIO_CORPO

    /** A pergunta "selfie ou tripe?" e feita uma vez a cada abertura. */
    private var perguntouUso = false
    private var ultimoDisparoMs: Long? = null
    private var qualidade: Qualidade? = null
    private var emUso = Qualidade.MEDIA
    private var disponiveis = emptyList<Qualidade>()

    private var visivel = false
    private var pausado = false
    private var cameraLigada = false
    private var cameraFalhou = false
    private var perguntando = false
    private var ultimaImagemMs = 0L
    private var jaViuImagem = false
    private var esperarAteMs = 0L
    private var prepararDesdeMs = 0L
    private var registroMs = 0L
    private var analiseMs = 0L
    private var vezesGirar = 0

    /** Quanto tempo do video a pessoa ficou cortada ou fora da imagem. */
    private var foraMs = 0L
    private var anterior: Orientacao? = null
    private var dizendoComando = false

    /** A frase em andamento e uma orientacao: se a pessoa chegar ao lugar, pode ser cortada. */
    private var dizendoOrientacao = false

    /** O som da propria voz ainda pode estar saindo: o ouvido espera um pouco. */
    private var ouvirDesdeMs = 0L
    private var pergunta: AlertDialog? = null

    /** Frase para dizer assim que der, antes de voltar a orientar. */
    private var recado: String? = null

    /** Aviso que esta sendo falado. As orientacoes nao entram aqui: antigas, elas atrapalham. */
    private var emAndamento: String? = null

    /** Aviso que o TalkBack interrompeu, para dizer quando ele terminar. */
    private var adiada: String? = null

    /** Ultima dica de luz falada, para so falar de novo quando mudar. */
    private var dicaDita: DicaDeLuz? = null
    private var dicaDitaMs = 0L

    /** A iluminacao e dita uma vez, antes de orientar a posicao. */
    private var disseLuz = false
    private var rostoDesdeMs = 0L

    /** Se a camera foi ligada contando com o microfone externo. */
    private var externoNaCamera = false
    private var sinal: Sinal? = null
    private var avisouExterno = false
    private var testesDoMicrofone = 0
    private var proximoTesteMs = 0L

    /** Na camera sem flash, quem ilumina e a tela branca. */
    private var flash = false
    private var ofereceuFlash = false

    private val precisaOtg = Otg.precisa(Build.MANUFACTURER, Build.BRAND)
    private var lembrouOtg = false
    private val escuro = Escuro()
    private lateinit var sensorDeLuz: SensorDeLuz

    /** Percebe a pessoa se levantando no fim do video. */
    private val lugar = SaiuDoLugar()
    private var saiuHaMs: Long? = null

    /** Video que acabou de ser gravado, enquanto se escolhe a trilha. */
    private var videoNovo: Uri? = null
    private var aoResponder: ((Boolean) -> Unit)? = null
    private var prazoDaResposta: Long? = null

    /** Falso quando o "nao" veio do silencio ou do botao de voltar, e nao da pessoa. */
    private var respostaClara = true
    private var disseMs = 0L
    private val oficina = Executors.newSingleThreadExecutor()
    private val andamento = Andamento()
    private val baixando = Andamento(fazendo = "baixando")
    private val atualizador by lazy { Atualizador(applicationContext) }

    /** Versao mais nova do que a instalada, quando existe. */
    private var versaoNova: String? = null
    private var ofereceuVersao = false
    private var atualizando = false
    private var procurandoVersao = false
    private var pediuVersao = false
    private var procurouVersaoMs = -1L

    @Volatile
    private var porcento = 0

    /** O video esta sendo preparado com a trilha ou cortado. A tela pode virar. */
    private var editando = false

    /** Como a tela e a camera estao montadas agora, para saber quando o celular girou. */
    private var deitadoNaTela = false
    private var rotacaoDaTela = 0
    private var girouMs = 0L
    private var arrumarLista: (() -> Unit)? = null

    private var sugestao: Sugestao? = null
    private var ditado: Ditado? = null
    private var pararSugestao: (() -> Unit)? = null

    /** Musica que esta sendo ouvida na lista de trilhas. */
    private var previa: Previa? = null
    private var explicarLista = false
    private var listaDesdeMs = 0L

    private val pedirMusicas = registerForActivityResult(ActivityResultContracts.RequestPermission()) { permitiu ->
        // Sem a permissao ainda da para escolher pela tela de arquivos do Android.
        if (permitiu) listarMusicas() else procurarMusica()
    }
    private val escolherArquivo = registerForActivityResult(ActivityResultContracts.OpenDocument(), ::aoEscolherArquivo)

    private val pedirCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { permitiu ->
        if (permitiu) ligarCamera() else avisarSemCamera()
    }
    private val pedirVozDaSugestao = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Sem o microfone ainda da para escrever.
        abrirSugestao()
    }

    /** Na abertura pede a camera e o microfone de uma vez. */
    private val pedirTudo = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (temPermissao(Manifest.permission.CAMERA)) ligarCamera() else avisarSemCamera()
    }
    private val pedirMicrofone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { permitiu ->
        if (permitiu) preparar()
        else recado = "Sem o microfone, o vídeo sairia sem som. Toque de novo no botão grande para permitir."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        montarTela()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_MUSIC

        frontal = memoria.getBoolean("frontal", true)
        foto = memoria.getBoolean("foto", false)
        naMao = memoria.getBoolean("naMao", false)
        enquadre = Enquadre.doNome(memoria.getString("enquadre", null))
        // Girar a tela ou voltar depois de o Android fechar o programa nao e abrir de novo.
        perguntouUso = savedInstanceState != null
        qualidade = Qualidade.entries.find { it.name == memoria.getString("qualidade", null) }

        nivel = Nivel(this)
        sensorDeLuz = SensorDeLuz(this)
        microfone = Microfone(this)
        bipe = Bipe()
        sinais = Sinais()
        ouvinte = Ouvinte(this, ::avisarSemComando, ::avisarInternet, ::aoOuvirComando)
        ouvinte.aoFalar = { comecou ->
            val agora = SystemClock.elapsedRealtime()
            if (comecou) vez.comecouAFalar(agora) else vez.parouDeFalar(agora)
        }
        if (!ouvinte.disponivel) avisarSemComando()
        if (savedInstanceState == null) contarPreparoAnterior()
        leitor = LeitorDeTela(this, { voz.falando }, ::aoLeitorFalar) { soAVoz }
        toque = Toque({ soAVoz }, ::aoPassarODedo)
        acompanhar(window, principal = true)
        voz = Voz(this, reserva = { leitor.dizer(situacao, it) }) { funcionou ->
            if (!funcionou) {
                situacao.text = SEM_VOZ
                leitor.dizer(situacao, SEM_VOZ)
            }
        }
        detector = DetectorDePessoa(::aoAnalisar)
        aplicarEnquadre()
        camera = CameraControle(this, findViewById(R.id.imagem), detector, ::aoLigarCamera) { cameraFalhou = true }

        // Ao girar a tela a camera ja estava pronta: nao precisa saudar de novo.
        if (savedInstanceState == null) {
            recado = listOfNotNull("Câmera pronta. Procurando seu rosto.", recado).joinToString(" ")
            contarDaSugestao()
        } else {
            pausado = savedInstanceState.getBoolean("pausado")
            avisouExterno = savedInstanceState.getBoolean("avisouExterno")
            sinal = if (avisouExterno) Sinal.COM_SOM else null
            videoNovo = savedInstanceState.getString("videoNovo")?.let(Uri::parse)
            saiuHaMs = savedInstanceState.getLong("saiuHaMs", -1).takeIf { it >= 0 }
        }
        mostrarBotoes()
        if (memoria.getBoolean("explicouPermissoes", false)) pedirPermissoes() else explicarPermissoes()
    }

    /** Antes de o Android pedir as permissoes, diz para que elas servem. */
    private fun explicarPermissoes() {
        perguntando = true
        val janela = AlertDialog.Builder(this)
            .setTitle(R.string.antes_de_comecar)
            .setMessage(PARA_QUE_SERVE)
            .setCancelable(false)
            .setPositiveButton(R.string.continuar_inicio) { _, _ ->
                memoria.edit { putBoolean("explicouPermissoes", true) }
                voz.calar()
                perguntando = false
                pedirPermissoes()
            }
            .show()
        pergunta = janela
        acompanhar(janela.window)
        val desdeMs = SystemClock.elapsedRealtime()
        val falar = object : Runnable {
            override fun run() {
                if (!janela.isShowing) return
                // O leitor de tela diz o titulo primeiro.
                if (visivel && voz.respondeu && !leitor.ocupado && SystemClock.elapsedRealtime() - desdeMs > 1500) {
                    falarNaLista(PARA_QUE_SERVE)
                } else {
                    relogio.postDelayed(this, 150)
                }
            }
        }
        relogio.postDelayed(falar, 150)
    }

    private fun pedirPermissoes() {
        if (temPermissao(Manifest.permission.CAMERA)) ligarCamera()
        val pedidos = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).filterNot(::temPermissao)
        if (Manifest.permission.CAMERA in pedidos || (pedidos.isNotEmpty() && !memoria.getBoolean("pediuMicrofone", false))) {
            memoria.edit { putBoolean("pediuMicrofone", true) }
            pedirTudo.launch(pedidos.toTypedArray())
        }
    }

    /** Diz uma vez so, na primeira vez que o programa descobre isso neste celular. */
    private fun avisarSemComando() {
        if (memoria.getBoolean("avisouSemComando", false)) return
        memoria.edit { putBoolean("avisouSemComando", true) }
        juntarRecado("O comando de voz não funciona neste celular. Use o botão grande, embaixo na tela.")
    }

    /** So nas primeiras aberturas, para nao cansar. */
    private fun contarDaSugestao() {
        val aberturas = memoria.getInt("aberturas", 0)
        if (aberturas >= 3) return
        memoria.edit { putInt("aberturas", aberturas + 1) }
        juntarRecado(
            "Este aplicativo ainda está em desenvolvimento. Se você notar algum erro ou quiser mudar alguma coisa, " +
                "toque em Caixa de sugestão, ou diga: caixa de sugestão."
        )
    }

    private fun pedirSugestao() {
        if (temPermissao(Manifest.permission.RECORD_AUDIO)) abrirSugestao()
        else pedirVozDaSugestao.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun abrirSugestao() {
        if (perguntando || isFinishing || estado != Estado.ORIENTANDO) return
        perguntando = true
        recado = null
        adiada = null
        ouvinte.desligar()
        microfone.cancelarTeste()
        voz.calar()
        val construtor = AlertDialog.Builder(this)
        val tela = LayoutInflater.from(construtor.context).inflate(R.layout.caixa_sugestao, null)
        val campo = tela.findViewById<EditText>(R.id.textoSugestao)
        val falar = tela.findViewById<Button>(R.id.gravarSugestao)
        val ouvir = tela.findViewById<Button>(R.id.ouvirSugestao)
        val janela = construtor
            .setTitle(R.string.caixa_sugestao)
            .setView(tela)
            .setPositiveButton(R.string.enviar_sugestao, null)
            .setNegativeButton(R.string.fechar_sugestao, null)
            .show()
        pergunta = janela
        acompanhar(janela.window)
        val enviar = janela.getButton(AlertDialog.BUTTON_POSITIVE)
        val caixa = Sugestao(this)
        // Vai comecar a ouvir: so falta o bipe e o leitor de tela terminar.
        var comecando = false
        var enviando = false
        var frase: String? = COMO_SUGERIR + if (Sugestao.vaiDireto) SUGESTAO_DIRETA else SUGESTAO_WHATSAPP
        var desdeMs = SystemClock.elapsedRealtime()

        fun texto() = campo.text.toString().trim()

        fun falarDepois(oque: String) {
            frase = oque
            desdeMs = SystemClock.elapsedRealtime()
        }

        fun arrumar() {
            val ouvindo = comecando || ditado != null
            falar.isEnabled = !enviando
            falar.setText(if (ouvindo) R.string.parar_sugestao else R.string.gravar_sugestao)
            campo.isEnabled = !ouvindo && !enviando
            val temTexto = texto().length >= 3 && !ouvindo && !enviando
            ouvir.isEnabled = temTexto
            enviar.isEnabled = temTexto
        }

        fun aoDitar(dito: String, falhou: Boolean) {
            ditado = null
            sinais.contar(0)
            if (dito.isNotEmpty()) campo.setText(dito)
            arrumar()
            falarDepois(
                when {
                    dito.isNotEmpty() -> "Entendi assim: $dito. Se estiver certo, toque em Enviar. Se não, toque em Falar sugestão e fale de novo."
                    falhou -> "Não consegui escrever o que você falou. Tente de novo ou escreva no campo de texto."
                    else -> "Não ouvi nada. Tente de novo."
                }
            )
        }

        fun parar() {
            comecando = false
            ditado?.parar()
            arrumar()
        }
        sugestao = caixa
        pararSugestao = ::parar
        arrumar()
        campo.doAfterTextChanged { arrumar() }

        val comecar = object : Runnable {
            override fun run() {
                if (sugestao !== caixa || !comecando) return
                // O leitor de tela diz o nome novo do botao: isso nao pode entrar no texto.
                if (leitor.ocupado && SystemClock.elapsedRealtime() - desdeMs < 4000) {
                    relogio.postDelayed(this, 100)
                    return
                }
                sinais.contar(3)
                relogio.postDelayed({
                    if (sugestao === caixa && comecando && ditado == null) {
                        comecando = false
                        ditado = Ditado(this@TelaPrincipal, ouvinte.caminhosDaqui(), ::aoDitar).also { it.comecar() }
                        arrumar()
                    }
                }, 500)
            }
        }
        falar.setOnClickListener {
            if (comecando || ditado != null) {
                parar()
            } else if (!temPermissao(Manifest.permission.RECORD_AUDIO)) {
                falarDepois("Sem o microfone, escreva a sugestão no campo de texto.")
            } else {
                voz.calar()
                frase = null
                comecando = true
                desdeMs = SystemClock.elapsedRealtime()
                arrumar()
                relogio.removeCallbacks(comecar)
                relogio.postDelayed(comecar, 700)
            }
        }
        ouvir.setOnClickListener { falarDepois(texto()) }
        enviar.setOnClickListener {
            if (Sugestao.vaiDireto) {
                enviando = true
                arrumar()
                falarDepois("Enviando. Aguarde.")
                caixa.mandarDireto(texto()) { foi ->
                    enviando = false
                    if (sugestao !== caixa) {
                        // A pessoa fechou a caixa antes de terminar.
                        if (!isDestroyed) juntarRecado(if (foi) "Sugestão enviada. Obrigado." else "A sugestão não foi enviada.")
                    } else if (foi) {
                        janela.dismiss()
                        recado = "Sugestão enviada. Obrigado."
                    } else {
                        arrumar()
                        falarDepois("Não consegui enviar. Confira a internet e toque em Enviar de novo. O texto continua aqui.")
                    }
                }
            } else if (caixa.abrirWhatsApp(texto())) {
                janela.dismiss()
                recado = "De volta ao Me Guia. A sugestão só foi enviada se você tocou em enviar no WhatsApp."
            } else {
                falarDepois("Não achei um programa para enviar.")
            }
        }
        janela.setOnDismissListener {
            ditado?.cancelar()
            ditado = null
            sugestao = null
            pararSugestao = null
            voz.calar()
            perguntando = false
            esperarAteMs = SystemClock.elapsedRealtime() + if (leitor.ligado) 1500 else 300
            recomecarOrientacao()
        }
        val falando = object : Runnable {
            override fun run() {
                if (sugestao !== caixa) return
                relogio.postDelayed(this, 150)
                val oque = frase ?: return
                if (!visivel || leitor.ocupado || voz.falando || SystemClock.elapsedRealtime() - desdeMs < 1000) return
                frase = null
                falarNaLista(oque)
            }
        }
        relogio.postDelayed(falando, 150)
    }

    private fun avisarInternet() {
        if (memoria.getBoolean("avisouInternet", false)) return
        memoria.edit { putBoolean("avisouInternet", true) }
        juntarRecado("Neste celular, o comando de voz pode usar a internet.")
    }

    /** Se o celular fechou o programa no meio do preparo, a pessoa ficaria sem saber o que houve com o video. */
    private fun contarPreparoAnterior() {
        val preparo = memoria.getString("preparo", null) ?: return
        if (preparando) return
        memoria.edit { remove("preparo") }
        juntarRecado(
            if (preparo == "pronto") "O último vídeo terminou de ser preparado e está salvo."
            else "O preparo do último vídeo foi interrompido. O vídeo original está salvo."
        )
    }

    /** Monta os botoes no arranjo certo para o celular em pe ou deitado. */
    private fun montarTela() {
        deitadoNaTela = deitado
        rotacaoDaTela = rotacao
        setContentView(R.layout.tela_principal)
        // Android 15 em diante desenha por baixo das barras do sistema.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(R.id.raiz)) { raiz, medidas ->
            val barras = medidas.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            raiz.updatePadding(barras.left, barras.top, barras.right, barras.bottom)
            WindowInsetsCompat.CONSUMED
        }
        situacao = findViewById(R.id.situacao)
        linhas = findViewById(R.id.linhas)
        botaoCamera = findViewById(R.id.botaoCamera)
        botaoModo = findViewById(R.id.botaoModo)
        botaoQualidade = findViewById(R.id.botaoQualidade)
        botaoUso = findViewById(R.id.botaoUso)
        botaoDoacao = findViewById(R.id.botaoDoacao)
        botaoEnquadre = findViewById(R.id.botaoEnquadre)
        botaoPausar = findViewById(R.id.botaoPausar)
        botaoFlash = findViewById(R.id.botaoFlash)
        botaoSugestao = findViewById(R.id.botaoSugestao)
        botaoAtualizar = findViewById(R.id.botaoAtualizar)
        botaoPrincipal = findViewById(R.id.botaoPrincipal)
        botaoCamera.setOnClickListener { trocarCamera() }
        botaoModo.setOnClickListener { trocarModo() }
        botaoUso.setOnClickListener { mudarUso(!naMao) }
        botaoDoacao.setOnClickListener { abrirDoacao() }
        botaoEnquadre.setOnClickListener { mudarEnquadre(enquadre.proximo()) }
        botaoQualidade.setOnClickListener { perguntarQualidade() }
        botaoPausar.setOnClickListener { pausarOuContinuar() }
        botaoFlash.setOnClickListener { mudarFlash(!flash) }
        botaoSugestao.setOnClickListener { pedirSugestao() }
        botaoAtualizar.setOnClickListener { if (versaoNova != null) atualizar() else procurarVersao(aPedido = true) }
        botaoPrincipal.setOnClickListener { aoTocarPrincipal() }
        findViewById<PreviewView>(R.id.imagem).scaleType = PreviewView.ScaleType.FIT_CENTER
    }

    private val deitado get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private val rotacao get() = ContextCompat.getDisplayOrDefault(this).rotation

    override fun onConfigurationChanged(nova: Configuration) {
        super.onConfigurationChanged(nova)
        // A janela da pergunta ja gira sozinha. So a lista de trilhas muda de arranjo.
        arrumarLista?.invoke()
    }

    /**
     * Acompanha o giro do celular. A pergunta aberta cobre a tela, entao a parte
     * de tras espera ela fechar. Com a contagem ou o video em andamento a tela
     * fica travada, porque virar a camera cortaria a gravacao.
     */
    private fun acompanharGiro(agora: Long, ja: Boolean = false) {
        if (deitado == deitadoNaTela && rotacao == rotacaoDaTela) {
            girouMs = 0
            return
        }
        if (perguntando || (estado != Estado.ORIENTANDO && !editando)) return
        // Espera a pessoa terminar de virar o celular.
        if (girouMs == 0L) girouMs = agora
        if (!ja && agora - girouMs < 300) return
        girouMs = 0
        val virou = deitado != deitadoNaTela
        rotacaoDaTela = rotacao
        if (virou) {
            val texto = situacao.text
            montarTela()
            situacao.text = texto
            camera.visor = findViewById(R.id.imagem)
            mostrarBotoes()
            // Confirma para quem nao ve em que posicao ficou.
            if (!editando) juntarRecado(if (deitado) "Celular deitado." else "Celular em pé.")
        }
        Log.i("MeGuia", "Tela virou: deitado=$deitado rotacao=$rotacaoDaTela")
        disseLuz = false
        rostoDesdeMs = 0
        recomecarOrientacao()
        if (cameraLigada) ligarCamera()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("pausado", pausado)
        outState.putBoolean("perguntouUso", perguntouUso)
        outState.putBoolean("avisouExterno", avisouExterno)
        // A tela de arquivos pode fazer o Android fechar esta enquanto a pessoa escolhe.
        outState.putString("videoNovo", videoNovo?.toString())
        outState.putLong("saiuHaMs", saiuHaMs ?: -1)
    }

    override fun onStart() {
        super.onStart()
        visivel = true
        nivel.ligar()
        sensorDeLuz.ligar()
        ofereceuFlash = false
        // Nao so ao abrir do zero: o aplicativo costuma ficar aberto por horas, e a versao nova sai nesse meio tempo.
        if (procurouVersaoMs < 0 || SystemClock.elapsedRealtime() - procurouVersaoMs > 5 * 60_000) procurarVersao(aPedido = false)
        leitor.ligar()
        toque.dica = COMO_ATIVAR.takeIf { memoria.getInt("dicasDeToque", 0) < DICAS_DE_TOQUE }
        toque.aplicar()
        microfone.ligar()
        testesDoMicrofone = 0
        recomecarOrientacao()
        ultimaImagemMs = SystemClock.elapsedRealtime()
        // O TalkBack le o nome do programa ao abrir. Espera ele terminar.
        esperarAteMs = ultimaImagemMs + if (leitor.ligado) 2500 else 500
        // A pessoa pode ter liberado a camera nos Ajustes e voltado.
        if (!cameraLigada && memoria.getBoolean("explicouPermissoes", false) && temPermissao(Manifest.permission.CAMERA)) ligarCamera()
        relogio.post(ciclo)
    }

    override fun onStop() {
        visivel = false
        relogio.removeCallbacks(ciclo)
        nivel.desligar()
        sensorDeLuz.desligar()
        // Nao deixa a luz acesa para quem nao ve que ela ficou.
        if (flash) apagarFlash()
        leitor.desligar()
        microfone.desligar()
        // Ao voltar para o programa, confirma o microfone de novo. So girar a tela nao conta.
        if (!isChangingConfigurations) avisouExterno = false
        adiada = null
        ouvinte.desligar()
        previa?.pausar()
        pararSugestao?.invoke()
        voz.calar()
        // Sair do programa encerra e salva o que ja foi gravado.
        if (estado == Estado.GRAVANDO) pararGravacao()
        if (estado == Estado.PREPARANDO || estado == Estado.CONTANDO) cancelar()
        super.onStop()
    }

    override fun onDestroy() {
        // Sem o ouvinte, fechar a janela aqui nao conta como resposta.
        pergunta?.setOnDismissListener(null)
        ditado?.cancelar()
        pergunta?.dismiss()
        fecharPrevia()
        relogio.removeCallbacksAndMessages(null)
        atualizador.fechar()
        camera.fechar()
        detector.fechar()
        // O video que estiver sendo preparado termina mesmo assim.
        oficina.shutdown()
        voz.fechar()
        bipe.fechar()
        sinais.fechar()
        ouvinte.desligar()
        super.onDestroy()
    }

    // ---------- Camera e ajustes ----------

    private fun ligarCamera() {
        cameraLigada = true
        ultimaImagemMs = SystemClock.elapsedRealtime()
        linhas.mostrar(null, frontal, false)
        externoNaCamera = microfone.conectado
        camera.ligar(Ajuste(frontal, foto, qualidade ?: Qualidade.MEDIA, externoNaCamera))
        mostrarBotoes()
    }

    private fun aoLigarCamera(aceitas: List<Qualidade>, usada: Qualidade) {
        disponiveis = aceitas
        emUso = usada
        mostrarBotoes()
        // O comando de voz trocou de foto para video: a contagem ja esta andando.
        if (!foto && (estado == Estado.PREPARANDO || estado == Estado.CONTANDO)) camera.prepararGravacao()
        val pedida = qualidade
        if (pedida == null) {
            perguntarQualidade()
        } else if (usada != pedida) {
            val aviso = "A qualidade ${pedida.nome}, não funciona nesta câmera. Usando ${usada.nome}."
            recado = listOfNotNull(recado, aviso).joinToString(" ")
        }
    }

    private fun trocarCamera() {
        if (flash) apagarFlash()
        ofereceuFlash = false
        frontal = !frontal
        disseLuz = false
        rostoDesdeMs = 0
        memoria.edit { putBoolean("frontal", frontal) }
        recomecarOrientacao()
        recado = if (frontal) "Câmera da frente." else "Câmera de trás."
        ligarCamera()
    }

    private fun apagarFlash() {
        flash = false
        camera.acender(false)
        mostrarBotoes()
    }

    private fun mudarFlash(ligar: Boolean) {
        val mudou = flash != ligar
        flash = ligar
        ofereceuFlash = true
        camera.acender(ligar)
        mostrarBotoes()
        Log.i("MeGuia", "Flash: $ligar, da camera=${camera.temFlash}, lux=${sensorDeLuz.lux}")
        // A luz mudou: mede o rosto de novo.
        if (mudou) avaliador.reiniciar()
        juntarRecado(
            when {
                !mudou -> if (ligar) "O flash já está ligado." else "O flash já está desligado."
                !ligar -> "Flash desligado."
                camera.temFlash -> "Flash ligado. Para desligar, diga: desligar o flash."
                else -> "Flash ligado. A tela ficou branca para iluminar seu rosto. Para desligar, diga: desligar o flash."
            }
        )
    }

    private fun oferecerFlash() {
        ofereceuFlash = true
        Log.i("MeGuia", "Escuro: lux=${sensorDeLuz.lux} imagem=${detector.claridade} rosto=${avaliador.luz?.rosto}")
        perguntar(R.string.pergunta_flash, "Está escuro. Quer ligar o flash?", prazoMs = 20_000) { sim ->
            perguntando = false
            if (sim) mudarFlash(true) else juntarRecado("Certo, sem flash.")
        }
    }

    /** As medidas mudam com o jeito de usar e com o enquadramento escolhido. */
    private fun aplicarEnquadre() {
        orientador = Orientador(Enquadre.medidas(naMao, enquadre))
        detector.longe = !naMao && enquadre == Enquadre.CORPO_INTEIRO
    }

    private fun mudarUso(selfie: Boolean, dizerQual: Boolean = true) {
        naMao = selfie
        memoria.edit { putBoolean("naMao", naMao) }
        aplicarEnquadre()
        recomecarOrientacao()
        mostrarBotoes()
        if (!dizerQual) return
        // A explicacao comprida so nas primeiras vezes.
        val vezes = memoria.getInt("explicouSelfie", 0)
        val explicar = selfie && vezes < 3
        if (explicar) memoria.edit { putInt("explicouSelfie", vezes + 1) }
        juntarRecado(
            when {
                explicar -> "Selfie. $COMO_DISPARAR"
                selfie -> "Selfie."
                else -> "Tripé."
            }
        )
    }

    private fun mudarEnquadre(novo: Enquadre, dizerQual: Boolean = true) {
        enquadre = novo
        memoria.edit { putString("enquadre", novo.name) }
        aplicarEnquadre()
        recomecarOrientacao()
        mostrarBotoes()
        if (dizerQual) recado = novo.aviso
    }

    /** Uma vez a cada abertura, e curta. Sem resposta, fica como estava da ultima vez. */
    private fun perguntarUso() {
        perguntouUso = true
        perguntar(
            R.string.pergunta_uso, "Selfie ou tripé?", prazoMs = 20_000,
            sim = R.string.selfie, nao = R.string.tripe, uso = true,
        ) { selfie ->
            perguntando = false
            Log.i("MeGuia", "Selfie: $selfie, resposta clara: $respostaClara")
            val antes = recado
            recado = null
            if (respostaClara) mudarUso(selfie) else juntarRecado(if (naMao) "Fico na selfie." else "Fico no tripé.")
            // O que ja estava para ser dito vem depois da resposta.
            antes?.let(::juntarRecado)
        }
    }

    private fun trocarModo() {
        foto = !foto
        memoria.edit { putBoolean("foto", foto) }
        recado = if (foto) "Modo foto." else "Modo vídeo."
        ligarCamera()
    }

    private fun perguntarQualidade() {
        if (perguntando || disponiveis.isEmpty() || isFinishing) return
        perguntando = true
        ouvinte.desligar()
        voz.calar()
        // Da maior para a menor, com a explicacao de quanto ocupa.
        val opcoes = disponiveis.reversed()
        pergunta = AlertDialog.Builder(this)
            .setTitle(R.string.pergunta_qualidade)
            .setSingleChoiceItems(
                opcoes.map { it.explicacao }.toTypedArray(),
                qualidade?.let { opcoes.indexOf(it) } ?: -1,
            ) { janela, posicao ->
                escolherQualidade(opcoes[posicao])
                janela.dismiss()
            }
            .setOnDismissListener {
                perguntando = false
                // Fechou sem escolher na primeira vez: fica na media.
                if (qualidade == null) escolherQualidade(Qualidade.MEDIA)
                recomecarOrientacao()
            }
            .show()
        acompanhar(pergunta?.window)
        // Quando o leitor de tela le as janelas, e ele quem le a pergunta.
        if (!leitorLe) falarNaJanela(pergunta, "Escolha a qualidade na tela.")
    }

    private fun escolherQualidade(nova: Qualidade) {
        qualidade = nova
        memoria.edit { putString("qualidade", nova.name) }
        recado = "Qualidade ${nova.nome}."
        if (nova != emUso) ligarCamera() else mostrarBotoes()
    }

    private fun avisarSemCamera() {
        mostrarBotoes()
        dizer("Preciso da câmera para achar seu rosto. Toque no botão grande, embaixo, para permitir.")
    }

    // ---------- Gravar e fotografar ----------

    private fun aoTocarPrincipal() {
        when {
            !cameraLigada -> pedirOuAbrirAjustes(Manifest.permission.CAMERA) {
                pedirCamera.launch(Manifest.permission.CAMERA)
            }
            estado == Estado.GRAVANDO -> pararGravacao()
            estado == Estado.PREPARANDO || estado == Estado.CONTANDO -> {
                cancelar()
                recado = "Cancelado."
            }
            estado != Estado.ORIENTANDO -> Unit
            !foto && !temPermissao(Manifest.permission.RECORD_AUDIO) -> {
                if (memoria.getBoolean("pediuMicrofone", false)) {
                    pedirOuAbrirAjustes(Manifest.permission.RECORD_AUDIO) {
                        pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else {
                    memoria.edit { putBoolean("pediuMicrofone", true) }
                    pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            else -> preparar()
        }
    }

    private fun aoOuvirComando(comando: Comando) {
        if (leitor.foiEle(comando)) {
            Log.i("MeGuia", "Ignorado: foi o leitor de tela dizendo $comando")
            return
        }
        if (aoResponder != null) {
            if (visivel) responder(comando == Comando.SIM || comando == Comando.SELFIE)
            return
        }
        if (!visivel || !cameraLigada || perguntando || estado != Estado.ORIENTANDO) return
        if (comando == Comando.LIGAR_FLASH || comando == Comando.DESLIGAR_FLASH) {
            mudarFlash(comando == Comando.LIGAR_FLASH)
            return
        }
        if (comando == Comando.SUGESTAO) {
            pedirSugestao()
            return
        }
        if (comando == Comando.VERSAO) {
            // Se ja se sabe da versao nova, pergunta de novo.
            if (versaoNova != null) ofereceuVersao = false else procurarVersao(aPedido = true)
            return
        }
        if (comando == Comando.DOACAO) {
            abrirDoacao()
            return
        }
        if (comando == Comando.SELFIE || comando == Comando.TRIPE) {
            mudarUso(comando == Comando.SELFIE)
            return
        }
        // Pedir a foto de rosto ou de corpo inteiro ja escolhe o enquadramento. Na selfie o rosto ja e o
        // assunto; corpo inteiro nao cabe com o celular na mao, entao passa para o tripe.
        val pedido = when (comando) {
            Comando.FOTO_ROSTO -> Enquadre.ROSTO
            Comando.FOTO_CORPO -> Enquadre.CORPO_INTEIRO
            Comando.FOTO_MEIO -> Enquadre.MEIO_CORPO
            else -> null
        }
        if (pedido != null) {
            if (naMao && pedido == Enquadre.CORPO_INTEIRO) mudarUso(false, dizerQual = false)
            if (!naMao && pedido != enquadre) mudarEnquadre(pedido, dizerQual = false)
        }
        // O comando escolhe o modo: nao precisa achar o botao na tela.
        val querFoto = if (comando == Comando.COMECAR) foto else comando == Comando.FOTO || pedido != null
        if (querFoto != foto) {
            foto = querFoto
            memoria.edit { putBoolean("foto", foto) }
            ligarCamera()
        }
        preparar()
    }

    private fun preparar() {
        ouvinte.desligar()
        microfone.cancelarTeste()
        // Pediu para gravar enquanto virava o celular: a camera tem que estar na posicao nova.
        acompanharGiro(SystemClock.elapsedRealtime(), ja = true)
        mudarEstado(Estado.PREPARANDO)
        // Virar a camera cortaria a contagem ou o video no meio.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        recado = null
        adiada = null
        prepararDesdeMs = SystemClock.elapsedRealtime()
        dizer(
            when {
                foto -> "Vou fotografar."
                !microfone.conectado -> "Vou gravar."
                sinal == Sinal.COM_SOM -> "Vou gravar com o microfone externo."
                sinal == Sinal.SEM_SOM -> "Vou gravar, mas não está chegando som do microfone externo."
                else -> "Vou gravar."
            }
        )
        if (!foto) camera.prepararGravacao()
        linhas.mostrar(null, frontal, false)
    }

    private fun cancelar() {
        adiada = null
        voz.calar()
        camera.voltarAOrientar()
        ultimaImagemMs = SystemClock.elapsedRealtime()
        mudarEstado(Estado.ORIENTANDO)
    }

    /** Um bipe por segundo, cada vez mais forte. No quarto, comeca. */
    private fun contar(passo: Int) {
        if (estado != Estado.CONTANDO) return
        if (passo == 3) {
            comecar()
            return
        }
        situacao.text = "${3 - passo}"
        sinais.contar(passo)
        relogio.postDelayed(contagem[passo + 1], 1000)
    }

    private val contagem = List(4) { passo -> Runnable { contar(passo) } }

    /** Na foto, o som e o do obturador. No video, o bipe forte acaba antes de a gravacao comecar. */
    private fun comecar() {
        if (foto) {
            mudarEstado(Estado.SALVANDO)
            camera.tirarFoto(aoClicar = sinais::obturar) { salva ->
                mudarEstado(Estado.ORIENTANDO)
                recado = if (salva) "Foto salva." else "A foto não foi salva. Tente de novo."
            }
            return
        }
        foraMs = 0
        lugar.reiniciar()
        saiuHaMs = null
        sinais.contar(3)
        mudarEstado(Estado.GRAVANDO)
        linhas.mostrar(null, frontal, false)
        relogio.postDelayed({
            if (estado != Estado.GRAVANDO) return@postDelayed
            microfone.vigiar()
            val comecou = camera.gravar(
                aoAndar = { segundos ->
                    if (estado == Estado.GRAVANDO) {
                        situacao.text = "Gravando %d:%02d".format(segundos / 60, segundos % 60)
                    }
                },
                aoTerminar = ::aoTerminarVideo,
            )
            if (!comecou) aoTerminarVideo(NADA_GRAVADO)
        }, 400)
    }

    private fun pararGravacao() {
        saiuHaMs = lugar.haQuantoMs(SystemClock.elapsedRealtime())
        mudarEstado(Estado.SALVANDO)
        if (!camera.parar()) aoTerminarVideo(NADA_GRAVADO)
    }

    private fun aoTerminarVideo(v: VideoPronto) {
        camera.voltarAOrientar()
        ultimaImagemMs = SystemClock.elapsedRealtime()
        recomecarOrientacao()
        mudarEstado(Estado.ORIENTANDO)
        recado = when {
            !v.salvo -> "O vídeo não foi salvo. Tente de novo."
            v.semEspaco -> "A memória do celular encheu. Vídeo salvo até aqui, com ${duracao(v.segundos)}."
            !v.comSom -> "Vídeo salvo, com ${duracao(v.segundos)}. Atenção: ele ficou sem som."
            else -> "Vídeo salvo, com ${duracao(v.segundos)}."
        }
        val usado = microfone.pararDeVigiar()
        if (v.salvo && v.comSom) usado.aviso(externoNaCamera)?.let { recado += " $it" }
        // Durante a gravacao a voz sairia no video: conta so no fim.
        val fora = (foraMs / 1000).coerceAtMost(v.segundos)
        if (v.salvo && fora >= 2) {
            recado += " Atenção: você ficou cortado ou fora da imagem por ${duracao(fora)}."
        }
        Log.i("MeGuia", "Fora da imagem no video: $foraMs ms")
        val aviso = recado
        if (v.salvo && !v.semEspaco && v.uri != null && aviso != null && visivel && !isFinishing) perguntarTrilha(v.uri, aviso)
    }

    // ---------- Trilha e corte do final ----------

    private fun perguntarTrilha(video: Uri, aviso: String) {
        recado = null
        videoNovo = video
        perguntar(R.string.pergunta_trilha, "$aviso Deseja colocar uma trilha de fundo?", aoResponder = ::responderTrilha)
    }

    /** Pergunta de sim ou nao, que aceita a voz e os botoes. Com [prazoMs], o silencio vale como nao. */
    private fun perguntar(
        titulo: Int,
        frase: String,
        prazoMs: Long? = null,
        sim: Int = R.string.sim,
        nao: Int = R.string.nao,
        uso: Boolean = false,
        aoResponder: (Boolean) -> Unit,
    ) {
        adiada = null
        perguntando = true
        this.aoResponder = aoResponder
        prazoDaResposta = prazoMs
        ouvinte.desligar()
        microfone.cancelarTeste()
        ouvinte.esperandoResposta = true
        ouvinte.esperandoUso = uso
        pergunta = AlertDialog.Builder(this)
            .setTitle(titulo)
            .setPositiveButton(sim) { _, _ -> responder(true) }
            .setNegativeButton(nao) { _, _ -> responder(false) }
            .setOnCancelListener { responder(false, clara = false) }
            .show()
        // Com a janela escondida do leitor, ele so pode dizer o titulo dela: basta esperar para ver se comeca.
        if (soAVoz) leitor.vaiLer(getString(titulo), ESPERA_DO_TITULO_MS) else leitor.vaiLer(getString(titulo))
        acompanhar(pergunta?.window)
        val como = when {
            !ouvinte.disponivel || !temPermissao(Manifest.permission.RECORD_AUDIO) -> " Escolha na tela."
            // A propria pergunta ja diz as duas respostas.
            uso -> ""
            else -> " Diga sim ou não."
        }
        dizer("$frase$como")
    }

    private fun responder(sim: Boolean, clara: Boolean = true) {
        val continuar = aoResponder ?: return
        aoResponder = null
        respostaClara = clara
        ouvinte.desligar()
        ouvinte.esperandoResposta = false
        ouvinte.esperandoUso = false
        adiada = null
        voz.calar()
        pergunta?.dismiss()
        continuar(sim)
    }

    private fun responderTrilha(quer: Boolean) {
        Log.i("MeGuia", "Quer trilha: $quer")
        val permissao = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        when {
            !quer -> editarVideo(null)
            temPermissao(permissao) -> listarMusicas()
            else -> pedirMusicas.launch(permissao)
        }
    }

    private fun listarMusicas() {
        // A ultima usada vem primeiro: quem grava sempre costuma repetir a trilha.
        val ultima = memoria.getString("trilha", null)
        val musicas = musicasDoCelular(this).sortedBy { it.uri.toString() != ultima }
        // Todas juntas vira uma lista comprida e misturada: primeiro a pasta, depois a musica.
        val pastas = Pastas.agrupar(musicas.map { it.pasta }, primeiro = musicas.firstOrNull { it.uri.toString() == ultima }?.pasta)
        Log.i("MeGuia", "Musicas no celular: ${musicas.size}, em ${pastas.size} pastas")
        when {
            musicas.isEmpty() -> procurarMusica()
            pastas.size == 1 -> mostrarTrilhas(musicas)
            else -> mostrarPastas(musicas, pastas)
        }
    }

    /** Tocar em uma pasta abre as musicas dela. */
    private fun mostrarPastas(musicas: List<Musica>, pastas: List<Pasta>) {
        if (videoNovo == null || isFinishing) return
        perguntando = true
        val construtor = AlertDialog.Builder(this)
        val lista = ListView(construtor.context)
        lista.adapter = ArrayAdapter(construtor.context, R.layout.item_pasta, android.R.id.text1, pastas.map { it.linha })
        var aberta = true
        val janela = construtor
            .setTitle(R.string.escolha_pasta)
            .setView(lista)
            .setNeutralButton(R.string.outra_pasta) { _, _ -> procurarMusica() }
            .setNegativeButton(R.string.sem_trilha) { _, _ -> editarVideo(null) }
            .setOnCancelListener { editarVideo(null) }
            .setOnDismissListener { aberta = false }
            .show()
        pergunta = janela
        acompanhar(janela.window)
        lista.setOnItemClickListener { _, _, posicao, _ ->
            val pasta = pastas[posicao]
            Log.i("MeGuia", "Abriu a pasta $posicao, com ${pasta.quantas} musicas")
            voz.calar()
            janela.dismiss()
            mostrarTrilhas(musicas.filter { Pastas.daPasta(it.pasta, pasta) }, pasta = pasta.nome, temPastas = true)
        }
        // O TalkBack le o titulo primeiro. A explicacao vem depois.
        val desde = SystemClock.elapsedRealtime()
        relogio.postDelayed(object : Runnable {
            override fun run() {
                if (!aberta || pergunta !== janela) return
                if (!visivel || leitor.ocupado || voz.falando || SystemClock.elapsedRealtime() - desde < 1500) {
                    relogio.postDelayed(this, 150)
                    return
                }
                falarNaLista("São ${pastas.size} pastas com música. Toque na pasta para ver as músicas dela.")
            }
        }, 150)
    }

    /** O arquivo escolhido entra no alto da lista ja tocando, para ouvir antes de confirmar. */
    private fun aoEscolherArquivo(uri: Uri?) {
        val musicas = musicasDoCelular(this)
        when {
            uri != null -> mostrarTrilhas(listOf(musicaDoArquivo(this, uri)), tocarPrimeira = true, temPastas = musicas.isNotEmpty())
            musicas.isEmpty() -> editarVideo(null)
            // Desistiu da outra pasta: volta para a lista.
            else -> listarMusicas()
        }
    }

    /** Tocar em uma musica faz ela soar; tocar de novo pausa. So o botao "Usar esta" escolhe. */
    private fun mostrarTrilhas(
        musicas: List<Musica>,
        tocarPrimeira: Boolean = false,
        pasta: String? = null,
        temPastas: Boolean = false,
    ) {
        if (videoNovo == null || isFinishing) return
        perguntando = true
        val construtor = AlertDialog.Builder(this)
        val tela = LayoutInflater.from(construtor.context).inflate(R.layout.lista_trilhas, null)
        val lista = tela.findViewById<ListView>(R.id.trilhas)
        val tocar = tela.findViewById<Button>(R.id.tocarTrilha)
        val avancar = tela.findViewById<Button>(R.id.avancarTrilha)
        val barra = tela.findViewById<ProgressBar>(R.id.andamentoTrilha)
        val nomes = musicas.map { m ->
            listOfNotNull(m.titulo, m.artista, m.segundos.takeIf { it > 0 }?.let(::duracao)).joinToString(", ")
        }
        lista.adapter = ArrayAdapter(construtor.context, R.layout.item_trilha, android.R.id.text1, nomes)
        arrumarLista = { arrumarTrilhas(tela as LinearLayout, lista, tocar, avancar) }
        arrumarLista?.invoke()
        var escolhida = -1
        val janela = construtor
            .setTitle(pasta?.let { getString(R.string.pasta, it) } ?: getString(R.string.escolha_trilha))
            .setView(tela)
            .setPositiveButton(R.string.usar_trilha) { _, _ -> musicas.getOrNull(escolhida)?.let { editarVideo(it.uri) } }
            // Dentro de uma pasta, o caminho de volta e a lista de pastas, que tambem leva as outras pastas do Android.
            .setNeutralButton(if (temPastas) R.string.voltar_pastas else R.string.outra_pasta) { _, _ ->
                if (temPastas) listarMusicas() else procurarMusica()
            }
            .setNegativeButton(R.string.sem_trilha) { _, _ -> editarVideo(null) }
            .setOnCancelListener { editarVideo(null) }
            .setOnDismissListener { fecharPrevia() }
            .show()
        pergunta = janela
        acompanhar(janela.window)
        val usar = janela.getButton(AlertDialog.BUTTON_POSITIVE)
        usar.isEnabled = false

        fun liberar(sim: Boolean) = listOf(usar, tocar, avancar).forEach { it.isEnabled = sim }
        val nova = Previa(
            this,
            aoMudar = { tocando -> tocar.setText(if (tocando) R.string.pausar_musica else R.string.tocar) },
            aoFalhar = {
                escolhida = -1
                lista.clearChoices()
                (lista.adapter as ArrayAdapter<*>).notifyDataSetChanged()
                liberar(false)
                falarNaLista("Não consegui tocar esta música. Escolha outra.")
            },
        )
        previa = nova
        fun ouvir(posicao: Int) {
            explicarLista = false
            voz.calar()
            if (posicao == escolhida) {
                nova.tocarOuPausar()
                return
            }
            Log.i("MeGuia", "Ouvindo a trilha $posicao")
            escolhida = posicao
            liberar(true)
            nova.abrir(musicas[posicao].uri)
        }
        lista.setOnItemClickListener { _, _, posicao, _ -> ouvir(posicao) }
        tocar.setOnClickListener { nova.tocarOuPausar() }
        avancar.setOnClickListener { nova.avancar(15) }

        explicarLista = true
        listaDesdeMs = SystemClock.elapsedRealtime()
        val acompanhar = object : Runnable {
            override fun run() {
                if (previa !== nova) return
                relogio.postDelayed(this, 150)
                val alguemFala = leitor.ocupado || voz.falando
                nova.baixar(alguemFala)
                barra.progress = nova.porcento
                // O TalkBack le o titulo primeiro. A explicacao vem depois, e se cala quando a musica toca.
                if (explicarLista && visivel && !alguemFala && SystemClock.elapsedRealtime() - listaDesdeMs > 1500) {
                    explicarLista = false
                    falarNaLista(if (deitado) "Se preferir, vire o celular em pé. $COMO_OUVIR" else COMO_OUVIR)
                }
            }
        }
        relogio.postDelayed(acompanhar, 150)
        if (tocarPrimeira) {
            lista.setItemChecked(0, true)
            ouvir(0)
        }
    }

    /** Deitado, os botoes de ouvir vao para o lado: embaixo, sobraria pouco espaco para a lista. */
    private fun arrumarTrilhas(tela: LinearLayout, lista: View, vararg botoes: View) {
        val lado = deitado
        val largura = (220 * resources.displayMetrics.density).toInt()
        val cheio = LinearLayout.LayoutParams.MATCH_PARENT
        val justo = LinearLayout.LayoutParams.WRAP_CONTENT
        tela.orientation = if (lado) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        lista.layoutParams =
            if (lado) LinearLayout.LayoutParams(0, cheio, 1f) else LinearLayout.LayoutParams(cheio, justo, 1f)
        tela.findViewById<View>(R.id.tocadorTrilha).layoutParams =
            LinearLayout.LayoutParams(if (lado) largura else cheio, justo)
        tela.findViewById<LinearLayout>(R.id.botoesTrilha).orientation =
            if (lado) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        for (botao in botoes) {
            botao.layoutParams =
                if (lado) LinearLayout.LayoutParams(cheio, justo) else LinearLayout.LayoutParams(0, cheio, 1f)
        }
    }

    private fun falarNaLista(frase: String) {
        // Se o TalkBack interromper, esta frase nao deve voltar depois, ja fora da lista.
        emAndamento = null
        voz.falar(frase)
    }

    private fun fecharPrevia() {
        arrumarLista = null
        previa?.fechar()
        previa = null
    }

    private fun procurarMusica() = escolherArquivo.launch(arrayOf("audio/*"))

    /** Sem [musica], so corta o final. O video original fica guardado nos dois casos, ate a pessoa dizer que nao quer. */
    private fun editarVideo(musica: Uri?) {
        val video = videoNovo ?: return
        val saiu = saiuHaMs
        videoNovo = null
        perguntando = false
        if (musica != null) memoria.edit { putString("trilha", musica.toString()) }
        editando = true
        mudarEstado(Estado.SALVANDO)
        dizer(if (musica != null) "Preparando o vídeo com a trilha. $FIQUE_AQUI" else "Certo, sem trilha. Conferindo o final do vídeo. $FIQUE_AQUI")
        porcento = 0
        andamento.comecar(SystemClock.elapsedRealtime())
        relogio.postDelayed(contarAndamento, 500)
        preparando = true
        memoria.edit { putString("preparo", "andando") }
        oficina.execute {
            val feito = runCatching { Editor(applicationContext).editar(video, musica, saiu) { porcento = it } }
            feito.exceptionOrNull()?.let { Log.e("MeGuia", "Falha ao editar", it) }
            // Se a tela ja fechou, o resultado fica guardado para contar na proxima vez.
            memoria.edit { putString("preparo", if (feito.isSuccess) "pronto" else "falhou") }
            preparando = false
            runOnUiThread {
                if (!isDestroyed) {
                    memoria.edit { remove("preparo") }
                    aoEditar(feito.getOrNull(), comTrilha = musica != null, original = video)
                }
            }
        }
    }

    private fun contador(qual: Andamento) = object : Runnable {
        override fun run() {
            relogio.postDelayed(this, 500)
            // Espera a vez: nem por cima do TalkBack, nem por cima da propria voz.
            if (!visivel || leitor.ocupado || voz.falando) return
            val guardada = adiada
            adiada = null
            (guardada ?: qual.frase(porcento, SystemClock.elapsedRealtime()))?.let(::dizer)
        }
    }

    private val contarAndamento = contador(andamento)
    private val contarDownload = contador(baixando)

    private fun aoEditar(feito: VideoEditado?, comTrilha: Boolean, original: Uri) {
        relogio.removeCallbacks(contarAndamento)
        editando = false
        adiada = null
        ultimaImagemMs = SystemClock.elapsedRealtime()
        recomecarOrientacao()
        mudarEstado(Estado.ORIENTANDO)
        Log.i("MeGuia", "Editado: $feito")
        val fim = when {
            feito == null && comTrilha -> "Não consegui colocar a trilha. O vídeo original está salvo."
            feito == null -> "Não consegui cortar o final. O vídeo original está salvo."
            !feito.novo -> "Vídeo pronto. Não precisou cortar o final."
            else -> listOfNotNull(
                if (comTrilha) "Pronto. Vídeo com trilha salvo, com ${duracao(feito.segundos)}."
                else "Vídeo pronto, com ${duracao(feito.segundos)}.",
                if (feito.cortouMs > 0) "Cortei o final, depois que você parou de falar." else null,
            ).joinToString(" ")
        }
        val aviso = if (feito?.mudo == true) "$fim Atenção: não chegou som nenhum neste vídeo. Confira o microfone." else fim
        val pronto = feito?.arquivo
        if (feito == null || !feito.novo || pronto == null) {
            recado = aviso
            juntarApelo()
        } else if (Conferencia.soOFinal(feito.cortouMs, comTrilha)) {
            // So um corte no finalzinho: dois videos quase iguais ocupariam o dobro da memoria.
            recado = aviso
            ficarSoComOPronto(original, pronto, feito.segundos, aPedido = false)
        } else if (!visivel || isFinishing) {
            // Sem ninguem para responder, nao se apaga nada.
            recado = "$aviso $ORIGINAL_GUARDADO"
        } else {
            perguntarOriginal(aviso, original, pronto, feito.segundos)
        }
    }

    /** Confere o video pronto e so entao apaga o original. Na duvida, o original fica. */
    private fun ficarSoComOPronto(original: Uri, pronto: Uri, segundos: Long, aPedido: Boolean) {
        oficina.execute {
            val inteiro = Editor(applicationContext).inteiro(pronto, segundos)
            val apagou = inteiro &&
                runCatching { contentResolver.delete(original, null, null) > 0 }
                    .onFailure { Log.e("MeGuia", "Nao deu para apagar o original", it) }
                    .getOrDefault(false)
            Log.i("MeGuia", "Original: pronto inteiro=$inteiro apagou=$apagou a pedido=$aPedido")
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                juntarRecado(
                    when {
                        apagou && aPedido -> "Certo. Apaguei o original. Ficou só o vídeo pronto."
                        apagou -> "Guardei só o vídeo cortado."
                        !inteiro -> "Não consegui conferir o vídeo pronto, então o original continua guardado."
                        else -> "Não consegui apagar o original. Ele continua guardado."
                    }
                )
                juntarApelo()
            }
        }
    }

    // ---------- Doacao ----------

    /** Uma frase curta no fim do video, no maximo uma vez por dia. */
    private fun juntarApelo() {
        if (!Doacao.horaDoApelo(BuildConfig.PIX_CHAVE, memoria.getLong("apeloDia", -1), hoje())) return
        memoria.edit { putLong("apeloDia", hoje()) }
        juntarRecado(Doacao.APELO)
    }

    private fun abrirDoacao() {
        val chave = BuildConfig.PIX_CHAVE
        if (chave.isBlank() || perguntando || isFinishing || estado != Estado.ORIENTANDO) return
        perguntando = true
        recado = null
        adiada = null
        ouvinte.desligar()
        voz.calar()
        val janela = AlertDialog.Builder(this)
            .setTitle(R.string.doacao)
            .setMessage(Doacao.naTela(chave, BuildConfig.PIX_NOME))
            .setPositiveButton(R.string.copiar_chave) { _, _ ->
                val area = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                area.setPrimaryClip(ClipData.newPlainText("Chave Pix", Doacao.soNumeros(chave).ifEmpty { chave }))
                juntarRecado("Chave Pix copiada. Abra o aplicativo do seu banco e cole na área Pix. Obrigado.")
            }
            .setNegativeButton(R.string.fechar, null)
            .setOnDismissListener {
                voz.calar()
                perguntando = false
                esperarAteMs = SystemClock.elapsedRealtime() + if (leitor.ligado) 1500 else 300
                recomecarOrientacao()
            }
            .show()
        pergunta = janela
        acompanhar(janela.window)
        // Quando o leitor de tela le as janelas, e ele quem le o texto. Senao, a voz do programa le.
        if (!leitorLe) falarNaJanela(janela, Doacao.naVoz(chave, BuildConfig.PIX_NOME))
    }

    /** Diz a frase em uma janela. Se o leitor de tela disser o titulo dela, espera ele terminar. */
    private fun falarNaJanela(janela: AlertDialog?, frase: String) {
        janela ?: return
        val desde = SystemClock.elapsedRealtime()
        val espera = if (leitor.ligado) 1500 else 600
        relogio.postDelayed(object : Runnable {
            override fun run() {
                if (!janela.isShowing) return
                if (!visivel || leitor.ocupado || voz.falando || SystemClock.elapsedRealtime() - desde < espera) {
                    relogio.postDelayed(this, 150)
                    return
                }
                falarNaLista(frase)
            }
        }, 150)
    }

    /**
     * Ja existem dois videos na galeria: o original e o pronto. O original so sai com um "nao"
     * dito ou tocado, e depois de conferir o video pronto. Silencio, botao de voltar, programa
     * fechado no meio ou qualquer duvida: o original fica.
     */
    private fun perguntarOriginal(aviso: String, original: Uri, pronto: Uri, segundos: Long) {
        perguntar(R.string.pergunta_original, "$aviso Deseja guardar também o vídeo original?", prazoMs = 30_000) { sim ->
            perguntando = false
            Log.i("MeGuia", "Guardar o original: $sim, resposta clara: $respostaClara")
            if (Conferencia.podeApagar(querGuardar = sim, respostaClara = respostaClara, prontoInteiro = true)) {
                ficarSoComOPronto(original, pronto, segundos, aPedido = true)
            } else {
                juntarRecado(if (sim) "Certo. $ORIGINAL_GUARDADO" else "Sem resposta. $ORIGINAL_GUARDADO")
                juntarApelo()
            }
        }
    }

    // ---------- Atualizacao ----------

    private fun hoje() = System.currentTimeMillis() / 86_400_000

    /**
     * Pergunta ao projeto se saiu versao nova. [aPedido]: a pessoa tocou no botao ou pediu por voz,
     * entao ouve a versao instalada e a resposta, mesmo que seja "nao ha" ou "nao consegui".
     */
    private fun procurarVersao(aPedido: Boolean) {
        if (!atualizador.ligado) {
            if (aPedido) juntarRecado("Você está na versão ${BuildConfig.VERSION_NAME}. Esta instalação não procura atualização.")
            return
        }
        if (aPedido) {
            pediuVersao = true
            juntarRecado("Você está na versão ${BuildConfig.VERSION_NAME}. Procurando atualização.")
        }
        if (procurandoVersao) return
        procurandoVersao = true
        procurouVersaoMs = SystemClock.elapsedRealtime()
        atualizador.procurar { nova, consultou ->
            procurandoVersao = false
            val pediu = pediuVersao
            pediuVersao = false
            if (isDestroyed) return@procurar
            if (nova != null) {
                if (nova != versaoNova) {
                    versaoNova = nova
                    ofereceuVersao = Versao.jaOfereceu(memoria.getString("ofertaVersao", null), nova, hoje())
                }
                // Quem pediu ouve a pergunta agora, mesmo que ja tenha dito nao hoje.
                if (pediu) ofereceuVersao = false
                mostrarBotoes()
            } else if (pediu) {
                juntarRecado(
                    if (consultou) "Você já está na versão mais nova."
                    else "Não consegui procurar. Confira a internet e tente de novo."
                )
            }
            // Sem internet, tenta de novo na proxima vez que a pessoa voltar ao aplicativo.
            if (!consultou) procurouVersaoMs = -1
        }
    }

    /** Uma vez por dia para cada versao. Quem diz nao continua com o botao na tela. */
    private fun oferecerAtualizacao() {
        val versao = versaoNova ?: return
        ofereceuVersao = true
        memoria.edit { putString("ofertaVersao", Versao.marca(versao, hoje())) }
        perguntar(R.string.pergunta_atualizar, "Saiu a versão $versao do Me Guia. Quer atualizar agora?", prazoMs = 30_000) { sim ->
            perguntando = false
            if (sim) atualizar() else juntarRecado("Certo. Para atualizar depois, toque no botão Atualizar.")
        }
    }

    private fun atualizar() {
        val versao = versaoNova ?: return
        if (atualizando || perguntando || estado != Estado.ORIENTANDO) return
        atualizando = true
        ofereceuVersao = true
        recado = null
        ouvinte.desligar()
        mudarEstado(Estado.SALVANDO)
        dizer("Baixando a versão $versao. $FIQUE_AQUI")
        porcento = 0
        baixando.comecar(SystemClock.elapsedRealtime())
        relogio.postDelayed(contarDownload, 500)
        atualizador.baixar(versao, { porcento = it }) { arquivo ->
            relogio.removeCallbacks(contarDownload)
            adiada = null
            if (isDestroyed) return@baixar
            if (arquivo == null) {
                fimDaAtualizacao("Não consegui baixar a atualização. Confira a internet e tente de novo mais tarde.")
            } else {
                instalarDepoisDeAvisar(arquivo)
            }
        }
    }

    /** A tela do Android cobre o Me Guia e cala a voz dele: por isso o aviso vem antes. */
    private fun instalarDepoisDeAvisar(arquivo: File) {
        val comecoMs = SystemClock.elapsedRealtime()
        var falouMs = 0L
        val passo = object : Runnable {
            override fun run() {
                val agora = SystemClock.elapsedRealtime()
                when {
                    isDestroyed -> return
                    // Se a pessoa saiu do programa, espera ela voltar.
                    !visivel -> relogio.postDelayed(this, 300)
                    falouMs == 0L -> {
                        if (!leitor.ocupado || agora - comecoMs > 8000) {
                            dizer(if (atualizador.temLicenca) VOU_INSTALAR else PRIMEIRA_INSTALACAO)
                            falouMs = agora
                        }
                        relogio.postDelayed(this, 300)
                    }
                    // A voz demora um pouco para comecar.
                    agora - falouMs < 1000 || (voz.falando && agora - falouMs < 20_000) -> relogio.postDelayed(this, 300)
                    else -> {
                        relogio.postDelayed(desistirDeInstalar, 180_000)
                        atualizador.instalar(
                            arquivo,
                            aoConfirmar = { pedido ->
                                runCatching { startActivity(pedido) }.onFailure { fimDaAtualizacao(NAO_INSTALOU) }
                            },
                            aoTerminar = { instalou -> fimDaAtualizacao(if (instalou) "Me Guia atualizado." else NAO_INSTALOU) },
                        )
                    }
                }
            }
        }
        relogio.post(passo)
    }

    /** Sem resposta do Android, a tela nao pode ficar presa em Aguarde. */
    private val desistirDeInstalar: Runnable = object : Runnable {
        override fun run() {
            // Enquanto a pessoa esta na tela do Android, a instalacao ainda pode estar andando.
            if (visivel) fimDaAtualizacao(NAO_INSTALOU) else relogio.postDelayed(this, 60_000)
        }
    }

    private fun fimDaAtualizacao(frase: String) {
        if (!atualizando) return
        atualizando = false
        relogio.removeCallbacks(desistirDeInstalar)
        relogio.removeCallbacks(contarDownload)
        ultimaImagemMs = SystemClock.elapsedRealtime()
        recomecarOrientacao()
        mudarEstado(Estado.ORIENTANDO)
        recado = frase
    }

    private fun duracao(total: Long): String {
        val m = total / 60
        val s = total % 60
        val minutos = if (m == 1L) "1 minuto" else "$m minutos"
        val segundos = if (s == 1L) "1 segundo" else "$s segundos"
        return if (m == 0L) segundos else if (s == 0L) minutos else "$minutos e $segundos"
    }

    /**
     * Durante a gravacao, os botoes de volume param o video sem precisar achar nada na tela.
     * O botao do pau de selfie ou do controle Bluetooth faz o mesmo que o botao grande; na selfie,
     * os botoes de volume do celular tambem.
     */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        // Com leitor de tela, o dedo que passeia pela tela chega aqui.
        toque.passou(window, ev)
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val aparelho: InputDevice? = event.device
        val externo = aparelho?.isExternal == true
        val teclado = aparelho?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
            aparelho.keyCharacterMap?.keyboardType == KeyCharacterMap.FULL
        if (cameraLigada && Disparo.dispara(event.keyCode, externo, teclado, naMao)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val agora = SystemClock.elapsedRealtime()
                if (!Disparo.repetido(agora, ultimoDisparoMs) && !perguntando) {
                    ultimoDisparoMs = agora
                    Log.i("MeGuia", "Disparo pela tecla ${event.keyCode}, externo=$externo")
                    aoTocarPrincipal()
                }
            }
            return true
        }
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (volume && estado == Estado.GRAVANDO) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) pararGravacao()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    // ---------- Orientacao ----------

    private fun aoAnalisar(pessoa: Pessoa?, marcas: Marcas?, luz: LuzDoRosto?, soCorpo: Corpo?) {
        val agora = SystemClock.elapsedRealtime()
        ultimaImagemMs = agora
        jaViuImagem = true
        cameraFalhou = false
        if (!visivel) return
        // A camera da frente ve o celular pelo outro lado, entao o giro se inverte.
        val giro = nivel.giro(ContextCompat.getDisplayOrDefault(this).rotation)
        val daCamera = if (frontal) giro else -giro
        val inclinacao = nivel.inclinacao()
        val paraCima = if (frontal) inclinacao else -inclinacao
        orientador.atualizar(pessoa, agora, daCamera, celularTorto = daCamera, cameraParaCima = paraCima, soCorpo = soCorpo)
        if (estado == Estado.GRAVANDO) {
            val o = orientador.atual.orientacao
            // Se a imagem demorar a chegar, conta no maximo um segundo por vez.
            if (o.semRosto || o.cortado) foraMs += (agora - analiseMs).coerceIn(0, 1000)
            lugar.atualizar(pessoa?.x, pessoa?.tamanho, agora)
        }
        analiseMs = agora
        if (marcas != null) camera.olharRosto(marcas.noSensor)
        if (luz != null) avaliador.atualizar(luz, agora)
        if (luz != null && estado == Estado.ORIENTANDO) avaliador.luz?.let(camera::ajustarClaridade)
        linhas.mostrar(marcas, frontal, orientador.atual.orientacao == Orientacao.CENTRALIZADO)

        val m = orientador.medidas
        if (m != null && agora - registroMs > 1000) {
            registroMs = agora
            Log.i(
                "MeGuia",
                "x=%.2f y=%.2f tam=%.2f ombros=%.1f pescoco=%.2f/%.2f celular=%.1f cima=%.0f rosto=%.2f sobra=%.0fcm deitado=%b luz=%.0f/%.0f fundo=%.0f branco=%.2f olhos=%.2f queixo=%.2f corpoVirado=%.0f rostoVirado=%.0f foraDoMeio=%.0f celularVirado=%b".format(
                    m.x, m.y, m.tamanho, m.ombrosGraus ?: Float.NaN,
                    m.pescoco ?: Float.NaN, m.pescocoNormal ?: Float.NaN, daCamera,
                    paraCima, m.rosto, m.sobraCm, m.deitado,
                    avaliador.luz?.direita ?: Float.NaN, avaliador.luz?.esquerda ?: Float.NaN,
                    avaliador.luz?.fundo ?: Float.NaN, avaliador.luz?.estourado ?: Float.NaN,
                    // Para conferir o enquadramento: cantos dos olhos e ponta do queixo na malha.
                    marcas?.malha?.let { g -> (g[33 * 2 + 1] + g[133 * 2 + 1] + g[362 * 2 + 1] + g[263 * 2 + 1]) / 4 } ?: Float.NaN,
                    marcas?.malha?.let { g -> g[152 * 2 + 1] } ?: Float.NaN,
                    m.corpoVirado ?: Float.NaN, m.rostoVirado ?: Float.NaN, m.foraDoMeioGraus, orientador.celularVirado,
                )
            )
        }
    }

    /** Dez vezes por segundo: escolhe entre falar, bipar ou ficar em silencio. */
    private val ciclo = object : Runnable {
        override fun run() {
            relogio.postDelayed(this, 100)
            val agora = SystemClock.elapsedRealtime()
            // O leitor de tela pode ser ligado ou desligado com o programa aberto.
            toque.aplicar()
            // A voz do programa e a do leitor de tela tambem chegam ao microfone.
            vez.vozDoPrograma(voz.falando || leitor.ocupado, agora)
            acompanharGiro(agora)
            // O TalkBack tem a vez: nada de voz, de bipe de orientacao nem de escuta.
            if (leitor.ocupado && (estado == Estado.ORIENTANDO || estado == Estado.PREPARANDO)) return
            if (aoResponder != null) {
                val frase = adiada
                val prazo = prazoDaResposta
                if (frase != null) {
                    adiada = null
                    dizer(frase)
                } else if (prazo != null && !voz.falando && agora - disseMs > prazo) {
                    responder(false, clara = false)
                } else if (agora - disseMs > (if (leitor.ligado) 2500 else 1000) && !voz.falando && temPermissao(Manifest.permission.RECORD_AUDIO)) {
                    // Espera a propria voz terminar, senao ela mesma responderia a pergunta.
                    ouvinte.ligar()
                }
                return
            }
            val interrompida = adiada
            if (interrompida != null && !perguntando) {
                adiada = null
                if (estado == Estado.ORIENTANDO || estado == Estado.PREPARANDO) {
                    prepararDesdeMs = agora
                    dizer(interrompida)
                    return
                }
            }
            when (estado) {
                Estado.ORIENTANDO -> orientar(agora)
                Estado.PREPARANDO ->
                    // Os 600 ms dao tempo de a voz comecar; sem voz, nao fica preso aqui.
                    if (agora - prepararDesdeMs > 600 && !voz.falando) {
                        mudarEstado(Estado.CONTANDO)
                        contagem.forEach(relogio::removeCallbacks)
                        contar(0)
                    }
                Estado.CONTANDO, Estado.GRAVANDO, Estado.SALVANDO -> Unit
            }
        }
    }

    /** Cala na hora. O aviso cortado e repetido depois; a orientacao e refeita com a imagem do momento. */
    private fun aoLeitorFalar() {
        // Sem isto, o nome de um botao lido em voz alta viraria um comando.
        ouvinte.desligar()
        // Com o TalkBack a pessoa leva mais tempo para achar o botao: o prazo recomeca.
        if (aoResponder != null) disseMs = SystemClock.elapsedRealtime()
        if (voz.falando) {
            if (estado == Estado.ORIENTANDO || estado == Estado.PREPARANDO) adiada = emAndamento
            voz.calar()
        }
        // Sem voz propria, quem fala as orientacoes e o leitor: reiniciar aqui faria ele repetir sem parar.
        if (voz.pronta) narrador.reiniciar()
    }

    /**
     * Ha leitor de tela ligado, mas dentro do programa so a voz dele fala: as janelas ficam
     * escondidas do leitor, e o nome do botao debaixo do dedo e dito aqui.
     */
    private val soAVoz get() = ::voz.isInitialized && voz.pronta && leitor.ligado

    /** O leitor de tela le as janelas do programa: so quando o celular nao tem voz em portugues. */
    private val leitorLe get() = leitor.ligado && !soAVoz

    private fun acompanhar(janela: Window?, principal: Boolean = false) {
        leitor.observar(janela?.decorView)
        toque.cuidar(janela, principal)
    }

    /** O dedo parou em um item da tela, com leitor de tela ligado: a voz do programa diz o nome. */
    private fun aoPassarODedo(fala: String, comDica: Boolean) {
        if (comDica) memoria.edit { putInt("dicasDeToque", memoria.getInt("dicasDeToque", 0) + 1) }
        // Sem isto, o nome de um botao dito em voz alta viraria um comando.
        ouvinte.desligar()
        // Quem esta procurando o botao leva mais tempo para responder: o prazo recomeca.
        if (aoResponder != null) disseMs = SystemClock.elapsedRealtime()
        // O aviso cortado pelo nome do botao e repetido depois.
        if (voz.falando && (estado == Estado.ORIENTANDO || estado == Estado.PREPARANDO)) emAndamento?.let { adiada = it }
        // O que a voz diz agora e o nome de um botao, que nao precisa ser repetido.
        emAndamento = null
        narrador.reiniciar()
        // Enquanto o nome e dito, as orientacoes esperam, e o nome ouvido pelo microfone nao vale como comando.
        leitor.vaiLer(fala, NomeFalado.tempoDaVoz(fala.length) + 400)
        voz.falar(fala)
    }

    private fun orientar(agora: Long) {
        if (!cameraLigada || perguntando || !voz.respondeu || agora < esperarAteMs) return

        cuidarDoMicrofone(agora)
        ouvinte.soPedidoInteiro = leitor.ligado
        val falando = voz.falando
        // Quando a propria voz do programa diz o comando, o ouvido fica fechado.
        if (falando && dizendoComando) ouvirDesdeMs = agora + 500
        if (agora >= ouvirDesdeMs && !microfone.testando && temPermissao(Manifest.permission.RECORD_AUDIO)) ouvinte.ligar()
        if (!perguntouUso) {
            if (!falando) perguntarUso()
            return
        }
        val aviso = recado
        if (aviso != null) {
            if (falando) return
            recado = null
            dizer(aviso)
            // Acabou de falar com a pessoa: se ainda nao achou o rosto, espera um pouco.
            narrador.jaDisse(Orientacao.PROCURANDO, agora)
            return
        }
        if (versaoNova != null && !ofereceuVersao) {
            if (!falando) oferecerAtualizacao()
            return
        }
        if (pausado) return

        // A primeira imagem demora mais, porque os modelos carregam nessa hora.
        // Falar uma orientacao antiga seria pior do que avisar que a camera parou.
        val semImagem = agora - maxOf(ultimaImagemMs, detector.ultimoQuadroMs) > (if (jaViuImagem) 5000 else 10_000)
        if (semImagem && !cameraFalhou && camera.cuidado < 2) {
            // Antes de desistir, liga de um jeito mais leve.
            camera.cuidado++
            Log.w("MeGuia", "Camera sem imagem, religando com cuidado ${camera.cuidado}")
            ligarCamera()
            return
        }
        if (cameraFalhou || semImagem) {
            cameraFalhou = false
            ultimaImagemMs = agora + 4000
            recomecarOrientacao()
            dizer("A câmera parou. Feche outros programas que usam a câmera e abra o Me Guia de novo.")
            return
        }

        val resultado = orientador.atual
        val orientacao = resultado.orientacao
        if (orientacao != anterior) {
            Log.i("MeGuia", "Orientacao: $orientacao")
            if (orientacao == Orientacao.CENTRALIZADO) {
                bipe.acertou()
                // Com o celular na mao, da para sentir que chegou no lugar.
                if (naMao) botaoPrincipal.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            anterior = orientacao
        }
        val estaEscuro = escuro.atualizar(sensorDeLuz.lux, detector.claridade, avaliador.dica == DicaDeLuz.ESCURA, agora)
        if (estaEscuro && !flash && !ofereceuFlash) {
            if (!falando) oferecerFlash()
            return
        }
        if (vez.daPessoa(agora)) {
            // A pessoa comecou a falar: a voz espera ela terminar. O bipe continua mostrando o caminho.
            if (!falando && orientacao != Orientacao.CENTRALIZADO && !orientacao.semRosto) bipe.tocar(resultado.proximidade, agora)
            return
        }
        if (!disseLuz) {
            if (orientacao.semRosto || orientacao.torto) {
                rostoDesdeMs = 0
            } else {
                if (rostoDesdeMs == 0L) rostoDesdeMs = agora
                val dica = avaliador.dica
                // Espera um pouco pelo scanner; se ele nao conseguir medir, orienta assim mesmo.
                if (dica == null && agora - rostoDesdeMs < 3500) return
                if (falando) return
                disseLuz = true
                if (dica != null && orientacao != Orientacao.CENTRALIZADO) {
                    dizer(dica.aoAchar)
                    return
                }
            }
        }
        if (narrador.proxima(orientacao, falando, agora, podeCortar = dizendoOrientacao) != null) {
            val ensina = orientacao == Orientacao.CENTRALIZADO && ouvinte.disponivel &&
                temPermissao(Manifest.permission.RECORD_AUDIO)
            if (orientacao == Orientacao.CENTRALIZADO) {
                dicaDita = avaliador.dica
                dicaDitaMs = agora
                dizer(fraseNoLugar(resultado.frase, dicaDita, foto.takeIf { ensina }), orientacao = true)
            } else {
                // Quem ja ouviu para girar e nao conseguiu ganha um jeito de medir pelo tato.
                vezesGirar = if (orientacao.girar) vezesGirar + 1 else 0
                val jeito = if (vezesGirar == 2) " Se ajudar, toque os dois lados do celular com as mãos, com os braços iguais." else ""
                dizer(resultado.frase + jeito, orientacao = true)
            }
        } else if (!falando && orientacao == Orientacao.CENTRALIZADO && avaliador.dica != null &&
            avaliador.dica != dicaDita && agora - dicaDitaMs > 6000
        ) {
            // A pessoa ja esta no lugar: conta so o que mudou na luz.
            avaliador.dica?.let { dizer(it.aoMudar, orientacao = true) }
            dicaDita = avaliador.dica
            dicaDitaMs = agora
        } else if (!falando && orientacao != Orientacao.CENTRALIZADO && !orientacao.semRosto) {
            bipe.tocar(resultado.proximidade, agora)
        }
    }

    /** Avisa quando o microfone externo esta mesmo captando, e quando ele sai. */
    private fun cuidarDoMicrofone(agora: Long) {
        val conectado = microfone.conectado
        if (!conectado && (avisouExterno || externoNaCamera)) {
            avisouExterno = false
            sinal = null
            microfone.cancelarTeste()
            juntarRecado("Microfone externo desconectado. Agora vale o microfone do celular.")
            if (precisaOtg) juntarRecado(Otg.AO_SAIR)
            lembrouOtg = true
        }
        if (conectado != externoNaCamera) {
            // O som do video e escolhido ao ligar a camera.
            testesDoMicrofone = 0
            proximoTesteMs = agora + 1000
            ligarCamera()
        }
        if (conectado && !memoria.getBoolean("usouExterno", false)) memoria.edit { putBoolean("usouExterno", true) }
        if (!conectado && precisaOtg && !lembrouOtg) {
            lembrouOtg = true
            Otg.aoAbrir(memoria.getBoolean("explicouOtg", false), memoria.getBoolean("usouExterno", false))?.let(::juntarRecado)
            memoria.edit { putBoolean("explicouOtg", true) }
        }
        if (!conectado || avisouExterno || microfone.testando || agora < proximoTesteMs) return
        if (!temPermissao(Manifest.permission.RECORD_AUDIO)) return
        // O reconhecimento de voz e o teste nao podem usar o microfone juntos.
        ouvinte.desligar()
        testesDoMicrofone++
        microfone.testar { novo ->
            // Sem som, continua testando: a pessoa pode ligar o microfone depois.
            proximoTesteMs = SystemClock.elapsedRealtime() + if (testesDoMicrofone < 8) 8000 else 20_000
            avisouExterno = novo == Sinal.COM_SOM
            if (novo != sinal || avisouExterno) novo.aviso?.let(::juntarRecado)
            sinal = novo
        }
    }

    private fun juntarRecado(frase: String) {
        recado = listOfNotNull(recado, frase).joinToString(" ")
    }

    private fun recomecarOrientacao() {
        orientador.reiniciar()
        avaliador.reiniciar()
        dicaDita = null
        narrador.reiniciar()
        anterior = null
    }

    private fun pausarOuContinuar() {
        pausado = !pausado
        mostrarBotoes()
        if (pausado) {
            voz.calar()
            situacao.text = "Orientação pausada."
        } else {
            recomecarOrientacao()
            // Deixa o TalkBack ler o novo nome do botao antes.
            esperarAteMs = SystemClock.elapsedRealtime() + if (leitor.ligado) 1500 else 0
        }
    }

    // ---------- Tela ----------

    private fun mudarEstado(novo: Estado) {
        estado = novo
        if (novo == Estado.ORIENTANDO) {
            // Gira mesmo com o giro automatico do celular desligado.
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            narrador.reiniciar()
            anterior = null
        }
        mostrarBotoes()
    }

    /** O nome de um icone: o leitor de tela diz, e aparece quando a pessoa segura o dedo. */
    private fun nomear(botao: View, nome: String) {
        botao.contentDescription = nome
        botao.tooltipText = nome
    }

    /**
     * "Uso: tripé" vira duas linhas: o nome do ajuste, menor, e o valor, em negrito.
     * O leitor de tela continua dizendo a frase inteira.
     */
    private fun duasLinhas(botao: Button, falado: String) {
        val titulo = falado.substringBefore(": ")
        val texto = SpannableString("$titulo\n${falado.substringAfter(": ")}")
        texto.setSpan(RelativeSizeSpan(0.76f), 0, titulo.length, 0)
        texto.setSpan(StyleSpan(Typeface.BOLD), titulo.length + 1, texto.length, 0)
        botao.text = texto
        botao.contentDescription = falado
    }

    private fun mostrarBotoes() {
        val livre = cameraLigada && estado == Estado.ORIENTANDO
        val gravando = estado == Estado.GRAVANDO
        // Gravando, fica so o botao de parar, e a imagem ganha o espaco dos outros.
        val outros = if (gravando) View.GONE else View.VISIBLE
        // A segunda linha de ajustes so existe com o celular deitado.
        for (grupo in intArrayOf(R.id.icones, R.id.rapidos, R.id.rapidos2)) findViewById<View?>(grupo)?.visibility = outros
        botaoModo.visibility = outros
        botaoCamera.visibility = outros
        nomear(botaoAtualizar, versaoNova?.let { getString(R.string.atualizar, it) } ?: getString(R.string.versao, BuildConfig.VERSION_NAME))
        // Com versao nova, o icone fica amarelo.
        val fundoAtualizar = if (versaoNova != null) R.drawable.fundo_icone_aviso else R.drawable.fundo_icone
        if (botaoAtualizar.tag != fundoAtualizar) {
            botaoAtualizar.tag = fundoAtualizar
            botaoAtualizar.setBackgroundResource(fundoAtualizar)
            botaoAtualizar.imageTintList = ColorStateList.valueOf(if (versaoNova != null) Color.BLACK else Color.WHITE)
        }
        duasLinhas(botaoUso, getString(if (naMao) R.string.uso_selfie else R.string.uso_tripe))
        duasLinhas(botaoEnquadre, getString(R.string.enquadre, enquadre.nome))
        // Na selfie o braco decide a distancia: nao ha o que escolher.
        botaoEnquadre.visibility = if (naMao) View.GONE else View.VISIBLE
        botaoDoacao.visibility = if (BuildConfig.PIX_CHAVE.isBlank()) View.GONE else View.VISIBLE
        botaoDoacao.isEnabled = livre
        botaoDoacao.alpha = if (livre) 1f else 0.4f
        for (botao in listOf(botaoCamera, botaoModo, botaoQualidade, botaoPausar, botaoFlash, botaoSugestao, botaoAtualizar, botaoUso, botaoEnquadre)) {
            botao.isEnabled = livre
            botao.alpha = if (livre) 1f else 0.4f
        }
        duasLinhas(botaoCamera, getString(if (frontal) R.string.camera_frente else R.string.camera_tras))
        duasLinhas(botaoModo, getString(if (foto) R.string.modo_foto else R.string.modo_video))
        botaoQualidade.text = emUso.sigla
        nomear(botaoQualidade, getString(R.string.qualidade, emUso.nome))
        botaoPausar.setImageResource(if (pausado) R.drawable.ic_continuar else R.drawable.ic_pausar)
        nomear(botaoPausar, getString(if (pausado) R.string.continuar else R.string.pausar))
        duasLinhas(botaoFlash, getString(if (flash) R.string.flash_ligado else R.string.flash_desligado))
        // Ligado, o flash fica amarelo: aparece tanto na tela preta quanto na tela branca que ilumina o rosto.
        botaoFlash.backgroundTintList = ColorStateList.valueOf(if (flash) Color.rgb(255, 212, 0) else getColor(R.color.botao))
        botaoFlash.setTextColor(if (flash) Color.BLACK else Color.WHITE)
        iluminarComATela(flash && !camera.temFlash)
        botaoPrincipal.setText(
            when {
                !cameraLigada -> R.string.permitir_camera
                estado == Estado.GRAVANDO -> R.string.parar
                estado == Estado.PREPARANDO || estado == Estado.CONTANDO -> R.string.cancelar
                estado != Estado.ORIENTANDO -> R.string.aguarde
                foto -> R.string.tirar_foto
                else -> R.string.gravar
            }
        )
        val fundo = if (gravando) Color.rgb(211, 47, 47) else Color.rgb(255, 212, 0)
        botaoPrincipal.backgroundTintList = ColorStateList.valueOf(fundo)
        botaoPrincipal.setTextColor(if (gravando) Color.WHITE else Color.BLACK)
    }

    private fun iluminarComATela(sim: Boolean) {
        findViewById<View>(R.id.luzDaTela).visibility = if (sim) View.VISIBLE else View.GONE
        findViewById<View>(R.id.raiz).setBackgroundColor(if (sim) Color.WHITE else Color.BLACK)
        situacao.setTextColor(if (sim) Color.BLACK else Color.WHITE)
        val brilho = if (sim) 1f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window.attributes.screenBrightness != brilho) {
            window.attributes = window.attributes.apply { screenBrightness = brilho }
        }
    }

    private fun dizer(frase: String, orientacao: Boolean = false) {
        if (leitor.ocupado) {
            situacao.text = frase
            if (!orientacao) adiada = frase
            return
        }
        emAndamento = if (orientacao) null else frase
        dizendoComando = Comando.podeConfundir(frase)
        dizendoOrientacao = orientacao
        if (dizendoComando) ouvinte.desligar()
        situacao.text = frase
        disseMs = SystemClock.elapsedRealtime()
        vez.programaFalou()
        voz.falar(frase)
    }

    /** Depois de duas recusas o Android nao mostra mais a pergunta: so resta abrir os Ajustes. */
    private fun pedirOuAbrirAjustes(permissao: String, pedir: () -> Unit) {
        if (shouldShowRequestPermissionRationale(permissao)) {
            pedir()
        } else {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            )
        }
    }

    private fun temPermissao(qual: String) =
        ContextCompat.checkSelfPermission(this, qual) == PackageManager.PERMISSION_GRANTED

    private companion object {
        /** Vale enquanto o programa esta na memoria, mesmo que a tela feche. */
        @Volatile
        var preparando = false

        const val PARA_QUE_SERVE = "O Me Guia usa a câmera para achar seu rosto e gravar. Usa o microfone para o som dos vídeos e para ouvir seus comandos enquanto está aberto. Em alguns celulares, o comando de voz pode passar pela internet. Os vídeos e as fotos ficam salvos no seu celular. Toque em Continuar e permita a câmera e o microfone."
        const val COMO_SUGERIR = "Toque em Falar sugestão e fale depois do bipe. Para terminar, toque de novo no mesmo botão. Eu escrevo o que você disse e leio para você conferir. Depois toque em Enviar."
        const val SUGESTAO_WHATSAPP = " O WhatsApp abre com o texto pronto, e você escolhe para quem mandar."
        const val SUGESTAO_DIRETA = " Só o texto e o modelo do celular vão pela internet para a equipe do Me Guia. A gravação da sua voz não é guardada."
        const val VOU_INSTALAR = "Baixei. Vou instalar agora. Se o Android perguntar, toque em Atualizar. " +
            "O Me Guia fecha sozinho. Quando terminar, é só abrir de novo."
        const val PRIMEIRA_INSTALACAO = "Baixei. Vou instalar agora. Nesta primeira vez, o Android pede a sua permissão. " +
            "Toque em Configurações, ligue a opção Permitir desta fonte, volte e toque em Atualizar. " +
            "O Me Guia fecha sozinho. Quando terminar, é só abrir de novo."
        const val NAO_INSTALOU = "A atualização não foi instalada. Para tentar de novo, toque no botão Atualizar."
        const val FIQUE_AQUI = "Fique no Me Guia até eu avisar que terminou."
        const val COMO_DISPARAR = "Para disparar, aperte um botão de volume ou o botão do pau de selfie, ou diga: tirar foto."
        const val ORIGINAL_GUARDADO = "O original também ficou guardado."
        const val COMO_OUVIR = "Toque em uma música para ouvir. Toque nela de novo para pausar. Para escolher, toque em Usar esta, embaixo na tela."
        const val COMO_ATIVAR = "Para ativar, segure o dedo parado no botão, ou toque duas vezes."

        /** Quantas vezes a explicacao de como ativar e dita, uma por abertura do programa. */
        const val DICAS_DE_TOQUE = 5

        /** Tempo para o leitor de tela comecar a dizer o titulo de uma janela, se for dizer. */
        const val ESPERA_DO_TITULO_MS = 1200L
        const val SEM_VOZ = "O celular não tem voz em português instalada."
        val NADA_GRAVADO = VideoPronto(salvo = false, segundos = 0, comSom = false, semEspaco = false)
    }
}
