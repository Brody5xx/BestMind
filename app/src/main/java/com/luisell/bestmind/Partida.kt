package com.luisell.bestmind

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Random
import kotlin.math.min
import kotlin.math.sin

/** Cara de un jugador: parpadea y cambia de ánimo según cómo le va. */
class Cara(c: Context, private val color: Int, private val tipo: Int) : View(c) {
    /** De -1 (triste) a 1 (feliz). */
    var animo = 0.3f; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val q = Path()
    private val tinta = 0xFF20121C.toInt()
    companion object { const val YO = -1 }
    override fun onDraw(cv: Canvas) {
        val t = SystemClock.uptimeMillis() / 1000f + tipo * 1.7f
        val u = min(width, height) / 11f; val x = width / 2f; val y = height / 2f + u * 0.4f + u * 0.12f * sin(t * 2.2f)
        p.style = Paint.Style.FILL; p.color = conAlfa(color, 60); cv.drawCircle(x, y, u * 4.7f, p)
        p.color = color; cv.drawCircle(x, y, u * 4f, p)
        p.color = tinta
        if (tipo == YO) for (k in 0..4) cv.drawCircle(x + u * (-2.5f + 1.25f * k), y - u * (3.1f + 0.75f * sin(3.1416f * k / 4)), u * 1.05f, p)
        else when (tipo % 6) {
            0 -> { q.rewind(); q.moveTo(x - u * 3.6f, y - u * 1.8f); q.cubicTo(x - u * 2.6f, y - u * 5.4f, x + u * 2.6f, y - u * 5.4f, x + u * 3.6f, y - u * 1.8f); q.cubicTo(x + u, y - u * 3.2f, x - u, y - u * 3.2f, x - u * 3.6f, y - u * 1.8f); cv.drawPath(q, p) }
            1 -> for (s in intArrayOf(-1, 1)) { cv.drawCircle(x + s * u * 3.1f, y - u * 3.1f, u * 1.35f, p) }
            2 -> { cv.drawRoundRect(x - u * 2.6f, y - u * 5.2f, x + u * 2.6f, y - u * 3f, u * 0.5f, u * 0.5f, p); cv.drawRoundRect(x - u * 4f, y - u * 3.3f, x + u * 4f, y - u * 2.7f, u * 0.3f, u * 0.3f, p) }
            3 -> { q.rewind(); q.moveTo(x - u * 3.4f, y - u * 2.2f); for (k in 0..4) { q.lineTo(x + u * (-2.7f + k * 1.36f), y - u * 5f); q.lineTo(x + u * (-2.04f + k * 1.36f), y - u * 3f) }; q.lineTo(x + u * 3.3f, y - u * 2.2f); q.close(); cv.drawPath(q, p) }
            4 -> { p.style = Paint.Style.STROKE; p.strokeWidth = u * 0.4f; cv.drawCircle(x - u * 1.5f, y - u * 0.5f, u * 1.15f, p); cv.drawCircle(x + u * 1.5f, y - u * 0.5f, u * 1.15f, p); cv.drawLine(x - u * 0.35f, y - u * 0.5f, x + u * 0.35f, y - u * 0.5f, p); p.style = Paint.Style.FILL }
            5 -> { cv.drawRoundRect(x - u * 3.9f, y - u * 2.6f, x + u * 3.9f, y - u * 1.6f, u * 0.4f, u * 0.4f, p) }
        }
        val abre = if ((t % 3.3f + 3.3f) % 3.3f < 0.13f) 0.12f else 1f
        for (s in intArrayOf(-1, 1)) cv.drawOval(x + s * u * 1.5f - u * 0.48f, y - u * 0.5f - u * 0.65f * abre, x + s * u * 1.5f + u * 0.48f, y - u * 0.5f + u * 0.65f * abre, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = u * 0.5f; p.strokeCap = Paint.Cap.ROUND
        q.rewind(); q.moveTo(x - u * 1.5f, y + u * (1.6f - 0.35f * animo)); q.quadTo(x, y + u * (1.6f + 1.5f * animo), x + u * 1.5f, y + u * (1.6f - 0.35f * animo)); cv.drawPath(q, p)
        p.style = Paint.Style.FILL
        postInvalidateOnAnimation()
    }
}

enum class Modo { DUELO, CONTRARRELOJ, RETO }

/** Una partida a pantalla completa: duelo, contrarreloj o reto con código. */
class Partida(
    c: Context, private val a: Anfitrion, private val modo: Modo, private val rival: Rival?,
    private val semilla: Int, private val marcaAmigo: Int?, private val otra: (Partida) -> Unit, private val salir: () -> Unit
) : FrameLayout(c) {
    private val pr = a.progreso
    private val fondo = Fondo(c).apply { tema = if (modo == Modo.DUELO) Tema.ENGANOS else if (modo == Modo.RETO) Tema.MEMORIA else Tema.LECTURA }
    private val acento = fondo.tema.acento
    private val caja = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val chica = resources.configuration.let { it.screenHeightDp / it.fontScale < 700 }
    private val azar = Random()
    private val rondas = if (modo == Modo.DUELO) Arena.RONDAS else Arena.RONDAS_RETO
    private val preguntas = when (modo) {
        Modo.RETO -> Arena.preguntas(pr.extra.rapidas, semilla.toLong(), rondas)
        Modo.DUELO -> Arena.preguntas(pr.extra.rapidas, azar.nextLong(), rondas, pr.usadas)
        else -> Arena.preguntas(pr.extra.rapidas, azar.nextLong(), pr.extra.rapidas.size, pr.usadas)
    }
    private var i = 0
    var mios = 0; private set
    var suyos = 0; private set
    private var seguidas = 0; private var mejorSerie = 0; private var buenas = 0
    private val falladas = ArrayList<Rapida>()
    private var respondida = true
    private var viva = true
    var terminada = false; private set

    private val yo = Cara(c, CREMA, Cara.YO)
    private val el = Cara(c, rival?.color ?: Tema.VOCABULARIO.acento, rival?.num ?: 7)
    private val misPuntos = marcador(); private val susPuntos = marcador()
    private val estado = texto(c, "", 14f, 0xCCFFF6EC.toInt(), MEDIA).apply { gravity = Gravity.CENTER }
    private val vuelta = texto(c, "", 15f, CREMA, MEDIA).apply { gravity = Gravity.CENTER }
    private val barra = Tiempo(c, acento)
    private val tipo = texto(c, "", 14f, acento, MEDIA)
    private val frase = texto(c, "", if (chica) 23f else 28f, CREMA, SERIF)
    private val botones = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val nota = texto(c, "", if (chica) 14.5f else 16f, 0xFFF3E4D8.toInt())
    private var opciones = listOf<Pair<Int, TextView>>()

    // Rival de esta ronda
    private var rivalMs = 0L; private var rivalBien = false; private var rivalListo = false
    private var inicio = 0L
    private var finTotal = 0L
    private val citas = ArrayList<Runnable>()

    init {
        isClickable = true; defaultFocusHighlightEnabled = false; fondo.oculto = true
        addView(fondo, LayoutParams(MATCH_PARENT, MATCH_PARENT)); addView(caja, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        caja.setPadding(dp(24), a.margenArriba + dp(8), dp(24), a.margenAbajo + dp(20))
        presentar()
    }
    private fun marcador() = texto(context, "0", if (chica) 24f else 30f, CREMA, SERIF).apply { gravity = Gravity.CENTER; maxLines = 1 }
    private fun luego(ms: Long, f: () -> Unit) { val r = Runnable { if (viva) f() }; citas.add(r); postDelayed(r, ms) }
    fun cerrar() { viva = false; citas.forEach { removeCallbacks(it) }; removeCallbacks(tic); fondo.mover(false) }
    private fun ocupar() { cerrar(); salir() }

    private fun cabecera(titulo: String) {
        caja.removeAllViews()
        val f = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        f.addView(texto(context, titulo, 17f, CREMA, MEDIA), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val x = ImageView(context).apply { setImageDrawable(icono(R.drawable.ic_cerrar, CREMA)); scaleType = ImageView.ScaleType.CENTER; contentDescription = "Salir de la partida" }
        x.alTocar { ocupar() }
        f.addView(x, dp(48), dp(48)); caja.sumar(f)
    }
    private fun espacio(peso: Float = 1f) = caja.addView(View(context), LinearLayout.LayoutParams(1, 0, peso))
    private fun saltar(v: View, espera: Long = 0) { v.scaleX = 0.5f; v.scaleY = 0.5f; v.alpha = 0f; v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(espera).setDuration(360).setInterpolator(REBOTE).start() }
    private fun suelta(v: View) = (v.parent as? android.view.ViewGroup)?.removeView(v)

    // ---------------- Presentación ----------------
    private fun presentar() {
        fondo.mover(true)
        cabecera("")
        espacio()
        val (t, d) = when (modo) {
            Modo.DUELO -> "Tú contra ${rival!!.nombre}" to "\"${rival.reto}\""
            Modo.CONTRARRELOJ -> "60 segundos" to if (pr.recordTiempo > 0) "Tu récord: ${pr.recordTiempo}. Si fallas, pierdes 3 segundos." else "Responde todo lo que puedas. Si fallas, pierdes 3 segundos."
            Modo.RETO -> (if (marcaAmigo != null) "Supera ${marcaAmigo} puntos" else "Reto entre amigos") to if (marcaAmigo != null) "Tu amigo respondió estas mismas $rondas preguntas." else "Responde $rondas preguntas. Al final te doy un código para tu amigo."
        }
        if (modo != Modo.CONTRARRELOJ) {
            val f = LinearLayout(context).apply { gravity = Gravity.CENTER }
            f.addView(yo, dp(116), dp(116)); f.addView(texto(context, "VS", 26f, acento, SERIF).apply { gravity = Gravity.CENTER }, dp(64), WRAP_CONTENT); f.addView(el, dp(116), dp(116))
            caja.sumar(f); saltar(yo); saltar(el, 150)
        }
        val tt = texto(context, t, if (chica) 32f else 38f, CREMA, SERIF).apply { gravity = Gravity.CENTER }
        caja.sumar(tt, arriba = 22); caja.sumar(texto(context, d, 17f, 0xFFF3E4D8.toInt()).apply { gravity = Gravity.CENTER }, arriba = 10)
        espacio()
        caja.sumar(accion("Empezar", true) { contar(3) })
    }
    private fun contar(n: Int) {
        cabecera(""); espacio()
        val v = texto(context, if (n > 0) "$n" else "¡Ya!", 96f, acento, SERIF).apply { gravity = Gravity.CENTER }
        caja.sumar(v); espacio(); saltar(v); a.sonido.golpe(4 - n)
        luego(520) { if (n > 0) contar(n - 1) else { armarMesa(); ronda() } }
    }
    private fun accion(t: String, fuerte: Boolean, f: () -> Unit) = texto(context, t, 16.5f, if (fuerte) fondo.tema.abajo else CREMA, MEDIA).apply {
        gravity = Gravity.CENTER; isClickable = true; minHeight = dp(56); fondo(if (fuerte) acento else 0x24FFFFFF, 18f); alTocar(f)
    }

    // ---------------- Mesa ----------------
    private fun armarMesa() {
        cabecera(when (modo) { Modo.DUELO -> "Duelo"; Modo.CONTRARRELOJ -> "Contrarreloj"; else -> "Reto" })
        suelta(yo); suelta(el)
        val f = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val lado = dp(if (chica) 54 else 66)
        fun columna(cara: View?, n: String, m: TextView) = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            if (cara != null) addView(cara, lado, lado)
            addView(texto(context, n, 14f, 0xCCFFF6EC.toInt(), MEDIA).apply { gravity = Gravity.CENTER; maxLines = 1 }); addView(m)
        }
        val medio = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; addView(vuelta); addView(estado) }
        when (modo) {
            Modo.DUELO -> { f.addView(columna(yo, "Tú", misPuntos), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); f.addView(medio, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.2f)); f.addView(columna(el, rival!!.nombre, susPuntos), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
            else -> { f.addView(columna(yo, "Tus puntos", misPuntos), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); f.addView(medio, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.2f)) }
        }
        caja.sumar(f, arriba = 2)
        espacio()
        caja.sumar(tipo); caja.sumar(frase, arriba = 6)
        caja.sumar(barra, h = dp(6), arriba = 18); caja.sumar(botones, arriba = 16)
        nota.minLines = if (modo == Modo.CONTRARRELOJ) 1 else 3; caja.sumar(nota, arriba = 14)
        misPuntos.text = "0"; susPuntos.text = "0"
        if (modo == Modo.CONTRARRELOJ) { vuelta.textSize = if (chica) 34f else 42f; vuelta.typeface = SERIF }
        if (modo == Modo.CONTRARRELOJ) { finTotal = SystemClock.uptimeMillis() + 60_000; estado.text = if (pr.recordTiempo > 0) "Récord: ${pr.recordTiempo}" else "Tu primer récord" }
        postOnAnimation(tic)
    }
    private val doble get() = modo != Modo.CONTRARRELOJ && i == rondas - 1

    private fun ronda() {
        val q = preguntas[i % preguntas.size]
        pr.marcarUsada(q.id)
        respondida = false; nota.text = ""
        tipo.text = q.tipo; frase.text = q.frase
        if (modo != Modo.CONTRARRELOJ) { vuelta.text = if (doble) "Última: vale doble" else "${i + 1} de $rondas"; vuelta.setTextColor(if (doble) acento else CREMA) }
        botones.removeAllViews()
        opciones = q.orden(azar).map { op ->
            val b = texto(context, q.opciones[op], if (chica) 15.5f else 17f, CREMA, MEDIA).apply {
                gravity = Gravity.CENTER; minHeight = dp(if (chica) 52 else 60); setPadding(dp(14), dp(9), dp(14), dp(9)); isClickable = true; fondo(0x26FFFFFF, 18f, 0x40FFFFFF)
            }
            b.alTocar { responder(op, b) }
            op to b
        }
        botones.orientation = if (q.corta) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        opciones.forEachIndexed { k, (_, b) ->
            botones.addView(b, if (q.corta) LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (k > 0) marginStart = dp(10) } else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (k > 0) topMargin = dp(9) })
        }
        frase.alpha = 0f; frase.translationX = dp(30f); frase.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(SUAVE).start()
        inicio = SystemClock.uptimeMillis()
        if (rival != null) {
            rivalMs = (rival.desde + azar.nextInt(rival.hasta - rival.desde)).toLong(); rivalBien = azar.nextInt(100) < rival.acierto; rivalListo = false
            estado.text = "${rival.nombre} piensa..."; el.animo = 0.2f
        }
    }

    /** Late en cada cuadro: mueve el tiempo y avisa cuando el rival ya respondió. */
    private val tic: Runnable = object : Runnable {
        override fun run() {
            if (!viva || terminada) return
            val t = SystemClock.uptimeMillis()
            if (modo == Modo.CONTRARRELOJ) {
                val r = finTotal - t
                barra.f = (r / 60_000f).coerceIn(0f, 1f); vuelta.text = "${(r / 1000 + 1).coerceIn(0, 60)} s"
                if (r <= 0) { final(); return }
            } else if (!respondida) {
                val d = t - inicio
                barra.f = (1 - d / Arena.MS.toFloat()).coerceIn(0f, 1f)
                if (rival != null && !rivalListo && d >= rivalMs) { rivalListo = true; estado.text = "${rival.nombre} ya respondió"; a.sonido.mensaje() }
                if (d >= Arena.MS) responder(-1, null)
            }
            postOnAnimation(this)
        }
    }

    private fun responder(op: Int, b: View?) {
        if (respondida || terminada) return
        respondida = true
        val q = preguntas[i % preguntas.size]; val bien = op == 0
        val resta = 1 - (SystemClock.uptimeMillis() - inicio) / Arena.MS.toFloat()
        opciones.forEach { (o, v) ->
            v.isClickable = false
            when (o) { 0 -> { v.fondo(acento, 18f); v.setTextColor(fondo.tema.abajo) }; op -> v.fondo(0x40FF5A5A, 18f, 0xFFFF9A9A.toInt()); else -> v.setTextColor(0x99FFF6EC.toInt()) }
        }
        if (bien) { seguidas++; buenas++; mejorSerie = maxOf(mejorSerie, seguidas) } else { seguidas = 0; if (falladas.none { it.id == q.id }) falladas.add(q) }
        val gana = if (modo == Modo.CONTRARRELOJ) (if (bien) 10 * min(seguidas, 5) else 0) else Arena.puntos(bien, resta, doble)
        mios += gana; subir(misPuntos, mios); yo.animo = if (bien) 1f else -0.9f
        if (bien) {
            a.sonido.acierto(seguidas); a.acierto(b!!, acento); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            nota.text = if (modo == Modo.CONTRARRELOJ) (if (seguidas > 1) "+$gana  Serie de $seguidas" else "+$gana") else "+$gana  ${if (resta > 0.7f) "¡Rapidísimo!" else "¡Bien!"}"
        } else {
            a.sonido.fallo(); performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            if (modo == Modo.CONTRARRELOJ) { finTotal -= 3000; nota.text = "-3 segundos" } else nota.text = (if (op < 0) "Se acabó el tiempo. " else "") + q.explica
        }
        if (rival != null) {
            val g = Arena.puntos(rivalBien, 1 - rivalMs / Arena.MS.toFloat(), doble)
            suyos += g; subir(susPuntos, suyos); el.animo = if (rivalBien) 1f else -0.9f
            estado.text = if (rivalBien) "${rival.nombre} acertó: +$g" else "${rival.nombre} falló"
        }
        i++
        val sigue = { if (modo != Modo.CONTRARRELOJ && i >= rondas) final() else ronda() }
        luego(if (modo == Modo.CONTRARRELOJ) (if (bien) 260L else 650L) else if (bien) 1150L else 2900L) { if (!terminada) sigue() }
    }
    private fun subir(v: TextView, n: Int) { v.text = "$n"; v.scaleX = 1.3f; v.scaleY = 1.3f; v.animate().scaleX(1f).scaleY(1f).setDuration(350).setInterpolator(REBOTE).start() }

    // ---------------- Final ----------------
    private fun final() {
        if (terminada) return
        terminada = true
        val gano = when (modo) { Modo.DUELO -> mios > suyos; Modo.CONTRARRELOJ -> mios > pr.recordTiempo; Modo.RETO -> marcaAmigo == null || mios > marcaAmigo }
        val empate = (modo == Modo.DUELO && mios == suyos) || (modo == Modo.RETO && mios == marcaAmigo)
        val sube = modo == Modo.DUELO && gano && rival!!.num == pr.rivalActual
        val premio = when (modo) {
            Modo.DUELO -> pr.cerrarDuelo(rival!!, gano)
            Modo.CONTRARRELOJ -> pr.cerrarTiempo(mios)
            Modo.RETO -> pr.sumar(if (marcaAmigo != null && gano) 40 else 15)
        }
        cabecera(when (modo) { Modo.DUELO -> "Duelo"; Modo.CONTRARRELOJ -> "Contrarreloj"; else -> "Reto" })
        val dentro = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        fun poner(v: View, arriba: Int) = dentro.sumar(v, arriba = arriba)
        fun centro(t: String, s: Float, col: Int, l: android.graphics.Typeface? = null) = texto(context, t, s, col, l).apply { gravity = Gravity.CENTER }
        suelta(yo); suelta(el)
        yo.animo = if (gano) 1f else if (empate) 0f else -0.8f; el.animo = if (empate) 0f else if (gano) -1f else 1f
        val caras = LinearLayout(context).apply { gravity = Gravity.CENTER }
        val g = dp(if (chica) 92 else 112)
        caras.addView(yo, g, g); if (modo == Modo.DUELO) caras.addView(el, LinearLayout.LayoutParams(g, g).apply { marginStart = dp(26) })
        poner(caras, 4)
        val titulo = centro(when {
            empate -> "Empate"
            modo == Modo.CONTRARRELOJ -> if (gano) "¡Nuevo récord!" else "$mios puntos"
            modo == Modo.RETO && marcaAmigo == null -> "$mios puntos"
            gano -> "¡Ganaste!"
            else -> "Ganó ${rival?.nombre ?: "tu amigo"}"
        }, if (chica) 34f else 42f, if (gano) acento else CREMA, SERIF)
        poner(titulo, 10); saltar(titulo)
        poner(centro(when (modo) {
            Modo.DUELO -> "$mios a $suyos. Acertaste $buenas de $rondas."
            Modo.CONTRARRELOJ -> (if (gano) "$mios puntos. " else "Tu récord es ${pr.recordTiempo}. ") + "$buenas aciertos y una serie de $mejorSerie."
            Modo.RETO -> if (marcaAmigo != null) "$mios contra $marcaAmigo. Acertaste $buenas de $rondas." else "Acertaste $buenas de $rondas. Ahora le toca a tu amigo."
        }, 17f, 0xFFF3E4D8.toInt()), 8)
        poner(centro("+$premio puntos para tu liga", 16f, Tema.VOCABULARIO.acento, MEDIA), 8)
        if (sube && rival!!.num < 9) poner(centro("Nuevo rival: ${Arena.rivales[rival.num + 1].nombre}, ${Arena.rivales[rival.num + 1].apodo}", 16f, CREMA, MEDIA), 8)
        if (falladas.isNotEmpty()) {
            poner(texto(context, "Para ganar la próxima", 17f, CREMA, SERIF), 24)
            falladas.take(6).forEach { q ->
                val v = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; fondo(0x1FFFFFFF, 16f); setPadding(dp(16), dp(11), dp(16), dp(13)) }
                v.sumar(texto(context, q.frase, 15f, 0xCCFFF6EC.toInt())); v.sumar(texto(context, q.opciones[0], 16f, acento, MEDIA), arriba = 2); v.sumar(texto(context, q.explica, 15f), arriba = 2)
                poner(v, 8)
            }
        }
        caja.addView(ScrollView(context).apply { isVerticalScrollBarEnabled = false; addView(dentro) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        when (modo) {
            Modo.DUELO -> caja.sumar(accion(if (sube && rival!!.num < 9) "Retar a ${Arena.rivales[rival.num + 1].nombre}" else "Revancha", true) { cerrar(); otra(this) }, arriba = 12)
            Modo.CONTRARRELOJ -> caja.sumar(accion("Otra vez", true) { cerrar(); otra(this) }, arriba = 12)
            Modo.RETO -> caja.sumar(accion("Enviar reto a un amigo", true) { a.compartir(Arena.codigo(semilla, mios, pr.extra.rapidas.size), mios) }, arriba = 12)
        }
        caja.sumar(accion("Salir", false) { ocupar() }, arriba = 9)
        if (gano) { a.sonido.nivel(); a.acierto(titulo, acento); luego(400) { a.acierto(titulo, CREMA) } } else a.sonido.fallo()
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
    /** Quién sigue después de un duelo: el próximo si ganó, el mismo si no. */
    fun siguiente(): Rival? = rival?.let { if (mios > suyos && it.num < 9) Arena.rivales[it.num + 1] else it }
}

/** Invitación a un duelo que aparece en el feed. */
class PaginaDuelo(c: Context, a: Anfitrion) : PaginaVista(c, a) {
    init {
        val r = Arena.rivales[a.progreso.rivalActual]
        fondo.tema = Tema.ENGANOS; val col = Tema.ENGANOS.acento
        caja.sumar(Cara(c, r.color, r.num), dp(if (chica) 120 else 150), dp(if (chica) 120 else 150))
        caja.sumar(etiqueta("Duelo ${r.num + 1} de 10", col), WRAP_CONTENT, arriba = 12)
        caja.sumar(texto(c, "${r.nombre}, ${r.apodo}, te reta", if (chica) 28f else 36f, CREMA, SERIF), arriba = 12)
        caja.sumar(texto(c, "\"${r.reto}\"", 18f, 0xFFF3E4D8.toInt()), arriba = 10)
        fun boton(t: String, fuerte: Boolean, f: () -> Unit) = texto(c, t, 16.5f, if (fuerte) Tema.ENGANOS.abajo else CREMA, MEDIA).apply { gravity = Gravity.CENTER; isClickable = true; minHeight = dp(56); fondo(if (fuerte) col else 0x24FFFFFF, 18f); alTocar(f) }
        caja.sumar(boton("Aceptar duelo", true) { a.duelo() }, arriba = 24)
        caja.sumar(boton("Contrarreloj de 60 segundos", false) { a.contrarreloj() }, arriba = 10)
    }
}
