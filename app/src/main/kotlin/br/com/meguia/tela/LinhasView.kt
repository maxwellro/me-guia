package br.com.meguia.tela

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import br.com.meguia.orientacao.Ponto
import br.com.meguia.rosto.Marcas

/** Desenha as linhas do rosto e dos ombros por cima da imagem. Nao aparece no video nem na foto. */
class LinhasView(contexto: Context, atributos: AttributeSet?) : View(contexto, atributos) {

    private val dp = resources.displayMetrics.density
    private val traco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * dp
        strokeCap = Paint.Cap.ROUND
    }
    private val fio = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * dp
    }
    private var riscos = FloatArray(0)
    private val bolinha = Paint(Paint.ANTI_ALIAS_FLAG)
    private val centro = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(128, 255, 255, 255)
        strokeWidth = 1.5f * dp
    }
    private val area = RectF()
    private var marcas: Marcas? = null
    private var espelhar = false
    private var certo = false

    fun mostrar(novas: Marcas?, espelhada: Boolean, centralizado: Boolean) {
        marcas = novas
        espelhar = espelhada
        certo = centralizado
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val m = marcas ?: return
        // Mesmo encaixe da imagem (FIT_CENTER).
        val largura = minOf(width.toFloat(), height * m.proporcao)
        val altura = largura / m.proporcao
        area.set((width - largura) / 2, (height - altura) / 2, (width + largura) / 2, (height + altura) / 2)

        canvas.drawLine(area.centerX(), area.top, area.centerX(), area.bottom, centro)

        val cor = if (certo) Color.rgb(0, 230, 118) else Color.rgb(255, 212, 0)
        traco.color = cor
        bolinha.color = cor
        fio.color = cor
        fio.alpha = 150

        val a = px(m.esquerda)
        val b = px(m.direita)
        if (m.malha != null && m.ligacoes != null) {
            escanear(canvas, m.malha, m.ligacoes)
        } else {
            canvas.drawRoundRect(minOf(a, b), py(m.topo), maxOf(a, b), py(m.base), 16 * dp, 16 * dp, traco)
            ligar(canvas, m.rosto)
        }
        val direito = m.ombroDireito
        val esquerdo = m.ombroEsquerdo
        if (direito != null && esquerdo != null) {
            ligar(canvas, listOf(direito, esquerdo))
            // Do meio dos ombros ate o queixo.
            canvas.drawLine(
                px((direito.x + esquerdo.x) / 2), py((direito.y + esquerdo.y) / 2),
                px((m.esquerda + m.direita) / 2), py(m.base), traco,
            )
        }
    }

    /** A malha do scanner facial, por cima do rosto. */
    private fun escanear(canvas: Canvas, malha: FloatArray, ligacoes: IntArray) {
        if (riscos.size != ligacoes.size * 2) riscos = FloatArray(ligacoes.size * 2)
        ligacoes.forEachIndexed { i, ponto ->
            riscos[i * 2] = px(malha[ponto * 2])
            riscos[i * 2 + 1] = py(malha[ponto * 2 + 1])
        }
        canvas.drawLines(riscos, fio)
    }

    private fun ligar(canvas: Canvas, pontos: List<Ponto>) {
        pontos.zipWithNext { p, q -> canvas.drawLine(px(p.x), py(p.y), px(q.x), py(q.y), traco) }
        pontos.forEach { canvas.drawCircle(px(it.x), py(it.y), 5 * dp, bolinha) }
    }

    private fun px(x: Float) = area.left + (if (espelhar) 1 - x else x) * area.width()
    private fun py(y: Float) = area.top + y * area.height()
}
