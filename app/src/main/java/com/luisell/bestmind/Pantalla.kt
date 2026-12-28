package com.luisell.bestmind

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

/** Toda la app: el feed, la barra de arriba y los paneles. */
class Pantalla(private val c: Context, override val progreso: Progreso) : Anfitrion {
    override var margenAbajo = 0
    override var margenArriba = 0
    val raiz = FrameLayout(c)
    private val pager: ViewPager2
    private val arriba: LinearLayout
    private val avance: Avance
    private val racha: TextView
    private val puntos: TextView
    private val chispas: Chispas
    private val adaptador = Adaptador()
    private val hojas = ArrayList<Hoja>()
    private var activa = 0
    private var visible = false
    override val voz = Voz(c)

    init {
        progreso.prepararHoy()
        voz.alCambiar = { si -> raiz.post { adaptador.cada { (it as? PaginaDato)?.pintarVoz(si && it.t.id == progreso.plan.getOrNull(activa)?.id) } } }
        pager = ViewPager2(c).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            offscreenPageLimit = 1
            adapter = adaptador
            setPageTransformer { v, p ->
                val f = abs(p).coerceAtMost(1f)
                v.scaleX = 1 - 0.07f * f; v.scaleY = 1 - 0.07f * f; v.alpha = 1 - 0.45f * f
            }
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    activa = position; progreso.posicion = position; voz.callar(); refrescar(); encender()
                }
            })
        }
        raiz.addView(pager, MATCH_PARENT, MATCH_PARENT)

        arriba = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        avance = Avance(c)
        arriba.sumar(avance, h = raiz.dp(3))
        val fila = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        racha = texto(c, "", 15f, CREMA, MEDIA).apply { gravity = Gravity.CENTER_VERTICAL; compoundDrawablePadding = dp(5); setCompoundDrawablesRelative(icono(R.drawable.ic_fuego, 0xFFFFA64D.toInt(), 19), null, null, null) }
        puntos = texto(c, "", 15f, 0xD9FFF6EC.toInt(), MEDIA)
        fila.addView(racha)
        fila.addView(puntos, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = raiz.dp(16) })
        val perfil = ImageView(c).apply { setImageDrawable(icono(R.drawable.ic_perfil, CREMA)); scaleType = ImageView.ScaleType.CENTER; contentDescription = "Mi espacio" }
        perfil.alTocar { abrirEspacio() }
        fila.addView(perfil, raiz.dp(48), raiz.dp(48))
        arriba.sumar(fila)
        raiz.addView(arriba, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        chispas = Chispas(c)
        raiz.addView(chispas, MATCH_PARENT, MATCH_PARENT)
        ponerMargenes()
        raiz.setOnApplyWindowInsetsListener { _, i ->
            @Suppress("DEPRECATION")
            if (i.systemWindowInsetTop != margenArriba || i.systemWindowInsetBottom != margenAbajo) {
                margenArriba = i.systemWindowInsetTop; margenAbajo = i.systemWindowInsetBottom
                ponerMargenes(); adaptador.cada { it.margenes() }
            }
            i
        }
        recargar()
    }

    private fun ponerMargenes() = arriba.setPadding(raiz.dp(24), margenArriba + raiz.dp(10), raiz.dp(12), 0)

    private fun recargar(a: Int = progreso.posicion) {
        adaptador.notifyDataSetChanged()
        activa = a.coerceIn(0, progreso.plan.size - 1)
        pager.setCurrentItem(activa, false)
        refrescar(); pager.post { encender() }
    }
    private fun encender() = adaptador.vivos.forEach { it.poner(visible && hojas.isEmpty() && it.pos == activa) }

    override fun refrescar() {
        avance.poner(activa, progreso.plan.size)
        racha.text = "${progreso.racha}"; racha.contentDescription = "Racha: ${progreso.racha}"
        puntos.text = if (progreso.puntos == 1) "1 punto" else "${progreso.puntos} puntos"
    }
    fun alMostrar() { visible = true; if (progreso.prepararHoy()) recargar(0) else encender() }
    fun alOcultar() { visible = false; encender(); voz.callar() }
    /** Cierra el panel abierto. Devuelve false si no había ninguno. */
    fun atras(): Boolean { hojas.lastOrNull()?.cerrar() ?: return false; return true }

    override fun acierto(desde: View, color: Int) {
        val l = IntArray(2); val r = IntArray(2); desde.getLocationInWindow(l); raiz.getLocationInWindow(r)
        chispas.lanzar(l[0] - r[0] + desde.width / 2f, l[1] - r[1] + desde.height / 2f, color)
        puntos.animate().cancel(); puntos.pivotX = 0f; puntos.scaleX = 1.35f; puntos.scaleY = 1.35f
        puntos.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(REBOTE).start()
    }
    override fun tresMas() { val p = progreso.plan.size - 1; progreso.otraRonda(); progreso.posicion = p; recargar(p) }

    // ---------------- Paneles ----------------
    private fun hoja(titulo: String, color: Int, llenar: (LinearLayout) -> Unit) {
        voz.callar()
        var h: Hoja? = null
        h = Hoja(raiz, titulo, color, margenAbajo, margenArriba + raiz.dp(40), llenar) {
            hojas.remove(h); adaptador.cada { (it as? PaginaDato)?.run { pintarGuardar(); pintarMision() } }; encender()
        }
        hojas.add(h); encender()
    }

    override fun masProfundo(t: Tarjeta) = hoja("Por qué funciona", mezcla(t.tema)) { l ->
        l.sumar(texto(c, t.mas, 18f).apply { setLineSpacing(0f, 1.38f) }, arriba = 6)
        l.sumar(texto(c, "Para seguir leyendo", 13f, t.tema.acento, MEDIA), arriba = 22)
        l.sumar(texto(c, t.fuente, 15f, 0xCCFFF6EC.toInt()), arriba = 2)
    }
    private fun mezcla(t: Tema) = Color.rgb((Color.red(t.arriba) * 2 + Color.red(t.abajo)) / 4, (Color.green(t.arriba) * 2 + Color.green(t.abajo)) / 4, (Color.blue(t.arriba) * 2 + Color.blue(t.abajo)) / 4)

    private fun abrirTarjeta(t: Tarjeta) = hoja(t.tema.nombre, mezcla(t.tema)) { l ->
        l.sumar(texto(c, t.gancho, 24f, CREMA, SERIF), arriba = 4)
        for ((n, x) in listOf("El truco" to t.truco, "En la vida real" to t.ejemplo, "Hazlo hoy" to t.hoy)) {
            l.sumar(texto(c, n, 14f, t.tema.acento, MEDIA), arriba = 18)
            l.sumar(texto(c, x, 17.5f).apply { setLineSpacing(0f, 1.3f) }, arriba = 3)
        }
        l.sumar(texto(c, "Por qué funciona", 14f, t.tema.acento, MEDIA), arriba = 18)
        l.sumar(texto(c, t.mas, 16.5f, 0xE0FFF6EC.toInt()).apply { setLineSpacing(0f, 1.35f) }, arriba = 3)
        l.sumar(texto(c, "Para seguir leyendo: ${t.fuente}", 14f, t.tema.acento), arriba = 18)
        val q = texto(c, if (progreso.guardada(t.id)) "Quitar de guardadas" else "Guardar", 16f, CREMA, MEDIA).apply { gravity = Gravity.CENTER; minHeight = dp(52); isClickable = true; fondo(0x24FFFFFF, 18f) }
        q.alTocar { q.text = if (progreso.alternarGuardada(t.id)) "Quitar de guardadas" else "Guardar" }
        l.sumar(q, arriba = 22)
    }

    override fun abrirEspacio() = hoja("Mi espacio", 0xFF241019.toInt()) { l ->
        fun titulo(t: String) = l.sumar(texto(c, t, 17f, CREMA, SERIF), arriba = 28)
        val gris = 0xB3FFF6EC.toInt()

        l.sumar(texto(c, "Mis misiones", 17f, CREMA, SERIF), arriba = 4)
        val cuenta = texto(c, "", 15f, gris); l.sumar(cuenta, arriba = 4)
        val m = progreso.misiones
        fun contar() { cuenta.text = (if (progreso.misiones.isEmpty()) "No tienes misiones pendientes. Toca \"Lo voy a hacer\" al final de una tarjeta. " else "Lo que te propusiste practicar. ") + "Cumplidas: ${progreso.hechas}." }
        contar()
        m.forEach { id ->
            val t = progreso.porId.getValue(id)
            val f = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; fondo(conAlfa(t.tema.acento, 36), 16f); setPadding(dp(16), dp(10), dp(10), dp(10)) }
            f.addView(texto(c, t.hoy, 15f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            val b = texto(c, "Hecho", 14.5f, t.tema.abajo, MEDIA).apply { gravity = Gravity.CENTER; minHeight = dp(48); setPadding(dp(14), 0, dp(14), 0); isClickable = true; fondo(t.tema.acento, 14f) }
            b.alTocar {
                progreso.cumplirMision(id); acierto(b, t.tema.acento); refrescar(); contar()
                b.isClickable = false; b.text = "+10"; f.animate().alpha(0.45f).setDuration(400).start()
            }
            f.addView(b, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = raiz.dp(12) })
            l.sumar(f, arriba = 8)
        }

        titulo("Mi avance")
        l.sumar(texto(c, "Has visto ${progreso.vistas.size} de ${progreso.total} trucos y dominas ${progreso.aprendidas()}. Un truco se domina al acertar su reto tres veces.", 15.5f, gris), arriba = 4)
        for (t in Tema.values()) {
            val tot = progreso.porId.values.count { it.tema == t }; val v = progreso.vistas.count { progreso.porId.getValue(it).tema == t }
            val f = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
            f.addView(texto(c, t.nombre, 15f), LinearLayout.LayoutParams(raiz.dp(148), WRAP_CONTENT))
            val barra = LinearLayout(c).apply { fondo(0x24FFFFFF, 5f); clipToOutline = true }
            barra.addView(View(c).apply { fondo(t.acento, 5f) }, LinearLayout.LayoutParams(0, MATCH_PARENT, v.toFloat()))
            barra.addView(View(c), LinearLayout.LayoutParams(0, MATCH_PARENT, (tot - v).toFloat()))
            f.addView(barra, LinearLayout.LayoutParams(0, raiz.dp(9), 1f))
            f.addView(texto(c, "$v/$tot", 14f, gris).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(raiz.dp(52), WRAP_CONTENT))
            l.sumar(f, arriba = 12)
        }

        titulo("Guardadas")
        val g = progreso.guardadas
        if (g.isEmpty()) l.sumar(texto(c, "Toca Guardar en una tarjeta y la encontrarás aquí.", 15f, gris), arriba = 6)
        g.forEach { id ->
            val t = progreso.porId.getValue(id)
            val v = texto(c, t.gancho, 15.5f).apply { isClickable = true; fondo(conAlfa(t.tema.acento, 36), 16f); setPadding(dp(16), dp(13), dp(16), dp(13)) }
            v.alTocar { abrirTarjeta(t) }
            l.sumar(v, arriba = 8)
        }

        titulo("Mis temas")
        var fila = LinearLayout(c)
        Tema.values().forEachIndexed { i, t ->
            val v = ficha(t.nombre)
            fun pintar() { val si = t in progreso.temas; v.fondo(if (si) t.acento else 0x1FFFFFFF, 16f); v.setTextColor(if (si) t.abajo else CREMA) }
            pintar()
            v.alTocar {
                val s = progreso.temas
                val n = if (t in s) s - t else s + t
                if (n.isNotEmpty()) { progreso.temas = n; pintar(); cambiarPlan() }
            }
            if (i % 2 == 0) { fila = LinearLayout(c); l.sumar(fila, arriba = 8) }
            fila.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i % 2 == 1) marginStart = raiz.dp(8) })
        }

        titulo("Tarjetas por día")
        val fm = LinearLayout(c); val ops = listOf(4, 6, 8, 10); val vs = ops.map { ficha("$it") }
        fun pintarMeta() = vs.forEachIndexed { i, v -> val si = progreso.meta == ops[i]; v.fondo(if (si) CREMA else 0x1FFFFFFF, 16f); v.setTextColor(if (si) 0xFF241019.toInt() else CREMA) }
        pintarMeta()
        vs.forEachIndexed { i, v ->
            v.alTocar { if (progreso.meta != ops[i]) { progreso.meta = ops[i]; pintarMeta(); cambiarPlan() } }
            fm.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = raiz.dp(8) })
        }
        l.sumar(fm, arriba = 8)

        titulo("Voz automática")
        val vz = ficha("")
        fun pintarVoz() { val si = progreso.vozSola; vz.text = if (si) "Encendida: lee cada tarjeta" else "Apagada"; vz.fondo(if (si) CREMA else 0x1FFFFFFF, 16f); vz.setTextColor(if (si) 0xFF241019.toInt() else CREMA) }
        pintarVoz(); vz.alTocar { progreso.vozSola = !progreso.vozSola; pintarVoz() }
        l.sumar(vz, arriba = 8)

        titulo("Cómo funciona")
        l.sumar(texto(c, "1. Lee la situación y toca para ver el truco, un ejemplo y qué hacer hoy. Para volver un paso, toca a la izquierda.\n2. Si lo vas a practicar, toca \"Lo voy a hacer\". Al día siguiente te pregunto si lo hiciste.\n3. Desliza hacia arriba para pasar a la siguiente tarjeta.\n4. Los retos te ponen en una situación. Si fallas, vuelve mañana. Si aciertas, vuelve cada vez más tarde.\n5. Al llegar al final sumas un día a tu racha.", 15.5f, gris).apply { setLineSpacing(0f, 1.35f) }, arriba = 6)
        l.sumar(texto(c, "Developer: Luisell Peña Rodríguez", 13f, 0x80FFF6EC.toInt()), arriba = 26)
    }
    private fun ficha(n: String) = texto(c, n, 15.5f, CREMA, MEDIA).apply { gravity = Gravity.CENTER; minHeight = dp(50); setPadding(dp(8), dp(8), dp(8), dp(8)); isClickable = true }
    private fun cambiarPlan() { progreso.rehacerResto(); recargar() }

    // ---------------- Feed ----------------
    private inner class Hueco(val marco: FrameLayout) : RecyclerView.ViewHolder(marco) {
        var pagina: PaginaVista? = null
        var pos = -1
        private var encendida = false
        fun poner(si: Boolean) { if (si != encendida) { encendida = si; pagina?.activar(si) } }
        fun soltar() { poner(false); pagina = null; pos = -1; marco.removeAllViews() }
    }
    private inner class Adaptador : RecyclerView.Adapter<Hueco>() {
        val vivos = HashSet<Hueco>()
        fun cada(f: (PaginaVista) -> Unit) = vivos.forEach { h -> h.pagina?.let(f) }
        override fun getItemCount() = progreso.plan.size
        override fun onCreateViewHolder(p: ViewGroup, tipo: Int) = Hueco(FrameLayout(p.context).apply { layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT) })
        override fun onBindViewHolder(h: Hueco, i: Int) {
            h.soltar(); h.pos = i; vivos.add(h)
            val pg = progreso.plan[i]
            val v = when (pg.tipo) {
                'D' -> PaginaDato(h.marco.context, this@Pantalla, progreso.porId.getValue(pg.id))
                'M' -> PaginaMision(h.marco.context, this@Pantalla, progreso.porId.getValue(pg.id))
                'R' -> PaginaReto(h.marco.context, this@Pantalla, progreso.porId.getValue(pg.id), i)
                else -> PaginaFinal(h.marco.context, this@Pantalla)
            }
            h.pagina = v; h.marco.addView(v, MATCH_PARENT, MATCH_PARENT)
            if (i == activa) h.marco.post { encender() }
        }
        override fun onViewRecycled(h: Hueco) { h.soltar(); vivos.remove(h) }
    }
}
