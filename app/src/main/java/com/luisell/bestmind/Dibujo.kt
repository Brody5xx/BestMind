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
    var tema = Tema.PSICOLOGIA
        set(v) { field = v; preparar(); invalidate() }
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
        sombra.shader = LinearGradient(0f, 0f, 0f, dp(110f), conAlfa(tema.abajo, 0), conAlfa(tema.abajo, 205), Shader.TileMode.CLAMP)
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
        when (tema) {
            Tema.PSICOLOGIA -> neuronas(cv, w, alto)
            Tema.VOCABULARIO -> letras(cv, w, alto)
            Tema.TECNOLOGIA -> circuitos(cv, w, alto)
            Tema.DINERO -> barras(cv, w, alto)
        }
        cv.restore()
        if (textoDesde > 0) {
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

    private fun circuitos(cv: Canvas, w: Float, h: Float) {
        for (i in 0 until 9) {
            val x0 = w * (0.07f + i * 0.108f)
            val y0 = h * 0.02f; val y1 = h * (0.16f + 0.14f * rnd[i + 10]); val d = w * 0.1f * (if (rnd[i + 30] > 0.5f) 1 else -1)
            val y2 = y1 + abs(d); val y3 = y2 + h * (0.05f + 0.12f * rnd[i + 50])
            camino.rewind(); camino.moveTo(x0, y0); camino.lineTo(x0, y1); camino.lineTo(x0 + d, y2); camino.lineTo(x0 + d, y3)
            trazo.strokeWidth = dp(1.4f); trazo.color = conAlfa(tema.acento, 62)
            cv.drawPath(camino, trazo)
            trazo.color = conAlfa(tema.acento, 150); cv.drawCircle(x0 + d, y3 + dp(4f), dp(4f), trazo)
            val k = (t * (0.22f + 0.16f * rnd[i + 70]) + rnd[i]) % 1f
            val l1 = y1 - y0; val l2 = abs(d) * 1.4142f; val l3 = y3 - y2; val s = k * (l1 + l2 + l3)
            val px: Float; val py: Float
            if (s < l1) { px = x0; py = y0 + s }
            else if (s < l1 + l2) { val q = (s - l1) / l2; px = x0 + d * q; py = y1 + abs(d) * q }
            else { px = x0 + d; py = y2 + (s - l1 - l2) }
            lleno.color = conAlfa(tema.acento, 70); cv.drawCircle(px, py, dp(7f), lleno)
            lleno.color = CREMA; cv.drawCircle(px, py, dp(2.4f), lleno)
        }
    }

    private fun barras(cv: Canvas, w: Float, h: Float) {
        val n = 9; val piso = h * 0.46f; val paso = w * 0.88f / n
        camino.rewind()
        for (i in 0 until n) {
            val alto = h * (0.045f + 0.27f * (i / (n - 1f)).pow(1.8f)) * (1 + 0.05f * sin(t * 1.1f + i * 0.8f))
            val x = w * 0.06f + i * paso
            lleno.color = conAlfa(tema.acento, 26 + i * 8)
            cv.drawRoundRect(x + paso * 0.16f, piso - alto, x + paso * 0.84f, piso, dp(5f), dp(5f), lleno)
            val cx = x + paso / 2; val cy = piso - alto - dp(16f)
            if (i == 0) camino.moveTo(cx, cy) else camino.lineTo(cx, cy)
            if (i == n - 1) { lleno.color = conAlfa(tema.acento, 80); cv.drawCircle(cx, cy, dp(9f + 3f * sin(t * 2.4f)), lleno); lleno.color = CREMA; cv.drawCircle(cx, cy, dp(3.5f), lleno) }
        }
        trazo.strokeWidth = dp(2.2f); trazo.color = conAlfa(tema.acento, 190)
        cv.drawPath(camino, trazo)
    }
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
