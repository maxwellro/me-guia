package br.com.meguia.atualizacao

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import br.com.meguia.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Procura versao nova nos lancamentos do projeto, baixa e entrega ao Android para instalar.
 * So existe na versao distribuida pelo site: a Play Store proibe o aplicativo de se atualizar sozinho.
 * Os retornos chegam na thread principal.
 */
class Atualizador(private val contexto: Context) {
    private val principal = Handler(Looper.getMainLooper())
    private val lancamentos = BuildConfig.LANCAMENTOS
    private var aoConfirmar: ((Intent) -> Unit)? = null
    private var aoTerminar: ((Boolean) -> Unit)? = null
    private var escutando = false

    private val pasta = File(contexto.cacheDir, "atualizacao")

    val ligado = lancamentos.startsWith("https://")

    /** Falso ate a pessoa permitir, nos ajustes do Android, que este aplicativo instale a atualizacao. */
    val temLicenca get() = runCatching { contexto.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    private val resposta = object : BroadcastReceiver() {
        override fun onReceive(c: Context, aviso: Intent) {
            when (aviso.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                // O Android quer que a pessoa confirme na tela dele.
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val pedido = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        aviso.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION") aviso.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (pedido != null) aoConfirmar?.invoke(pedido) else terminar(false)
                }
                PackageInstaller.STATUS_SUCCESS -> terminar(true)
                else -> {
                    Log.w("MeGuia", "Nao instalou: ${aviso.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                    terminar(false)
                }
            }
        }
    }

    /**
     * [aoSaber] recebe a versao mais nova do que a instalada, ou nulo se nao ha.
     * O segundo valor diz se a consulta funcionou: sem internet, e falso.
     */
    fun procurar(aoSaber: (nova: String?, consultou: Boolean) -> Unit) {
        Thread {
            val publicada = peloEndereco() ?: pelaLista()
            Log.i("MeGuia", "Versao publicada: $publicada. Instalada: ${BuildConfig.VERSION_NAME}")
            val nova = publicada?.takeIf { Versao.maisNova(it, BuildConfig.VERSION_NAME) }
            // Ja esta na versao mais nova: o arquivo baixado nao serve mais.
            if (publicada != null && nova == null) runCatching { pasta.deleteRecursively() }
            principal.post { aoSaber(nova, publicada != null) }
        }.start()
    }

    /** O endereco ".../latest" aponta para o lancamento mais novo: a resposta que interessa e esse destino. */
    private fun peloEndereco(): String? = try {
        val ligacao = abrir("${lancamentos.trimEnd('/')}/latest")
        try {
            ligacao.instanceFollowRedirects = false
            ligacao.requestMethod = "HEAD"
            ligacao.responseCode
            Versao.doEndereco(ligacao.getHeaderField("Location"))
        } finally {
            ligacao.disconnect()
        }
    } catch (erro: Exception) {
        Log.i("MeGuia", "Nao deu para procurar versao nova pelo endereco: $erro")
        null
    }

    /** Outro jeito de perguntar, para quando o primeiro nao responde. */
    private fun pelaLista(): String? = try {
        val ligacao = abrir(Versao.consulta(lancamentos))
        try {
            if (ligacao.responseCode != 200) null
            else Versao.daResposta(ligacao.inputStream.bufferedReader().use { it.readText() })
        } finally {
            ligacao.disconnect()
        }
    } catch (erro: Exception) {
        Log.i("MeGuia", "Nao deu para procurar versao nova pela lista: $erro")
        null
    }

    private fun abrir(endereco: String) = (URL(endereco).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 10_000
        // Sempre a resposta de agora, nunca uma guardada.
        useCaches = false
        setRequestProperty("Cache-Control", "no-cache")
        setRequestProperty("User-Agent", "MeGuia/${BuildConfig.VERSION_NAME}")
    }

    /** [aoAndar] recebe a porcentagem, fora da thread principal. [aoTerminar] recebe o arquivo, ou nulo se falhou. */
    fun baixar(versao: String, aoAndar: (Int) -> Unit, aoTerminar: (File?) -> Unit) {
        Thread {
            val arquivo = try {
                buscar(versao, aoAndar)
            } catch (erro: Exception) {
                Log.w("MeGuia", "Nao baixou a versao $versao", erro)
                null
            }
            principal.post { aoTerminar(arquivo) }
        }.start()
    }

    private fun buscar(versao: String, aoAndar: (Int) -> Unit): File? {
        val destino = File(pasta, "MeGuia-$versao.apk")
        // Se o Android fechou o aplicativo na hora de instalar, nao precisa baixar tudo de novo.
        if (destino.isFile && serve(destino)) return destino
        pasta.deleteRecursively()
        pasta.mkdirs()
        val parte = File(pasta, "baixando")
        val ligacao = URL(Versao.arquivo(lancamentos, versao)).openConnection() as HttpURLConnection
        try {
            ligacao.connectTimeout = 15_000
            ligacao.readTimeout = 30_000
            if (ligacao.responseCode != 200) return null
            val total = ligacao.contentLengthLong
            ligacao.inputStream.use { entrada ->
                parte.outputStream().use { saida ->
                    val pedaco = ByteArray(64 * 1024)
                    var lidos = 0L
                    while (true) {
                        val n = entrada.read(pedaco)
                        if (n < 0) break
                        saida.write(pedaco, 0, n)
                        lidos += n
                        if (total > 0) aoAndar((lidos * 100 / total).toInt())
                    }
                }
            }
            if (total > 0 && parte.length() != total) return null
            if (!parte.renameTo(destino)) return null
        } finally {
            ligacao.disconnect()
        }
        return destino.takeIf(::serve)
    }

    /** So aceita um arquivo inteiro, deste mesmo aplicativo e mais novo. A assinatura quem confere e o Android. */
    private fun serve(arquivo: File): Boolean {
        val pacote = contexto.packageManager.getPackageArchiveInfo(arquivo.path, 0) ?: return false
        return pacote.packageName == contexto.packageName &&
            PackageInfoCompat.getLongVersionCode(pacote) > BuildConfig.VERSION_CODE
    }

    /**
     * Entrega o arquivo ao instalador do Android. Se ele pedir confirmacao, [aoConfirmar] recebe a tela
     * para abrir. Quando a instalacao da certo o Android fecha o aplicativo, entao [aoTerminar] quase
     * sempre so chega com falso: a pessoa desistiu ou o Android recusou.
     */
    fun instalar(arquivo: File, aoConfirmar: (Intent) -> Unit, aoTerminar: (Boolean) -> Unit) {
        this.aoConfirmar = aoConfirmar
        this.aoTerminar = aoTerminar
        if (!escutando) {
            ContextCompat.registerReceiver(contexto, resposta, IntentFilter(ACAO), ContextCompat.RECEIVER_NOT_EXPORTED)
            escutando = true
        }
        Thread {
            try {
                val instalador = contexto.packageManager.packageInstaller
                val pedido = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                pedido.setAppPackageName(contexto.packageName)
                pedido.setSize(arquivo.length())
                // Da segunda atualizacao em diante, o Android 12 ou mais novo pode instalar sem perguntar.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    pedido.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                val numero = instalador.createSession(pedido)
                instalador.openSession(numero).use { sessao ->
                    sessao.openWrite("MeGuia.apk", 0, arquivo.length()).use { saida ->
                        arquivo.inputStream().use { it.copyTo(saida) }
                        sessao.fsync(saida)
                    }
                    val aviso = PendingIntent.getBroadcast(
                        contexto, numero, Intent(ACAO).setPackage(contexto.packageName),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    )
                    sessao.commit(aviso.intentSender)
                }
            } catch (erro: Exception) {
                Log.w("MeGuia", "Nao entregou a atualizacao ao Android", erro)
                principal.post { terminar(false) }
            }
        }.start()
    }

    private fun terminar(instalou: Boolean) {
        val avisar = aoTerminar
        aoConfirmar = null
        aoTerminar = null
        avisar?.invoke(instalou)
    }

    fun fechar() {
        aoConfirmar = null
        aoTerminar = null
        if (escutando) contexto.unregisterReceiver(resposta)
        escutando = false
    }

    private companion object {
        const val ACAO = "br.com.meguia.ATUALIZACAO"
    }
}
