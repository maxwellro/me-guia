package br.com.meguia.orientacao

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Mede a luz do lugar com o sensor que fica na frente do celular. */
class SensorDeLuz(contexto: Context) : SensorEventListener {
    private val sensores = contexto.getSystemService(SensorManager::class.java)

    /** Em lux. Nulo se o celular nao tem o sensor ou ele ainda nao mediu. */
    var lux: Float? = null
        private set

    fun ligar() {
        val sensor = sensores.getDefaultSensor(Sensor.TYPE_LIGHT) ?: return
        sensores.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun desligar() {
        sensores.unregisterListener(this)
        lux = null
    }

    override fun onSensorChanged(evento: SensorEvent) {
        lux = evento.values[0]
    }

    override fun onAccuracyChanged(sensor: Sensor?, precisao: Int) = Unit
}

/**
 * Decide se esta escuro a ponto de oferecer o flash. A camera clareia a imagem
 * sozinha, entao so o rosto na imagem nao basta: no escuro ela nem acha o rosto.
 * Uma sala a noite tem de 50 a 150 lux. Os limites sao ponto de partida.
 */
class Escuro(
    private val luxEscuro: Float = 15f,
    private val luxClaro: Float = 60f,
    private val imagemEscura: Float = 40f,
    private val confirmarMs: Long = 3000,
) {
    private var desdeMs: Long? = null

    /** [rostoEscuro] ja vem confirmado pelo avaliador. [imagem]: claridade geral, de 0 a 255. */
    fun atualizar(lux: Float?, imagem: Float?, rostoEscuro: Boolean, agoraMs: Long): Boolean {
        if (rostoEscuro) return true
        // Imagem preta em lugar claro e um dedo na frente da camera.
        val escuro = (lux != null && lux < luxEscuro) ||
            (imagem != null && imagem < imagemEscura && (lux == null || lux < luxClaro))
        if (!escuro) {
            desdeMs = null
            return false
        }
        val desde = desdeMs ?: agoraMs.also { desdeMs = it }
        return agoraMs - desde >= confirmarMs
    }
}