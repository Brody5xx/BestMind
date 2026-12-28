package com.luisell.bestmind

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale

/** Lee las tarjetas con la voz del propio teléfono, sin internet si la voz está instalada. */
class Voz(private val c: Context) {
    private var tts: TextToSpeech? = null
    private var lista = false
    private var espera: String? = null
    var alCambiar: ((Boolean) -> Unit)? = null
    var hablando = false; private set

    fun decir(texto: String) {
        if (tts == null) {
            espera = texto
            tts = TextToSpeech(c.applicationContext) { estado ->
                val t = tts
                val ok = estado == TextToSpeech.SUCCESS && t != null &&
                    listOf(Locale("es", "US"), Locale("es", "MX"), Locale("es", "ES"), Locale("es")).any { t.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }
                if (ok) {
                    lista = true
                    t!!.setSpeechRate(1.05f)
                    t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) = avisar(false)
                        @Deprecated("Deprecated in Java") override fun onError(id: String?) = avisar(false)
                    })
                    espera?.let { hablar(it) }
                } else {
                    t?.shutdown(); tts = null
                    avisar(false)
                    Toast.makeText(c, "Tu teléfono no tiene una voz en español. Instálala en Ajustes, Texto a voz.", Toast.LENGTH_LONG).show()
                }
                espera = null
            }
        } else if (lista) hablar(texto) else espera = texto
        avisar(true)
    }
    private fun hablar(t: String) { tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "t") }
    private fun avisar(si: Boolean) { hablando = si; alCambiar?.invoke(si) }
    fun callar() { espera = null; if (hablando) { tts?.stop(); avisar(false) } }
    fun cerrar() { alCambiar = null; tts?.shutdown(); tts = null }
}
