package com.luisell.bestmind

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Cuenta atrás que no depende de si el teléfono tiene las animaciones apagadas. */
class Reloj(private val v: View, private val ms: Long, private val paso: (Float) -> Unit, private val fin: () -> Unit) {
    private var ini = 0L; private var vivo = false
    private val r = object : Runnable {
        override fun run() {
            if (!vivo) return
            val f = (SystemClock.uptimeMillis() - ini) / ms.toFloat()
            paso(f.coerceAtMost(1f))
            if (f >= 1f) { vivo = false; fin() } else v.postOnAnimation(this)
        }
    }
    fun empezar() { parar(); vivo = true; ini = SystemClock.uptimeMillis(); v.postOnAnimation(r) }
    fun parar() { vivo = false; v.removeCallbacks(r) }
}

/** Barra fina de tiempo. */
class Tiempo(c: Context, private val color: Int) : View(c) {
    var f = 1f; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val r = height / 2f
        p.color = 0x30FFFFFF; cv.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, p)
        p.color = if (f < 0.3f) 0xFFFF7A7A.toInt() else color; cv.drawRoundRect(0f, 0f, width * f, height.toFloat(), r, r, p)
    }
}

/** Lo común de los juegos: esperas que se cancelan al salir, opciones y resultado. */
abstract class PaginaJuego(c: Context, a: Anfitrion, val pos: Int, val tema: Tema) : PaginaVista(c, a) {
    protected val azar = Random(pos * 7919L + a.progreso.hoy())
    protected val hecho get() = a.progreso.respuestaHoy(pos)
    protected val nota = texto(c, "", if (chica) 14.5f else 16f, 0xFFF3E4D8.toInt()).apply { setLineSpacing(0f, 1.2f) }
    private val citas = ArrayList<Runnable>()
    protected var andando = false
    init { fondo.tema = tema }

    protected fun luego(ms: Long, f: () -> Unit) { val r = Runnable { if (andando) f() }; citas.add(r); postDelayed(r, ms) }
    override fun entrar() { andando = true }
    override fun salir() { andando = false; citas.forEach { removeCallbacks(it) }; citas.clear() }

    protected fun opcion(t: String, alto: Int = 54) = texto(context, t, if (chica) 15f else 16.5f, CREMA, MEDIA).apply {
        gravity = Gravity.CENTER_VERTICAL; minHeight = dp(if (chica) min(alto, 48) else alto); setPadding(dp(18), dp(9), dp(18), dp(9)); isClickable = true
        fondo(0x26FFFFFF, 18f, 0x40FFFFFF)
    }
    protected fun pintarOpcion(b: TextView, op: Int, elegida: Int) {
        b.isClickable = false
        when {
            op == 0 -> { b.fondo(tema.acento, 18f); b.setTextColor(tema.abajo) }
            op == elegida -> { b.fondo(0x40FF5A5A, 18f, 0xFFFF9A9A.toInt()); b.setTextColor(CREMA) }
            else -> { b.fondo(0x14FFFFFF, 18f); b.setTextColor(0x99FFF6EC.toInt()) }
        }
    }
    protected fun sacudir(v: View) = Reloj(v, 380, { f -> v.translationX = dp(9f) * sin(f * 19f) * (1 - f) }, { v.translationX = 0f }).empezar()
    protected fun entrarSuave(v: View, espera: Long = 0) {
        v.alpha = 0f; v.translationY = dp(22f)
        v.animate().alpha(1f).translationY(0f).setStartDelay(espera).setDuration(320).setInterpolator(SUAVE).start()
    }
}

/** Verdad o mentira, ¿estafa o normal?, dilo mejor: dos botones y pocos segundos. */
class PaginaRapida(c: Context, a: Anfitrion, pos: Int, val r: Rapida) : PaginaJuego(c, a, pos, r.tema) {
    private val barra = Tiempo(c, tema.acento)
    private val frase = TextoVivo(c).apply { typeface = SERIF; textSize = if (chica) 26f else 33f; setTextColor(CREMA); setLineSpacing(0f, 1.1f) }
    private val orden = if (r.opciones[0].length < 9) (if (r.opciones[0] in listOf("Verdad", "Estafa")) listOf(0, 1) else listOf(1, 0)) else listOf(0, 1).shuffled(azar)
    private val botones = ArrayList<TextView>()
    private val reloj = Reloj(this, 9000, { barra.f = 1 - it }, { resolver(9, null) })
    init {
        caja.sumar(etiqueta(r.tipo, tema.acento), WRAP_CONTENT)
        frase.poner(r.frase); caja.sumar(frase, arriba = 14)
        caja.sumar(barra, h = dp(5), arriba = 20)
        val corta = r.opciones.all { it.length < 9 }
        val fila = LinearLayout(c).apply { orientation = if (corta) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        orden.forEachIndexed { i, op ->
            val b = opcion(r.opciones[op], 64)
            if (corta) b.gravity = Gravity.CENTER
            b.alTocar { resolver(op, b) }; botones.add(b)
            fila.addView(b, if (corta) LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = dp(10) } else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (i > 0) topMargin = dp(10) })
        }
        caja.sumar(fila, arriba = 18)
        nota.text = r.explica; nota.minLines = 2; nota.visibility = INVISIBLE
        caja.sumar(nota, arriba = 16)
        hecho?.let { mostrar(it) }
    }
    private fun resolver(op: Int, b: View?) {
        if (hecho != null) return
        reloj.parar()
        a.jugado(pos, if (op == 9) 1 else op, b ?: botones[0], tema.acento)
        mostrar(op)
        if (op == 9) nota.text = "Se acabó el tiempo. ${r.explica}"
        if (op != 0) sacudir(b ?: frase)
    }
    private fun mostrar(op: Int) { orden.forEachIndexed { i, o -> pintarOpcion(botones[i], o, op) }; nota.visibility = VISIBLE; barra.visibility = INVISIBLE; frase.mostrar() }
    override fun entrar() { super.entrar(); if (hecho == null) { barra.f = 1f; frase.aparecer(35); luego(500) { reloj.empezar() } } }
    override fun salir() { super.salir(); reloj.parar() }
}

/** Un chat que se escribe solo. Tú eliges qué contestar y ves la reacción. */
class PaginaChat(c: Context, a: Anfitrion, pos: Int, val ch: Chat) : PaginaJuego(c, a, pos, ch.tema) {
    private val lista = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val zona = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val orden = listOf(0, 1, 2).shuffled(azar)
    init {
        val cab = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        cab.addView(texto(c, ch.nombre.first().toString(), 18f, tema.abajo, SERIF).apply { gravity = Gravity.CENTER; fondo(tema.acento, 20f) }, dp(40), dp(40))
        cab.addView(texto(c, ch.nombre, 17f, CREMA, MEDIA), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) })
        caja.sumar(cab); caja.sumar(lista, arriba = 10); caja.sumar(zona, arriba = 16)
        hecho?.let { completo(it) }
    }
    private fun globo(t: String, mio: Boolean, anim: Boolean = true): TextView {
        val g = texto(context, t, if (chica) 15f else 16.5f, if (mio) tema.abajo else CREMA).apply {
            fondo(if (mio) tema.acento else 0x2EFFFFFF, 18f); setPadding(dp(14), dp(9), dp(14), dp(10)); maxWidth = dp(270)
        }
        lista.addView(g, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(7); gravity = if (mio) Gravity.END else Gravity.START })
        if (anim) { g.pivotX = 0f; g.scaleX = 0.7f; g.scaleY = 0.7f; g.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(REBOTE).start() }
        return g
    }
    private fun escribir(t: String, espera: Long, despues: () -> Unit) {
        val p = Puntos(context, CREMA)
        lista.addView(p, LinearLayout.LayoutParams(dp(62), dp(36)).apply { topMargin = dp(7) })
        luego(espera) { lista.removeView(p); globo(t, false); a.sonido.mensaje(); despues() }
    }
    private fun seguir(i: Int) {
        if (i < ch.mensajes.size) escribir(ch.mensajes[i], if (i == 0) 500L else 550L + ch.mensajes[i].length * 9) { luego(220) { seguir(i + 1) } }
        else ofrecer()
    }
    private fun ofrecer() {
        zona.removeAllViews()
        zona.sumar(texto(context, "¿Qué respondes?", 14f, tema.acento, MEDIA))
        orden.forEachIndexed { i, op -> val b = opcion(ch.opciones[op], 50); b.alTocar { elegir(op, b) }; zona.sumar(b, arriba = 8); entrarSuave(b, i * 70L) }
    }
    private fun elegir(op: Int, b: View) {
        if (hecho != null) return
        a.jugado(pos, op, b, tema.acento)
        zona.removeAllViews()
        globo(ch.opciones[op], true)
        escribir(if (op == 0) ch.bien else ch.mal, 800) { luego(350) { cierre(op, true) } }
    }
    private fun cierre(op: Int, anim: Boolean) {
        zona.removeAllViews()
        val v = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; fondo(0x24FFFFFF, 18f, if (op == 0) tema.acento else 0xFFFF9A9A.toInt()); setPadding(dp(16), dp(12), dp(16), dp(14)) }
        v.sumar(texto(context, if (op == 0) "Bien jugado" else "Mejor así: \"${ch.opciones[0]}\"", 16f, if (op == 0) tema.acento else CREMA, MEDIA))
        v.sumar(texto(context, ch.leccion, if (chica) 14.5f else 16f, 0xFFF3E4D8.toInt()), arriba = 4)
        zona.sumar(v); if (anim) entrarSuave(v)
    }
    private fun completo(op: Int) {
        lista.removeAllViews()
        ch.mensajes.forEach { globo(it, false, false) }; globo(ch.opciones[op], true, false); globo(if (op == 0) ch.bien else ch.mal, false, false)
        cierre(op, false)
    }
    override fun entrar() { super.entrar(); hecho?.let { completo(it) } ?: run { lista.removeAllViews(); zona.removeAllViews(); seguir(0) } }
}

/** Los tres puntos de "está escribiendo". */
class Puntos(c: Context, private val color: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { fondo(0x2EFFFFFF, 18f) }
    override fun onDraw(cv: Canvas) {
        val t = SystemClock.uptimeMillis() / 160f
        for (i in 0..2) { p.color = conAlfa(color, (130 + 110 * sin(t - i)).toInt().coerceIn(20, 255)); cv.drawCircle(width / 2f + (i - 1) * dp(11f), height / 2f - dp(2.5f) * sin(t - i), dp(3.4f), p) }
        postInvalidateOnAnimation()
    }
}

/** Mira las palabras, desaparece una: ¿cuál falta? Sube y baja de dificultad contigo. */
class PaginaMemoria(c: Context, a: Anfitrion, pos: Int) : PaginaJuego(c, a, pos, Tema.MEMORIA) {
    private val cuantas = a.progreso.nivelMemoria
    private val palabras = a.progreso.extra.palabras.shuffled(azar)
    private val grupo = palabras.take(cuantas); private val falta = grupo[azar.nextInt(cuantas)]
    private val opciones = listOf(falta) + palabras.subList(cuantas, cuantas + 2)
    private val orden = listOf(0, 1, 2).shuffled(azar)
    private val titulo = texto(c, "Memoriza estas $cuantas palabras", if (chica) 23f else 28f, CREMA, SERIF)
    private val tabla = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val barra = Tiempo(c, tema.acento)
    private val zona = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val botones = ArrayList<TextView>()
    private val reloj = Reloj(this, 1400L + cuantas * 750L, { barra.f = 1 - it }, { preguntar(true) })
    init {
        caja.sumar(etiqueta("¿Cuál falta?", tema.acento), WRAP_CONTENT)
        caja.sumar(titulo, arriba = 12); caja.sumar(tabla, arriba = 14); caja.sumar(barra, h = dp(5), arriba = 16); caja.sumar(zona, arriba = 12)
        orden.forEachIndexed { i, op ->
            val b = opcion(opciones[op], 50).apply { gravity = Gravity.CENTER }
            b.alTocar { elegir(op, b) }; botones.add(b); zona.sumar(b, arriba = if (i == 0) 0 else 8)
        }
        nota.minLines = 1; zona.sumar(nota, arriba = 12)
        if (hecho != null) { preguntar(false); mostrar(hecho!!) } else preparar()
    }
    private fun preparar() { titulo.text = "Memoriza estas $cuantas palabras"; zona.visibility = INVISIBLE; barra.visibility = VISIBLE; barra.f = 1f; llenar(grupo, false) }
    private fun llenar(l: List<String>, anim: Boolean) {
        tabla.removeAllViews()
        l.chunked(3).forEach { f ->
            val fila = LinearLayout(context)
            for (k in 0 until 3) {
                val v = texto(context, f.getOrNull(k) ?: "", if (chica) 14.5f else 16f, CREMA, MEDIA).apply { gravity = Gravity.CENTER; maxLines = 1; if (k < f.size) fondo(conAlfa(tema.acento, 48), 14f, conAlfa(tema.acento, 90)) }
                fila.addView(v, LinearLayout.LayoutParams(0, dp(if (chica) 42 else 50), 1f).apply { if (k > 0) marginStart = dp(8) })
                if (anim && k < f.size) entrarSuave(v, k * 50L)
            }
            tabla.sumar(fila, arriba = 8)
        }
    }
    private fun preguntar(anim: Boolean) {
        titulo.text = "¿Cuál desapareció?"; barra.visibility = INVISIBLE; zona.visibility = VISIBLE
        llenar((grupo - falta).shuffled(azar), anim); if (anim) entrarSuave(zona, 120)
    }
    private fun elegir(op: Int, b: View) {
        if (hecho != null) return
        a.jugado(pos, op, b, tema.acento); a.progreso.nivelMemoria = cuantas + if (op == 0) 1 else -1
        mostrar(op); if (op != 0) sacudir(b)
        nota.text = if (op == 0) (if (cuantas < 9) "La próxima serán ${cuantas + 1} palabras." else "Nueve palabras. Es el nivel máximo.") else "Prueba a inventar una historia rara que las una."
    }
    private fun mostrar(op: Int) = orden.forEachIndexed { i, o -> pintarOpcion(botones[i], o, op) }
    override fun entrar() { super.entrar(); if (hecho == null) { preparar(); reloj.empezar() } }
    override fun salir() { super.salir(); reloj.parar(); if (hecho == null) preparar() }
}

/** Una historia que pasa palabra por palabra, y una pregunta al final. */
class PaginaLectura(c: Context, a: Anfitrion, pos: Int, val le: Lectura) : PaginaJuego(c, a, pos, le.tema) {
    private val palabra = texto(c, "", if (chica) 38f else 46f, CREMA, SERIF).apply { gravity = Gravity.CENTER; maxLines = 1; setAutoSizeTextTypeUniformWithConfiguration(20, if (chica) 38 else 46, 1, android.util.TypedValue.COMPLEX_UNIT_SP) }
    private val zona = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val barra = Tiempo(c, tema.acento)
    private val orden = listOf(0, 1, 2).shuffled(azar)
    private val botones = ArrayList<TextView>()
    private val pal = le.texto.split(" ")
    init {
        caja.sumar(etiqueta("Historia relámpago", tema.acento), WRAP_CONTENT)
        caja.sumar(texto(c, le.titulo, if (chica) 23f else 28f, CREMA, SERIF), arriba = 12)
        caja.sumar(palabra, h = dp(if (chica) 84 else 110), arriba = 10)
        caja.sumar(barra, h = dp(5), arriba = 6)
        zona.sumar(texto(c, le.pregunta, if (chica) 16.5f else 18.5f, CREMA, MEDIA))
        orden.forEachIndexed { i, op -> val b = opcion(le.opciones[op], 50); b.alTocar { elegir(op, b) }; botones.add(b); zona.sumar(b, arriba = if (i == 0) 12 else 8) }
        zona.sumar(nota.apply { minLines = 1 }, arriba = 12)
        caja.sumar(zona, arriba = 16)
        reposo(); hecho?.let { mostrar(it) }
    }
    private fun reposo() { palabra.text = ""; barra.f = 1f; zona.visibility = INVISIBLE }
    private fun leer(i: Int) {
        if (i >= pal.size) { palabra.text = "¿Listo?"; zona.visibility = VISIBLE; entrarSuave(zona); return }
        val w = pal[i]; palabra.text = w; barra.f = 1 - i / pal.size.toFloat()
        val base = 60000L / a.progreso.velocidad
        val extra = when { w.last() in ".?!" -> base; w.last() in ",:;" -> base / 2; else -> 0 } + if (w.length > 8) base / 3 else 0
        luego(base + extra) { leer(i + 1) }
    }
    private fun elegir(op: Int, b: View) {
        if (hecho != null) return
        val v = a.progreso.velocidad
        a.jugado(pos, op, b, tema.acento); a.progreso.velocidad = v + if (op == 0) 15 else -15
        mostrar(op); if (op != 0) sacudir(b)
        nota.text = if (op == 0) "Leíste a $v palabras por minuto. La próxima irá un poco más rápido." else "La próxima irá un poco más lento."
    }
    private fun mostrar(op: Int) { palabra.text = "Fin"; barra.visibility = INVISIBLE; zona.visibility = VISIBLE; orden.forEachIndexed { i, o -> pintarOpcion(botones[i], o, op) } }
    override fun entrar() {
        super.entrar(); if (hecho != null) return
        reposo(); palabra.text = "3"; luego(550) { palabra.text = "2" }; luego(1100) { palabra.text = "1" }; luego(1650) { leer(0) }
    }
    override fun salir() { super.salir(); if (hecho == null) reposo() }
}

/** Dibujo del cofre: se sacude, se abre y suelta luz. */
class DibujoCofre(c: Context) : View(c) {
    var golpes = 0; var abierto = 0f; var color = Tema.VOCABULARIO.acento
    private var sacude = -1L
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val q = Path(); private val luz = Paint(Paint.ANTI_ALIAS_FLAG)
    fun golpear() { golpes++; sacude = SystemClock.uptimeMillis(); invalidate() }
    override fun onDraw(cv: Canvas) {
        val t = SystemClock.uptimeMillis(); val s = t / 1000f
        val w = width.toFloat(); val u = min(width, height) / 10f; val cx = w / 2; val piso = height - u * 0.6f
        if (abierto > 0) {
            luz.shader = RadialGradient(cx, piso - u * 4, u * 7, conAlfa(color, (170 * abierto).toInt()), conAlfa(color, 0), Shader.TileMode.CLAMP)
            cv.drawCircle(cx, piso - u * 4, u * 7, luz)
            luz.shader = RadialGradient(cx, piso - u * 4, u * 9, conAlfa(CREMA, (120 * abierto).toInt()), conAlfa(color, 0), Shader.TileMode.CLAMP)
            for (i in 0 until 10) { val a = i * PI.toFloat() / 5 + s * 0.35f; q.rewind(); q.moveTo(cx, piso - u * 4); q.lineTo(cx + cos(a - 0.09f) * u * 9, piso - u * 4 + sin(a - 0.09f) * u * 9); q.lineTo(cx + cos(a + 0.09f) * u * 9, piso - u * 4 + sin(a + 0.09f) * u * 9); q.close(); cv.drawPath(q, luz) }
        }
        val d = if (sacude < 0) 2f else (t - sacude) / 350f
        val giro = if (d < 1) sin(d * 25) * 9f * (1 - d) else if (abierto == 0f) 1.6f * sin(s * 5) * (if (s % 2.2f < 0.6f) 1 else 0) else 0f
        cv.save(); cv.rotate(giro, cx, piso)
        fun caja(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, c: Int) { p.color = c; cv.drawRoundRect(cx + x0 * u, piso + y0 * u, cx + x1 * u, piso + y1 * u, r * u, r * u, p) }
        caja(-3.3f, -3.1f, 3.3f, 0f, 0.4f, 0xFF8A4B1E.toInt()); caja(-3.3f, -1.7f, 3.3f, -1.45f, 0f, 0xFF6E3913.toInt())
        caja(-2.7f, -3.1f, -2.1f, 0f, 0.1f, 0xFFF0B94A.toInt()); caja(2.1f, -3.1f, 2.7f, 0f, 0.1f, 0xFFF0B94A.toInt())
        if (abierto > 0) caja(-3f, -3.4f, 3f, -2.9f, 0.2f, CREMA)
        cv.save(); cv.translate(0f, -u * 2.1f * abierto); cv.rotate(-13f * abierto, cx - 3.3f * u, piso - 3.1f * u)
        p.color = 0xFFA65E2A.toInt(); q.rewind(); q.moveTo(cx - 3.5f * u, piso - 3 * u); q.lineTo(cx - 3.5f * u, piso - 4 * u); q.cubicTo(cx - 3.4f * u, piso - 6 * u, cx + 3.4f * u, piso - 6 * u, cx + 3.5f * u, piso - 4 * u); q.lineTo(cx + 3.5f * u, piso - 3 * u); q.close(); cv.drawPath(q, p)
        caja(-3.5f, -3.4f, 3.5f, -2.95f, 0.1f, 0xFFF0B94A.toInt()); caja(-0.75f, -3.9f, 0.75f, -2.4f, 0.3f, 0xFFFFD876.toInt()); p.color = 0xFF5A3010.toInt(); cv.drawCircle(cx, piso - 3.2f * u, 0.28f * u, p)
        cv.restore(); cv.restore()
        postInvalidateOnAnimation()
    }
}

/** Cofre sorpresa: tres toques y nunca sabes qué trae. */
class PaginaCofre(c: Context, a: Anfitrion, pos: Int) : PaginaJuego(c, a, pos, Tema.VOCABULARIO) {
    private val cofre = DibujoCofre(c)
    private val titulo = texto(c, "¡Un cofre!", if (chica) 32f else 40f, CREMA, SERIF).apply { gravity = Gravity.CENTER }
    private val detalle = texto(c, "Tócalo tres veces", 17f, tema.acento, MEDIA).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) }
    private var abriendo = false
    init {
        fondo.oculto = true
        caja.clipChildren = false; caja.clipToPadding = false
        caja.gravity = Gravity.CENTER
        caja.sumar(cofre, h = dp(if (chica) 230 else 300)); caja.sumar(titulo, arriba = 18); caja.sumar(detalle, arriba = 10)
        detalle.minLines = 4
        setOnClickListener { tocar() }
        if (hecho != null) { cofre.abierto = 1f; titulo.text = "Cofre abierto"; detalle.text = "Tu premio está en Mi espacio." }
    }
    private fun tocar() {
        if (hecho != null || abriendo) return
        cofre.golpear(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (cofre.golpes < 3) { a.sonido.golpe(cofre.golpes); detalle.text = if (cofre.golpes == 1) "Dos más" else "¡Uno más!"; return }
        abriendo = true
        val pr = a.progreso.abrirCofre(pos)
        cofre.color = pr.frase?.color ?: tema.acento
        Reloj(cofre, 420, { cofre.abierto = it }, { }).empezar()
        titulo.text = pr.frase?.let { "Frase ${it.nombreRareza.lowercase()}" } ?: "+${pr.puntos} puntos"
        titulo.setTextColor(cofre.color)
        detalle.setTextColor(CREMA)
        detalle.text = pr.frase?.let { "${it.cuando}:\n${it.texto}" } ?: if (pr.puntos >= 80) "¡Premio gordo!" else "Van directo a tu nivel."
        entrarSuave(titulo, 100); entrarSuave(detalle, 200)
        a.premio(cofre, cofre.color, pr.frase?.rareza ?: if (pr.puntos >= 80) 3 else 1)
    }
}
