package br.com.meguia.orientacao

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.atan2
import kotlin.math.hypot

/** Diz se o celular esta torto, pelo sensor de gravidade. */
class Nivel(contexto: Context) : SensorEventListener {
    private val sensores = contexto.getSystemService(SensorManager::class.java)
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f

    fun ligar() {
        val sensor = sensores.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensores.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun desligar() = sensores.unregisterListener(this)

    /** Giro no sentido do relogio, visto por quem olha para a tela. Zero se o celular esta deitado na mesa. */
    fun giro(rotacaoDaTela: Int): Float {
        val (x, y) = when (rotacaoDaTela) {
            Surface.ROTATION_90 -> -gy to gx
            Surface.ROTATION_180 -> -gx to -gy
            Surface.ROTATION_270 -> gy to -gx
            else -> gx to gy
        }
        if (hypot(x, y) < 4f) return 0f
        return Math.toDegrees(atan2(-x, y).toDouble()).toFloat()
    }

    /** Quanto a tela aponta para o teto. Zero com o celular reto, em pe ou deitado. */
    fun inclinacao(): Float = Math.toDegrees(atan2(gz, hypot(gx, gy)).toDouble()).toFloat()

    override fun onSensorChanged(evento: SensorEvent) {
        gx = evento.values[0]
        gy = evento.values[1]
        gz = evento.values[2]
    }

    override fun onAccuracyChanged(sensor: Sensor?, precisao: Int) = Unit
}