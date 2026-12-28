package com.luisell.bestmind

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.transition.ChangeBounds
import android.transition.TransitionManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.animation.ValueAnimator
import java.util.Random

val SERIF: Typeface = Typeface.create("serif", Typeface.BOLD)
val MEDIA: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun texto(c: Context, t: CharSequence, sp: Float, color: Int = CREMA, letra: Typeface? = null) = TextView(c).apply {
    text = t; textSize = sp; setTextColor(color); letra?.let { typeface = it }
    setLineSpacing(0f, 1.14f)
}
fun LinearLayout.sumar(v: View, w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, arriba: Int = 0, peso: Float = 0f): View {
    addView(v, LinearLayout.LayoutParams(w, h, peso).apply { topMargin = dp(arriba) }); return v
}
fun View.icono(id: Int, color: Int, tam: Int = 22): Drawable =
    context.getDrawable(id)!!.mutate().apply { setTint(color); setBounds(0, 0, dp(tam), dp(tam)) }

/** Lo que las páginas le piden a la pantalla principal. */
interface Anfitrion {
    val progreso: Progreso
    val voz: Voz
    val margenAbajo: Int
    val margenArriba: Int
    fun masProfundo(t: Tarjeta)
    val sonido: Sonido
    /** Registra un juego y celebra: puntos, combo, chispas y sonido. */
    fun jugado(pos: Int, opcion: Int, desde: View, color: Int, tarjeta: String? = null)
    fun premio(desde: View, color: Int, rareza: Int)
    fun acierto(desde: View, color: Int)
    fun refrescar()
    fun abrirEspacio()
    fun duelo()
    fun contrarreloj()
    fun compartir(codigo: String, puntos: Int)
}

abstract class PaginaVista(c: Context, val a: Anfitrion) : FrameLayout(c) {
    protected val fondo = Fondo(c)
    protected val caja = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM }
    /** Pantallas bajitas o con letra grande usan un tamaño menor para que nada se corte. */
    protected val chica = resources.configuration.let { it.screenHeightDp / it.fontScale < 700 }
    init {
        defaultFocusHighlightEnabled = false
        addView(fondo, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(caja, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        margenes()
    }
    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(c, l, t, r, b)
        fondo.textoDesde = (caja.getChildAt(0)?.top ?: 0).toFloat()
    }
    fun margenes() = caja.setPadding(dp(24), a.margenArriba + dp(64), dp(24), a.margenAbajo + dp(20))
    fun activar(si: Boolean) { fondo.mover(si); if (si) entrar() else salir() }
    protected open fun entrar() {}
    protected open fun salir() {}

    protected fun etiqueta(t: String, color: Int) = texto(context, t, 13f, color, MEDIA).apply {
        fondo(conAlfa(color, 34), 14f, conAlfa(color, 110)); setPadding(dp(12), dp(5), dp(12), dp(5))
    }
}

/** Una tarjeta en cuatro pasos: la situación, el truco, un ejemplo real y qué hacer hoy. */
class PaginaDato(c: Context, a: Anfitrion, val t: Tarjeta) : PaginaVista(c, a) {
    private val gancho = TextoVivo(c).apply { typeface = SERIF; setTextColor(CREMA); setLineSpacing(0f, 1.1f) }
    private val titulo = texto(c, "", if (chica) 23f else 27f, CREMA, SERIF).apply { visibility = GONE }
    private val cuerpo = TextoVivo(c).apply { textSize = if (chica) 16.5f else 19f; setTextColor(CREMA); setLineSpacing(0f, 1.25f); visibility = GONE }
    private val pista = texto(c, "Toca para ver el truco", 15f, t.tema.acento, MEDIA)
    private val pasos = Avance(c)
    private val mision = texto(c, "", 16.5f, CREMA, MEDIA).apply { gravity = Gravity.CENTER; minHeight = dp(54); isClickable = true; visibility = GONE }
    private val acciones = LinearLayout(c).apply { visibility = GONE }
    private val guardar = boton("Guardar", R.drawable.ic_guardar)
    private val oir = boton("Escuchar", R.drawable.ic_voz)
    private val mas = boton("Por qué funciona", R.drawable.ic_mas)
    private var paso = 0
    private var late: ValueAnimator? = null
    private var toqueX = 0f

    init {
        fondo.tema = t.tema
        val fila = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        fila.addView(etiqueta(t.tema.nombre, t.tema.acento))
        fila.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        fila.addView(pasos, LinearLayout.LayoutParams(dp(92), dp(4)))
        caja.sumar(fila)
        gancho.poner(t.gancho)
        caja.sumar(gancho, arriba = 14)
        caja.sumar(titulo, arriba = 14)
        caja.sumar(cuerpo, arriba = 8)
        caja.sumar(pista, arriba = 20)
        caja.sumar(mision, arriba = 18)
        listOf(guardar, oir, mas).forEachIndexed { i, b ->
            acciones.addView(b, LinearLayout.LayoutParams(0, dp(62), if (i == 2) 1.3f else 1f).apply { if (i > 0) marginStart = dp(8) })
        }
        caja.sumar(acciones, arriba = 12)
        isClickable = true
        isSoundEffectsEnabled = false
        setOnClickListener {
            if (paso > 0 && toqueX < width * 0.28f) ir(paso - 1, true) else if (paso < 3) ir(paso + 1, true)
        }
        guardar.alTocar { a.progreso.alternarGuardada(t.id); pintarGuardar() }
        oir.alTocar { if (a.voz.hablando) a.voz.callar() else a.voz.decir(leer()) }
        mas.alTocar { a.masProfundo(t) }
        mision.alTocar {
            if (a.progreso.alternarMision(t.id)) a.acierto(mision, t.tema.acento)
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); pintarMision()
        }
        pintarGuardar(); pintarMision()
        ir(if (t.id in a.progreso.destapadasHoy) 3 else 0, false)
        if (paso == 0) gancho.ocultar()
    }
    override fun onInterceptTouchEvent(e: android.view.MotionEvent): Boolean { if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) toqueX = e.x; return false }

    private fun nombre() = when (paso) { 1 -> "El truco"; 2 -> "En la vida real"; else -> "Hazlo hoy" }
    private fun contenido() = when (paso) { 1 -> t.truco; 2 -> t.ejemplo; else -> t.hoy }
    private fun leer() = if (paso == 0) t.gancho else nombre() + ". " + contenido()

    private fun boton(n: String, ic: Int) = texto(context, n, 12.5f, CREMA, MEDIA).apply {
        gravity = Gravity.CENTER; maxLines = 1; isClickable = true
        fondo(0x24FFFFFF, 18f)
        setPadding(dp(4), dp(9), dp(4), dp(8))
        setCompoundDrawables(null, icono(ic, CREMA), null, null)
    }
    fun pintarGuardar() {
        val si = a.progreso.guardada(t.id)
        guardar.text = if (si) "Guardado" else "Guardar"
        guardar.setCompoundDrawables(null, guardar.icono(if (si) R.drawable.ic_guardado else R.drawable.ic_guardar, if (si) t.tema.acento else CREMA), null, null)
    }
    fun pintarVoz(si: Boolean) {
        oir.text = if (si) "Parar" else "Escuchar"
        oir.setCompoundDrawables(null, oir.icono(if (si) R.drawable.ic_parar else R.drawable.ic_voz, if (si) t.tema.acento else CREMA), null, null)
    }
    fun pintarMision() {
        val si = t.id in a.progreso.misiones
        mision.text = if (si) "Anotado. Mañana te pregunto" else "Lo voy a hacer"
        mision.fondo(if (si) conAlfa(t.tema.acento, 40) else t.tema.acento, 18f, if (si) t.tema.acento else 0)
        mision.setTextColor(if (si) CREMA else t.tema.abajo)
    }

    private fun ir(n: Int, conAnimacion: Boolean) {
        paso = n
        if (conAnimacion) {
            a.voz.callar()
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            TransitionManager.beginDelayedTransition(caja, ChangeBounds().setDuration(380).setInterpolator(SUAVE))
        }
        val inicio = n == 0
        gancho.textSize = if (inicio) (if (chica) 27f else 33f) else (if (chica) 14.5f else 16.5f)
        gancho.alpha = if (inicio) 1f else 0.72f
        gancho.mostrar()
        titulo.visibility = if (inicio) GONE else VISIBLE
        cuerpo.visibility = titulo.visibility; acciones.visibility = titulo.visibility
        pista.visibility = if (n == 3) GONE else VISIBLE
        pista.text = when (n) { 0 -> "Toca para ver el truco"; 1 -> "Toca para ver un ejemplo"; else -> "Toca para ver qué hacer hoy" }
        mision.visibility = if (n == 3) VISIBLE else GONE
        pasos.poner(n, 4)
        if (!inicio) {
            titulo.text = nombre(); cuerpo.poner(contenido())
            if (conAnimacion) {
                cuerpo.aparecer(30, 120)
                titulo.alpha = 0f; titulo.translationX = dp(18f)
                titulo.animate().alpha(1f).translationX(0f).setDuration(380).setInterpolator(SUAVE).start()
            }
        }
        if (conAnimacion) {
            if (n == 3 && a.progreso.destapar(t.id)) a.refrescar()
            if (a.progreso.vozSola) a.voz.decir(leer())
        }
    }

    override fun entrar() {
        if (paso == 0) { gancho.aparecer(60, 120); if (a.progreso.vozSola) a.voz.decir(t.gancho) }
        late = ValueAnimator.ofFloat(1f, 0.4f).apply {
            duration = 900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
            addUpdateListener { pista.alpha = it.animatedValue as Float }; start()
        }
    }
    override fun salir() { late?.cancel(); pista.alpha = 1f; if (paso == 0) gancho.ocultar() }
    override fun onDetachedFromWindow() { late?.cancel(); super.onDetachedFromWindow() }
}

/** Al empezar el día: ¿cumplió lo que se propuso? */
class PaginaMision(c: Context, a: Anfitrion, private val t: Tarjeta) : PaginaVista(c, a) {
    private val si = boton("Sí, lo hice", true)
    private val no = boton("Todavía no", false)
    private val nota = texto(c, "Sé sincero: esto es solo para ti.", 16f, 0xFFF3E4D8.toInt())
    init {
        fondo.tema = t.tema
        caja.sumar(etiqueta("Tu misión", t.tema.acento), WRAP_CONTENT)
        caja.sumar(texto(c, "¿Lo hiciste?", if (chica) 32f else 40f, CREMA, SERIF), arriba = 14)
        caja.sumar(texto(c, t.hoy, if (chica) 17.5f else 20f).apply { setLineSpacing(0f, 1.25f) }, arriba = 12)
        caja.sumar(si, arriba = 24); caja.sumar(no, arriba = 10); caja.sumar(nota, arriba = 18)
        si.alTocar { a.progreso.cumplirMision(t.id); a.acierto(si, t.tema.acento); a.sonido.premio(1); hecho(); a.refrescar() }
        no.alTocar { nota.text = "No pasa nada. Sigue en tu lista: hoy puede ser." }
        if (t.id !in a.progreso.misiones) hecho()
    }
    private fun boton(n: String, fuerte: Boolean) = texto(context, n, 16.5f, if (fuerte) t.tema.abajo else CREMA, MEDIA).apply {
        gravity = Gravity.CENTER; isClickable = true; minHeight = dp(56); fondo(if (fuerte) t.tema.acento else 0x24FFFFFF, 18f)
    }
    private fun hecho() {
        si.text = "Hecho"; si.isClickable = false; no.visibility = INVISIBLE
        nota.text = "Así es como una idea se vuelve costumbre."
    }
}

class PaginaReto(c: Context, a: Anfitrion, val t: Tarjeta, private val pos: Int) : PaginaVista(c, a) {
    private val pregunta = TextoVivo(c).apply { typeface = SERIF; textSize = if (chica) 20f else 26f; setTextColor(CREMA); setLineSpacing(0f, 1.12f) }
    private val orden = listOf(0, 1, 2).shuffled(Random(t.id.hashCode() * 31L + pos + a.progreso.hoy()))
    private val botones = ArrayList<TextView>()
    private val cierre = texto(c, "", if (chica) 13.5f else 15.5f, 0xFFF3E4D8.toInt()).apply { visibility = INVISIBLE }

    init {
        fondo.tema = t.tema
        caja.sumar(etiqueta("Reto: ¿qué harías?", t.tema.acento), WRAP_CONTENT)
        pregunta.poner(t.pregunta); caja.sumar(pregunta, arriba = 14)
        orden.forEachIndexed { i, op ->
            val b = texto(c, t.opciones[op], if (chica) 14.5f else 16.5f, CREMA, MEDIA).apply {
                gravity = Gravity.CENTER_VERTICAL; minHeight = dp(if (chica) 50 else 58); setPadding(dp(18), dp(10), dp(18), dp(10)); isClickable = true
                fondo(0x24FFFFFF, 18f, 0x40FFFFFF)
            }
            b.alTocar { elegir(op, b) }
            botones.add(b); caja.sumar(b, arriba = if (i == 0) 22 else 10)
        }
        // El espacio de la explicación queda reservado para que los botones no salten al responder
        cierre.text = "Volverá mañana. ${t.truco}"
        caja.sumar(cierre, arriba = 18)
        a.progreso.respuestaHoy(pos)?.let { pintar(it) }
    }

    private fun elegir(op: Int, b: View) {
        if (a.progreso.respuestaHoy(pos) != null) return
        a.jugado(pos, op, b, t.tema.acento, t.id)
        pintar(op)
        cierre.alpha = 0f; cierre.animate().alpha(1f).setDuration(450).setStartDelay(200).start()
        if (op != 0) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 380
                addUpdateListener { val f = it.animatedValue as Float; b.translationX = dp(9f) * kotlin.math.sin(f * 19f) * (1 - f) }
                start()
            }
        }
    }

    private fun pintar(op: Int) {
        orden.forEachIndexed { i, o ->
            val b = botones[i]; b.isClickable = false
            when {
                o == 0 -> { b.fondo(t.tema.acento, 18f); b.setTextColor(t.tema.abajo) }
                o == op -> b.fondo(0x40FF5A5A, 18f, 0xFFFF9A9A.toInt())
                else -> { b.fondo(0x14FFFFFF, 18f); b.setTextColor(0x99FFF6EC.toInt()) }
            }
        }
        cierre.text = if (op == 0) t.truco else "Volverá mañana. ${t.truco}"
        cierre.visibility = VISIBLE
    }
    override fun entrar() { if (a.progreso.respuestaHoy(pos) == null) pregunta.aparecer(50, 100) }
}

class PaginaFinal(c: Context, a: Anfitrion) : PaginaVista(c, a) {
    private val titulo = texto(c, "", if (chica) 34f else 42f, CREMA, SERIF)
    private val detalle = texto(c, "", 17f, 0xFFF3E4D8.toInt())
    private val cifras = LinearLayout(c)
    init {
        fondo.tema = Tema.RESPETO
        caja.sumar(titulo); caja.sumar(cifras, arriba = 22); caja.sumar(detalle, arriba = 20)
        val ver = accion("Ver mi progreso", true); ver.alTocar { a.abrirEspacio() }
        caja.sumar(ver, arriba = 26); caja.sumar(texto(c, "Desliza si quieres seguir jugando", 15f, Tema.RESPETO.acento, MEDIA).apply { gravity = Gravity.CENTER }, arriba = 16)
        llenar(false)
    }
    private fun accion(n: String, fuerte: Boolean) = texto(context, n, 16.5f, if (fuerte) Tema.RESPETO.abajo else CREMA, MEDIA).apply {
        gravity = Gravity.CENTER; isClickable = true; minHeight = dp(56); fondo(if (fuerte) Tema.RESPETO.acento else 0x24FFFFFF, 18f)
    }
    private fun cifra(n: Int, nombre: String, anim: Boolean) {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val num = texto(context, "$n", 40f, Tema.RESPETO.acento, SERIF)
        col.sumar(num); col.sumar(texto(context, nombre, 13.5f, 0xCCFFF6EC.toInt()))
        cifras.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (anim && n > 0) ValueAnimator.ofInt(0, n).apply { duration = 900; interpolator = SUAVE; addUpdateListener { num.text = "${it.animatedValue}" }; start() }
    }
    private fun llenar(anim: Boolean) {
        val p = a.progreso
        val vistas = p.plan.count { it.tipo == 'D' && it.id in p.destapadasHoy }
        val hechas = vistas + p.retosHoy
        val minimo = (p.plan.indexOfFirst { it.tipo == 'F' } + 1) / 2
        val completo = hechas >= minimo
        if (anim && completo) p.completarDia()
        titulo.text = if (completo) "Meta cumplida" else "Casi, casi"
        cifras.removeAllViews()
        cifra(vistas, if (vistas == 1) "truco nuevo" else "trucos vistos", anim)
        cifra(p.aciertosHoy, "de ${p.retosHoy} retos", anim)
        cifra(p.racha, if (p.racha == 1) "día seguido" else "días seguidos", anim)
        detalle.text = if (completo) when (val m = p.misiones.size) {
            0 -> "Leerlo es el primer paso. Escoge un truco y ponlo en práctica hoy."
            1 -> "Tienes una misión pendiente. Practicarla hoy vale más que ver diez tarjetas."
            else -> "Tienes $m misiones pendientes. Con hacer una hoy ya ganaste el día."
        }
        else "Te saltaste varias páginas. Vuelve atrás y juega al menos ${minimo - hechas} más para sumar el día."
    }
    override fun entrar() { llenar(true); a.refrescar() }
}
