package br.com.meguia.edicao

import br.com.meguia.orientacao.Suave
import kotlin.math.abs

/**
 * Durante a gravacao, percebe quando a pessoa sai de onde estava falando.
 * No fim do video isso e ela se levantando para parar a gravacao.
 */
class SaiuDoLugar {
    private val x = Suave(5000f)
    private val tamanho = Suave(5000f)
    private var ultimaMs = 0L
    private var saiuMs: Long? = null
    private var voltouMs: Long? = null

    fun reiniciar() {
        x.limpar()
        tamanho.limpar()
        saiuMs = null
        voltouMs = null
    }

    fun atualizar(novoX: Float?, novoTamanho: Float?, agoraMs: Long) {
        val dt = agoraMs - ultimaMs
        ultimaMs = agoraMs
        val refX = x.valor
        val refTamanho = tamanho.valor
        val visto = novoX != null && novoTamanho != null
        val noLugar = visto && (refX == null || refTamanho == null ||
            (abs(novoX!! - refX) < 0.15f && novoTamanho!! / refTamanho in 0.75f..1.3f))
        if (!noLugar) {
            voltouMs = null
            val saiu = saiuMs ?: agoraMs.also { saiuMs = it }
            // Mudou de lugar e continuou gravando: o lugar agora e outro.
            if (visto && agoraMs - saiu > 15_000) reiniciar()
            return
        }
        x.somar(novoX!!, dt)
        tamanho.somar(novoTamanho!!, dt)
        if (saiuMs != null) {
            val voltou = voltouMs ?: agoraMs.also { voltouMs = it }
            if (agoraMs - voltou >= 500) {
                saiuMs = null
                voltouMs = null
            }
        }
    }

    /** Ha quanto tempo a pessoa esta fora do lugar, ou nulo se ainda esta nele. */
    fun haQuantoMs(agoraMs: Long): Long? = saiuMs?.let { agoraMs - it }
}