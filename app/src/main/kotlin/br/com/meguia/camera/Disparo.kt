package br.com.meguia.camera

import android.view.KeyEvent

/** Quais teclas valem como o botao grande da tela. Sem Android de verdade, para poder testar. */
object Disparo {

    /**
     * O botao do pau de selfie e o controle Bluetooth chegam ao Android como tecla: a maioria
     * manda "aumentar volume", alguns mandam "Enter", e ha os que mandam as duas juntas.
     * [externo]: a tecla veio de um aparelho ligado ao celular, e nao dos botoes dele.
     * [teclado]: esse aparelho e um teclado completo, em que Enter tem outro uso.
     * [naMao]: no modo selfie, os botoes de volume do proprio celular tambem disparam.
     */
    fun dispara(tecla: Int, externo: Boolean, teclado: Boolean, naMao: Boolean): Boolean = when (tecla) {
        KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_HEADSETHOOK -> true
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> externo || naMao
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> externo && !teclado
        else -> false
    }

    /** Controle que manda duas teclas no mesmo aperto nao pode comecar e cancelar em seguida. */
    fun repetido(agoraMs: Long, ultimoMs: Long?) = ultimoMs != null && agoraMs - ultimoMs < 800
}
