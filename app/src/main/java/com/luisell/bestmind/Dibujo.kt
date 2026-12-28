package com.luisell.bestmind

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.SystemClock
import android.text.SpannableString
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.TextView
import android.animation.ValueAnimator
import java.util.Random
import kotlin.math.*

val CREMA = 0xFFFFF6EC.toInt()
val SUAVE = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
val REBOTE = PathInterpolator(0.3f, 1.5f, 0.5f, 1f)

fun View.dp(v: Float) = v * resources.displayMetrics.density
fun View.dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
fun conAlfa(color: Int, a: Int) = (color and 0xFFFFFF) or (a shl 24)

fun View.fondo(color: Int, radio: Float, borde: Int = 0) {
    val g = GradientDrawable().apply { setColor(color); cornerRadius = dp(radio); if (borde != 0) setStroke(dp(1), borde) }
    background = if (isClickable) RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null) else g
}

/** Se hunde un poco al tocarlo. */
fun View.alTocar(accion: () -> Unit) {
    isClickable = true
    setOnClickListener {
        animate().cancel()
        scaleX = 0.94f; scaleY = 0.94f
        animate().scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(REBOTE).start()
        accion()
    }
}

/** Fondo vivo: cada tema tiene su propio dibujo. Solo se mueve en la página que se está viendo. */
class Fondo(c: Context) : View(c) {
    var tema = Tema.MEMORIA
        set(v) { field = v; preparar(); invalidate() }
    /** Sin dibujo, solo el color. */
    var oculto = false
    /** Altura donde empieza el texto. */
    var textoDesde = 0f
        set(v) { if (v != field) { field = v; invalidate() } }
    private val sombra = Paint()
    private var andando = false
    private var antes = 0L
    private var t = 0f
    private val base = Paint()
    private val luz = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val lleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("serif", Typeface.BOLD); textAlign = Paint.Align.CENTER }
    private val rnd = FloatArray(200).also { a -> val r = Random(7); for (i in a.indices) a[i] = r.nextFloat() }
    private val nx = FloatArray(16); private val ny = FloatArray(16)
    private val camino = Path()

    fun mover(si: Boolean) {
        if (si == andando) return
        andando = si; antes = SystemClock.uptimeMillis()
        if (si) postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = preparar()
    private fun preparar() {
        if (width == 0) return
        base.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), tema.arriba, tema.abajo, Shader.TileMode.CLAMP)
        sombra.shader = LinearGradient(0f, 0f, 0f, dp(110f), conAlfa(tema.abajo, 0), conAlfa(tema.abajo, 225), Shader.TileMode.CLAMP)
        luz.shader = RadialGradient(0f, 0f, 1f, conAlfa(tema.acento, 58), conAlfa(tema.acento, 0), Shader.TileMode.CLAMP)
    }

    override fun onDraw(cv: Canvas) {
        if (andando) {
            val a = SystemClock.uptimeMillis()
            t += min(a - antes, 50L) / 1000f; antes = a
        }
        val w = width.toFloat(); val h = height.toFloat()
        cv.drawRect(0f, 0f, w, h, base)
        mancha(cv, w * (0.85f + 0.12f * sin(t * 0.35f)), h * (0.14f + 0.04f * cos(t * 0.3f)), w * 0.75f)
        mancha(cv, w * (0.1f + 0.1f * cos(t * 0.28f)), h * (0.42f + 0.05f * sin(t * 0.4f)), w * 0.55f)
        // El dibujo empieza debajo de la barra de arriba y se apaga donde empieza el texto
        val alto = h - dp(64f)
        cv.save(); cv.translate(0f, dp(64f))
        if (!oculto) when (tema) {
            Tema.MEMORIA -> neuronas(cv, w, alto)
            Tema.VOCABULARIO -> letras(cv, w, alto)
            Tema.LECTURA -> paginas(cv, w, alto)
            Tema.ENGANOS -> anzuelos(cv, w, alto)
            Tema.RESPETO -> montanas(cv, w, alto)
        }
        cv.restore()
        if (textoDesde > 0 && !oculto) {
            cv.save(); cv.translate(0f, textoDesde - dp(80f))
            cv.drawRect(0f, 0f, w, h, sombra); cv.restore()
        }
        if (andando) postInvalidateOnAnimation()
    }

    private fun mancha(cv: Canvas, x: Float, y: Float, r: Float) {
        cv.save(); cv.translate(x, y); cv.scale(r, r); cv.drawCircle(0f, 0f, 1f, luz); cv.restore()
    }

    private fun neuronas(cv: Canvas, w: Float, h: Float) {
        for (i in nx.indices) {
            nx[i] = w * (0.06f + 0.88f * rnd[i * 2]) + dp(9f) * sin(t * 0.7f + i)
            ny[i] = h * (0.05f + 0.38f * rnd[i * 2 + 1]) + dp(9f) * cos(t * 0.6f + i * 1.7f)
        }
        trazo.strokeWidth = dp(1.2f)
        val tope = w * 0.36f
        for (i in nx.indices) for (j in i + 1 until nx.size) {
            val d = hypot(nx[i] - nx[j], ny[i] - ny[j])
            if (d < tope) {
                val f = 1 - d / tope
                trazo.color = conAlfa(tema.acento, (95 * f).toInt())
                cv.drawLine(nx[i], ny[i], nx[j], ny[j], trazo)
                val k = (t * 0.45f + rnd[i + j]) % 1f
                lleno.color = conAlfa(CREMA, (210 * f * sin(PI.toFloat() * k)).toInt())
                cv.drawCircle(nx[i] + (nx[j] - nx[i]) * k, ny[i] + (ny[j] - ny[i]) * k, dp(1.9f), lleno)
            }
        }
        for (i in nx.indices) {
            lleno.color = conAlfa(tema.acento, 170)
            cv.drawCircle(nx[i], ny[i], dp(2.5f + 2.5f * rnd[i + 40]) * (1 + 0.15f * sin(t * 2 + i)), lleno)
        }
    }

    private fun letras(cv: Canvas, w: Float, h: Float) {
        val abc = "AÑRSEMLOTDBQ"
        for (i in abc.indices) {
            val prof = 0.4f + 0.6f * rnd[i + 60]
            val alto = h * 0.5f
            val y = h * 0.52f - ((rnd[i + 20] * alto + t * dp(9f) * prof) % alto)
            val x = w * ((i * 0.381966f + 0.08f) % 0.9f + 0.05f) + dp(8f) * sin(t * 0.6f + i)
            val f = sin(PI.toFloat() * ((h * 0.52f - y) / alto)).coerceIn(0f, 1f)
            letra.textSize = dp(26f + 58f * prof)
            letra.color = conAlfa(tema.acento, (95 * f * prof).toInt())
            cv.save(); cv.rotate(12f * sin(t * 0.4f + i * 2), x, y)
            cv.drawText(abc, i, i + 1, x, y, letra); cv.restore()
        }
    }

    /** Hojas que flotan, con una línea que se va subrayando. */
    private fun paginas(cv: Canvas, w: Float, h: Float) {
        for (n in 0 until 3) {
            val an = w * (0.40f - n * 0.03f); val al = an * 1.32f
            val x = w * floatArrayOf(0.27f, 0.72f, 0.45f)[n]; val y = h * floatArrayOf(0.17f, 0.25f, 0.42f)[n] + dp(8f) * sin(t * 0.7f + n * 2)
            cv.save(); cv.rotate(floatArrayOf(-9f, 8f, -3f)[n] + 2.5f * sin(t * 0.45f + n), x, y)
            lleno.color = conAlfa(tema.acento, 26); cv.drawRoundRect(x - an / 2, y - al / 2, x + an / 2, y + al / 2, dp(8f), dp(8f), lleno)
            trazo.strokeWidth = dp(1.2f); trazo.color = conAlfa(tema.acento, 90); cv.drawRoundRect(x - an / 2, y - al / 2, x + an / 2, y + al / 2, dp(8f), dp(8f), trazo)
            val filas = 8; val paso = al * 0.78f / filas; val izq = x - an * 0.38f
            val avance = (t * 0.55f + n * 2.6f) % filas; val activa = avance.toInt()
            for (f in 0 until filas) {
                val yy = y - al * 0.36f + f * paso; val largo = an * (0.5f + 0.26f * rnd[n * 10 + f])
                trazo.strokeWidth = dp(3f); trazo.color = conAlfa(tema.acento, 60); cv.drawLine(izq, yy, izq + largo, yy, trazo)
                if (f == activa) { trazo.color = conAlfa(CREMA, 215); cv.drawLine(izq, yy, izq + largo * (avance - activa), yy, trazo) }
            }
            cv.restore()
        }
    }

    /** Anzuelos que cuelgan y se balancean, cada uno con su cebo brillante. */
    private fun anzuelos(cv: Canvas, w: Float, h: Float) {
        for (i in 0 until 6) {
            val x = w * (0.1f + i * 0.16f); val largo = h * (0.12f + 0.27f * rnd[i + 11]); val r = dp(9f + 5f * rnd[i + 31])
            cv.save(); cv.rotate(5f * sin(t * (0.7f + 0.3f * rnd[i]) + i * 1.9f), x, -dp(70f))
            trazo.strokeWidth = dp(1.2f); trazo.color = conAlfa(tema.acento, 75); cv.drawLine(x, -dp(70f), x, largo, trazo)
            trazo.strokeWidth = dp(2.6f); trazo.color = conAlfa(tema.acento, 185)
            camino.rewind(); camino.moveTo(x, largo); camino.lineTo(x, largo + r * 2)
            camino.arcTo(x - r * 2, largo + r, x, largo + r * 3, 0f, 180f, false)
            camino.lineTo(x - r * 2 + r * 0.7f, largo + r * 2.1f)
            cv.drawPath(camino, trazo)
            val brillo = 0.5f + 0.5f * sin(t * 2.2f + i * 1.3f)
            lleno.color = conAlfa(tema.acento, (50 + 60 * brillo).toInt()); cv.drawCircle(x - r, largo + r * 3, r * (0.6f + 0.35f * brillo), lleno)
            lleno.color = conAlfa(CREMA, 235); cv.drawCircle(x - r, largo + r * 3, dp(3f), lleno)
            cv.restore()
        }
    }

    /** Montañas en capas con el sol que sube. */
    private fun montanas(cv: Canvas, w: Float, h: Float) {
        val sx = w * 0.66f; val sy = h * 0.15f + dp(6f) * sin(t * 0.5f)
        for (k in 3 downTo 1) { lleno.color = conAlfa(tema.acento, 22); cv.drawCircle(sx, sy, dp(26f + k * 15f + 4f * sin(t * 1.2f + k)), lleno) }
        lleno.color = conAlfa(CREMA, 220); cv.drawCircle(sx, sy, dp(25f), lleno)
        for (capa in 0 until 3) {
            val base = h * (0.27f + capa * 0.075f); val alto = h * (0.13f - capa * 0.02f); val corre = dp(5f) * sin(t * 0.3f + capa * 2)
            camino.rewind(); camino.moveTo(-dp(20f), h)
            for (i in 0..8) camino.lineTo(w * (i / 8f * 1.1f - 0.05f) + corre, base - (if ((i + capa) % 2 == 0) alto * (0.45f + 0.55f * rnd[capa * 9 + i + 90]) else 0f))
            camino.lineTo(w + dp(20f), h); camino.close()
            // Cada capa tapa a la de atrás con un verde más oscuro
            lleno.color = mezclar(tema.arriba, tema.acento, 0.34f - capa * 0.11f); cv.drawPath(camino, lleno)
        }
    }
    private fun mezclar(a: Int, b: Int, f: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt())
}

/** Muestra el texto palabra por palabra. */
class TextoVivo(c: Context) : TextView(c) {
    private class Palabra : CharacterStyle(), UpdateAppearance {
        var f = 1f
        override fun updateDrawState(tp: TextPaint) { tp.alpha = (tp.alpha * f).toInt() }
    }
    private var palabras = emptyList<Palabra>()
    private var anim: ValueAnimator? = null

    fun poner(texto: String) {
        anim?.cancel()
        val s = SpannableString(texto); val l = ArrayList<Palabra>(); var i = 0
        while (i < texto.length) {
            var j = texto.indexOf(' ', i); if (j < 0) j = texto.length
            Palabra().let { s.setSpan(it, i, j, 0); l.add(it) }
            i = j + 1
        }
        palabras = l; setText(s, BufferType.SPANNABLE)
    }
    fun ocultar() { anim?.cancel(); palabras.forEach { it.f = 0f }; invalidate() }
    fun mostrar() { anim?.cancel(); palabras.forEach { it.f = 1f }; invalidate() }
    fun aparecer(porPalabra: Long = 55, espera: Long = 0) {
        ocultar()
        val n = palabras.size
        anim = ValueAnimator.ofFloat(0f, n + 4f).apply {
            duration = porPalabra * (n + 4); startDelay = espera; interpolator = LinearInterpolator()
            addUpdateListener { a ->
                val v = a.animatedValue as Float
                palabras.forEachIndexed { i, p -> p.f = ((v - i) / 4f).coerceIn(0f, 1f) }
                invalidate()
            }
            start()
        }
    }
    override fun onDetachedFromWindow() { anim?.cancel(); super.onDetachedFromWindow() }
}

/** Barra de avance del día, partida en tramos como las historias. */
class Avance(c: Context) : View(c) {
    private var pos = 0f; private var total = 1
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var anim: ValueAnimator? = null
    fun poner(posicion: Int, cuantas: Int) {
        total = max(1, cuantas); anim?.cancel()
        anim = ValueAnimator.ofFloat(pos, posicion + 1f).apply { duration = 350; interpolator = SUAVE; addUpdateListener { pos = it.animatedValue as Float; invalidate() }; start() }
    }
    /** Una sola barra continua, de 0 a 1. */
    fun llenar(f: Float) {
        total = 1; anim?.cancel()
        if (f < pos) pos = 0f
        anim = ValueAnimator.ofFloat(pos, f).apply { duration = 500; interpolator = SUAVE; addUpdateListener { pos = it.animatedValue as Float; invalidate() }; start() }
    }
    override fun onDraw(cv: Canvas) {
        val hueco = dp(if (total > 24) 1.5f else 3f); val an = (width - hueco * (total - 1)) / total; val r = height / 2f
        for (i in 0 until total) {
            val x = i * (an + hueco); val f = (pos - i).coerceIn(0f, 1f)
            p.color = 0x40FFFFFF; cv.drawRoundRect(x, 0f, x + an, height.toFloat(), r, r, p)
            if (f > 0) { p.color = CREMA; cv.drawRoundRect(x, 0f, x + an * f, height.toFloat(), r, r, p) }
        }
    }
}

/** Chispas al acertar. */
class Chispas(c: Context) : View(c) {
    private class C(val x: Float, val y: Float, val vx: Float, val vy: Float, val color: Int, val tam: Float, val giro: Float)
    private var lista = emptyList<C>(); private var s = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun lanzar(x: Float, y: Float, color: Int, cuantas: Int = 46) {
        val r = Random()
        lista = List(cuantas) {
            val a = r.nextFloat() * 2 * PI.toFloat(); val v = dp(120f + 330f * r.nextFloat())
            C(x, y, cos(a) * v, sin(a) * v - dp(170f), if (it % 3 == 0) CREMA else color, dp(4f + 5f * r.nextFloat()), r.nextFloat() * 720 - 360)
        }
        ValueAnimator.ofFloat(0f, 1.3f).apply {
            duration = 1300; interpolator = LinearInterpolator()
            addUpdateListener { s = it.animatedValue as Float; if (s >= 1.3f) lista = emptyList(); invalidate() }
            start()
        }
    }
    override fun onDraw(cv: Canvas) {
        for (c in lista) {
            p.color = conAlfa(c.color, (255 * (1 - s / 1.3f)).toInt().coerceIn(0, 255))
            val x = c.x + c.vx * s; val y = c.y + c.vy * s + dp(420f) * s * s
            cv.save(); cv.rotate(c.giro * s, x, y); cv.drawRoundRect(x - c.tam, y - c.tam / 2, x + c.tam, y + c.tam / 2, dp(2f), dp(2f), p); cv.restore()
        }
    }
}
