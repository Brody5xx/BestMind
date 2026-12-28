package com.luisell.bestmind

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Sonidos cortos hechos por la propia app. Callan si el teléfono está en silencio o vibración. */
class Sonido(private val c: Context, private val encendido: () -> Boolean) {
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "sonido").apply { isDaemon = true } }
    private val r = 32000

    fun acierto(combo: Int) { val b = 523.25 * Math.pow(2.0, min(combo - 1, 7) * 2 / 12.0); tocar(listOf(b, b * 1.26, b * 1.5), 65, 0.28) }
    fun fallo() = tocar(listOf(220.0, 185.0), 90, 0.22)
    fun nivel() = tocar(listOf(523.25, 659.25, 783.99, 1046.5, 1318.5), 85, 0.3)
    fun golpe(n: Int) = tocar(listOf(300.0 + 110 * n), 60, 0.3)
    fun premio(rareza: Int) = tocar(listOf(587.3, 740.0, 880.0, 1174.7, 1480.0, 1760.0).take(3 + rareza), 75, 0.3)
    fun mensaje() = tocar(listOf(880.0), 40, 0.12)
    fun cerrar() { hilo.shutdown() }

    private fun tocar(notas: List<Double>, paso: Int, fuerza: Double) {
        if (!encendido() || hilo.isShutdown) return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        hilo.execute {
            try {
                val cola = r * 260 / 1000; val sep = r * paso / 1000
                val n = sep * notas.size + cola
                val mezcla = DoubleArray(n)
                notas.forEachIndexed { k, f ->
                    val ini = k * sep
                    for (i in 0 until min(cola, n - ini)) {
                        val s = i / r.toDouble()
                        val sube = min(1.0, s / 0.004); val baja = exp(-s * 15)
                        mezcla[ini + i] += (sin(2 * PI * f * s) + 0.25 * sin(4 * PI * f * s)) * sube * baja * fuerza
                    }
                }
                val pcm = ShortArray(n) { (mezcla[it].coerceIn(-1.0, 1.0) * 32000).toInt().toShort() }
                val t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(r).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build()
                t.write(pcm, 0, n); t.play()
                Thread.sleep(n * 1000L / r + 60)
                t.release()
            } catch (e: Exception) { /* sin sonido, el juego sigue igual */ }
        }
    }
}
