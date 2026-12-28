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
    fun acierto(desde: View, color: Int)
    fun refrescar()
    fun cincoMas()
    fun abrirEspacio()
}

abstract class PaginaVista(c: Context, val a: Anfitrion) : FrameLayout(c) {
    protected val fondo = Fondo(c)
    protected val caja = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM }
    /** Pantallas bajitas o con letra grande usan un tamaño menor para que nada se corte. */
    protected val chica = resources.configuration.let { it.screenHeightDp / it.fontScale < 700 }
    init {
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

class PaginaDato(c: Context, a: Anfitrion, val t: Tarjeta) : PaginaVista(c, a) {
    private val gancho = TextoVivo(c).apply { typeface = SERIF; textSize = if (chica) 27f else 33f; setTextColor(CREMA); setLineSpacing(0f, 1.1f) }
    private val respuesta = TextoVivo(c).apply { textSize = if (chica) 17f else 19f; setTextColor(CREMA); setLineSpacing(0f, 1.25f); visibility = GONE }
    private val pista = texto(c, "Toca para descubrir", 15f, t.tema.acento, MEDIA)
    private val acciones = LinearLayout(c).apply { visibility = GONE }
    private val guardar = boton("Guardar", R.drawable.ic_guardar)
    private val oir = boton("Escuchar", R.drawable.ic_voz)
    private val mas = boton("Saber más", R.drawable.ic_mas)
    private var abierta = false
    private var late: ValueAnimator? = null

    init {
        fondo.tema = t.tema
        caja.sumar(etiqueta(t.tema.nombre, t.tema.acento), WRAP_CONTENT)
        gancho.poner(t.gancho); respuesta.poner(t.respuesta)
        caja.sumar(gancho, arriba = 14)
        caja.sumar(respuesta, arriba = 16)
        caja.sumar(pista, arriba = 22)
        listOf(guardar, oir, mas).forEachIndexed { i, b ->
            acciones.addView(b, LinearLayout.LayoutParams(0, dp(62), 1f).apply { if (i > 0) marginStart = dp(8) })
        }
        caja.sumar(acciones, arriba = 22)
        isClickable = true
        isSoundEffectsEnabled = false
        setOnClickListener { if (!abierta) abrir(true) }
        contentDescription = t.gancho
        guardar.alTocar { a.progreso.alternarGuardada(t.id); pintarGuardar() }
        oir.alTocar { if (a.voz.hablando) a.voz.callar() else a.voz.decir(t.gancho + " " + t.respuesta) }
        mas.alTocar { a.masProfundo(t) }
        pintarGuardar()
        if (t.id in a.progreso.destapadasHoy) abrir(false) else gancho.ocultar()
    }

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

    private fun abrir(conAnimacion: Boolean) {
        abierta = true
        late?.cancel(); pista.alpha = 1f
        if (conAnimacion) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            TransitionManager.beginDelayedTransition(caja, ChangeBounds().setDuration(420).setInterpolator(SUAVE))
        }
        gancho.mostrar()
        respuesta.visibility = VISIBLE; pista.visibility = GONE; acciones.visibility = VISIBLE
        if (conAnimacion) {
            respuesta.aparecer(45, 160)
            acciones.alpha = 0f; acciones.animate().alpha(1f).setStartDelay(420).setDuration(400).start()
            if (a.progreso.destapar(t.id)) a.refrescar()
            if (a.progreso.vozSola) a.voz.decir(t.respuesta)
        }
    }

    override fun entrar() {
        if (abierta) return
        gancho.aparecer(70, 120)
        late = ValueAnimator.ofFloat(1f, 0.4f).apply {
            duration = 900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
            addUpdateListener { pista.alpha = it.animatedValue as Float }; start()
        }
        if (a.progreso.vozSola) a.voz.decir(t.gancho)
    }
    override fun salir() { late?.cancel(); if (!abierta) gancho.ocultar() }
    override fun onDetachedFromWindow() { late?.cancel(); super.onDetachedFromWindow() }
}

class PaginaReto(c: Context, a: Anfitrion, val t: Tarjeta, private val pos: Int) : PaginaVista(c, a) {
    private val pregunta = TextoVivo(c).apply { typeface = SERIF; textSize = if (chica) 23f else 28f; setTextColor(CREMA); setLineSpacing(0f, 1.12f) }
    private val orden = listOf(0, 1, 2).shuffled(Random(t.id.hashCode() * 31L + pos + a.progreso.hoy()))
    private val botones = ArrayList<TextView>()
    private val cierre = texto(c, "", if (chica) 15f else 16.5f, 0xFFF3E4D8.toInt()).apply { visibility = INVISIBLE }

    init {
        fondo.tema = t.tema
        caja.sumar(etiqueta("Reto: ¿te acuerdas?", t.tema.acento), WRAP_CONTENT)
        pregunta.poner(t.pregunta); caja.sumar(pregunta, arriba = 14)
        orden.forEachIndexed { i, op ->
            val b = texto(c, t.opciones[op], if (chica) 15.5f else 17f, CREMA, MEDIA).apply {
                gravity = Gravity.CENTER_VERTICAL; minHeight = dp(if (chica) 50 else 58); setPadding(dp(18), dp(10), dp(18), dp(10)); isClickable = true
                fondo(0x24FFFFFF, 18f, 0x40FFFFFF)
            }
            b.alTocar { elegir(op, b) }
            botones.add(b); caja.sumar(b, arriba = if (i == 0) 22 else 10)
        }
        // El espacio de la explicación queda reservado para que los botones no salten al responder
        cierre.text = t.respuesta
        caja.sumar(cierre, arriba = 18)
        a.progreso.respuestaHoy(pos)?.let { pintar(it) }
    }

    private fun elegir(op: Int, b: View) {
        if (a.progreso.respuestaHoy(pos) != null) return
        a.progreso.responder(pos, t.id, op)
        pintar(op)
        cierre.alpha = 0f; cierre.animate().alpha(1f).setDuration(450).setStartDelay(200).start()
        if (op == 0) {
            b.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); a.acierto(b, t.tema.acento)
        } else {
            b.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 380
                addUpdateListener { val f = it.animatedValue as Float; b.translationX = dp(9f) * kotlin.math.sin(f * 19f) * (1 - f) }
                start()
            }
        }
        a.refrescar()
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
        cierre.text = if (op == 0) t.respuesta else "Volverá mañana. ${t.respuesta}"
        cierre.visibility = VISIBLE
    }
    override fun entrar() { if (a.progreso.respuestaHoy(pos) == null) pregunta.aparecer(50, 100) }
}

class PaginaFinal(c: Context, a: Anfitrion) : PaginaVista(c, a) {
    private val titulo = texto(c, "", if (chica) 34f else 42f, CREMA, SERIF)
    private val detalle = texto(c, "", 17f, 0xFFF3E4D8.toInt())
    private val cifras = LinearLayout(c)
    init {
        fondo.tema = Tema.PSICOLOGIA
        caja.sumar(titulo); caja.sumar(cifras, arriba = 22); caja.sumar(detalle, arriba = 20)
        val mas = accion("Cinco tarjetas más", true); mas.alTocar { a.cincoMas() }
        val ver = accion("Ver mi progreso", false); ver.alTocar { a.abrirEspacio() }
        caja.sumar(mas, arriba = 26); caja.sumar(ver, arriba = 10)
        llenar(false)
    }
    private fun accion(n: String, fuerte: Boolean) = texto(context, n, 16.5f, if (fuerte) Tema.PSICOLOGIA.abajo else CREMA, MEDIA).apply {
        gravity = Gravity.CENTER; isClickable = true; minHeight = dp(56); fondo(if (fuerte) Tema.PSICOLOGIA.acento else 0x24FFFFFF, 18f)
    }
    private fun cifra(n: Int, nombre: String, anim: Boolean) {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val num = texto(context, "$n", 40f, Tema.PSICOLOGIA.acento, SERIF)
        col.sumar(num); col.sumar(texto(context, nombre, 13.5f, 0xCCFFF6EC.toInt()))
        cifras.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (anim && n > 0) ValueAnimator.ofInt(0, n).apply { duration = 900; interpolator = SUAVE; addUpdateListener { num.text = "${it.animatedValue}" }; start() }
    }
    private fun llenar(anim: Boolean) {
        val p = a.progreso
        val vistas = p.plan.count { it.tipo == 'D' && it.id in p.destapadasHoy }
        val minimo = (minOf(p.meta, p.datosHoy) + 1) / 2
        val completo = vistas >= minimo
        if (anim && completo) p.completarDia()
        titulo.text = if (completo) "Listo por hoy" else "Casi, casi"
        cifras.removeAllViews()
        cifra(vistas, if (vistas == 1) "idea nueva" else "ideas vistas", anim)
        cifra(p.aciertosHoy, "de ${p.retosHoy} retos", anim)
        cifra(p.racha, if (p.racha == 1) "día seguido" else "días seguidos", anim)
        detalle.text = if (completo) "Tu cerebro ya tiene con qué trabajar. Mañana te preguntaré por algunas de estas ideas."
        else "Te saltaste varias. Vuelve atrás y destapa al menos ${minimo - vistas} más para sumar el día."
    }
    override fun entrar() { llenar(true); a.refrescar() }
}
