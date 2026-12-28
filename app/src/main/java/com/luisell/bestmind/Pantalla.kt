package com.luisell.bestmind

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.HapticFeedbackConstants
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
    override val sonido = Sonido(c) { progreso.sonidos }
    private var nivelVisto = progreso.nivel
    private val nivel: TextView
    private val barraNivel: Avance

    private var partida: Partida? = null
    private var puestoVisto = 0

    init {
        progreso.prepararHoy()
        if (progreso.revisarLiga() != null) raiz.post { abrirArena() }
        puestoVisto = progreso.puesto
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
                    activa = position; progreso.posicion = position; voz.callar(); alargar(); refrescar(); encender()
                }
            })
        }
        pager.getChildAt(0).defaultFocusHighlightEnabled = false
        raiz.addView(pager, MATCH_PARENT, MATCH_PARENT)

        arriba = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        avance = Avance(c)
        arriba.sumar(avance, h = raiz.dp(3))
        val fila = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        racha = texto(c, "", 15f, CREMA, MEDIA).apply { gravity = Gravity.CENTER_VERTICAL; compoundDrawablePadding = dp(5); setCompoundDrawablesRelative(icono(R.drawable.ic_fuego, 0xFFFFA64D.toInt(), 19), null, null, null) }
        puntos = texto(c, "", 15f, 0xD9FFF6EC.toInt(), MEDIA)
        fila.addView(racha)
        nivel = texto(c, "", 15f, CREMA, MEDIA); barraNivel = Avance(c)
        fila.addView(nivel, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = raiz.dp(12) })
        fila.addView(barraNivel, LinearLayout.LayoutParams(raiz.dp(36), raiz.dp(6)).apply { marginStart = raiz.dp(7) })
        fila.addView(puntos, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = raiz.dp(10) })
        puntos.maxLines = 1; nivel.maxLines = 1
        val copa = ImageView(c).apply { setImageDrawable(icono(R.drawable.ic_copa, Tema.VOCABULARIO.acento, 24)); scaleType = ImageView.ScaleType.CENTER; contentDescription = "Arena" }
        copa.alTocar { abrirArena() }
        fila.addView(copa, raiz.dp(48), raiz.dp(48))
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
    private fun encender() = adaptador.vivos.forEach { it.poner(visible && hojas.isEmpty() && partida == null && it.pos == activa) }

    override fun refrescar() {
        val meta = progreso.plan.indexOfFirst { it.tipo == 'F' }
        avance.llenar(if (meta <= 0) 1f else (activa / meta.toFloat()).coerceAtMost(1f))
        val n = progreso.nivel
        nivel.text = "Nivel $n"; barraNivel.llenar(progreso.avanceNivel)
        // Durante una partida se espera al final para celebrar
        if (partida == null) {
            if (n > nivelVisto) subirNivel(n)
            nivelVisto = n
            val pu = progreso.puesto
            if (pu < puestoVisto) avisar("Subiste al puesto $pu de la liga")
            puestoVisto = pu
        }
        racha.text = "${progreso.racha}"; racha.contentDescription = "Racha: ${progreso.racha}"
        puntos.text = "${progreso.puntos}"; puntos.contentDescription = "${progreso.puntos} puntos"
    }
    fun alMostrar() { visible = true; if (progreso.revisarLiga() != null) { puestoVisto = progreso.puesto; abrirArena() }; if (progreso.prepararHoy()) recargar(0) else encender() }
    fun alOcultar() { visible = false; encender(); voz.callar() }
    /** Cierra el panel abierto. Devuelve false si no había ninguno. */
    fun atras(): Boolean { partida?.let { it.cerrar(); quitarPartida(); return true }; hojas.lastOrNull()?.cerrar() ?: return false; return true }

    override fun acierto(desde: View, color: Int) {
        val l = IntArray(2); val r = IntArray(2); desde.getLocationInWindow(l); raiz.getLocationInWindow(r)
        chispas.lanzar(l[0] - r[0] + desde.width / 2f, l[1] - r[1] + desde.height / 2f, color)
        puntos.animate().cancel(); puntos.pivotX = 0f; puntos.scaleX = 1.35f; puntos.scaleY = 1.35f
        puntos.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(REBOTE).start()
    }
    /** Siempre hay más páginas por delante. */
    private fun alargar() {
        if (activa < progreso.plan.size - 4) return
        // El dato y el aviso a la lista van juntos, fuera del deslizamiento, para que nunca se descuadren
        pager.post {
            if (activa >= progreso.plan.size - 4) { val antes = progreso.plan.size; adaptador.notifyItemRangeInserted(antes, progreso.alargar()) }
        }
    }

    override fun jugado(pos: Int, opcion: Int, desde: View, color: Int, tarjeta: String?) {
        val g = if (tarjeta != null) progreso.responder(pos, tarjeta, opcion) else progreso.jugar(pos, opcion)
        if (opcion == 0) {
            desde.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            acierto(desde, color); sonido.acierto(progreso.combo)
            flotar(desde, if (progreso.combo > 1) "+$g   Combo x${progreso.combo}" else "+$g", color)
        } else { desde.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); sonido.fallo() }
        refrescar()
    }
    override fun premio(desde: View, color: Int, rareza: Int) {
        acierto(desde, color); if (rareza > 1) raiz.postDelayed({ acierto(desde, color) }, 350)
        sonido.premio(rareza); refrescar()
    }
    /** Texto que sube y se desvanece. */
    private fun flotar(desde: View, t: String, color: Int) {
        val v = texto(c, t, 27f, color, SERIF).apply { setShadowLayer(raiz.dp(10f), 0f, 0f, 0xE6000000.toInt()); setPadding(dp(16), dp(8), dp(16), dp(8)) }
        val l = IntArray(2); val r = IntArray(2); desde.getLocationInWindow(l); raiz.getLocationInWindow(r)
        raiz.addView(v, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = (l[1] - r[1] - raiz.dp(54)).coerceAtLeast(0) })
        v.scaleX = 0.4f; v.scaleY = 0.4f
        v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(REBOTE).withEndAction {
            v.animate().translationY(-raiz.dp(70f)).alpha(0f).setStartDelay(450).setDuration(500).withEndAction { raiz.removeView(v) }.start()
        }.start()
    }
    private fun subirNivel(n: Int) {
        val v = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(0xD9100610.toInt()); isClickable = true }
        v.addView(texto(c, "Subiste a", 20f, 0xCCFFF6EC.toInt()).apply { gravity = Gravity.CENTER })
        val g = texto(c, "Nivel $n", 58f, Tema.VOCABULARIO.acento, SERIF).apply { gravity = Gravity.CENTER }
        v.addView(g)
        v.addView(texto(c, "Faltan ${progreso.faltaNivel} puntos para el siguiente", 16f, 0xCCFFF6EC.toInt()).apply { gravity = Gravity.CENTER })
        raiz.addView(v, raiz.indexOfChild(chispas), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        v.alpha = 0f; g.scaleX = 0.3f; g.scaleY = 0.3f
        v.animate().alpha(1f).setDuration(200).start(); g.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(REBOTE).start()
        raiz.post { chispas.lanzar(raiz.width / 2f, raiz.height * 0.45f, Tema.VOCABULARIO.acento, 90) }
        sonido.nivel()
        fun quitar() { v.animate().alpha(0f).setDuration(250).withEndAction { raiz.removeView(v) }.start() }
        v.setOnClickListener { quitar() }
        raiz.postDelayed({ quitar() }, 1900)
    }

    /** Aviso corto que baja desde arriba. */
    private fun avisar(t: String) {
        val v = texto(c, t, 15.5f, Tema.VOCABULARIO.abajo, MEDIA).apply { gravity = Gravity.CENTER; fondo(Tema.VOCABULARIO.acento, 22f); setPadding(dp(20), dp(11), dp(20), dp(12)) }
        raiz.addView(v, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = margenArriba + raiz.dp(72) })
        v.alpha = 0f; v.translationY = -raiz.dp(50f)
        v.animate().alpha(1f).translationY(0f).setDuration(350).setInterpolator(REBOTE).start()
        raiz.postDelayed({ v.animate().alpha(0f).translationY(-raiz.dp(50f)).setDuration(300).withEndAction { raiz.removeView(v) }.start() }, 2200)
    }

    // ---------------- Arena ----------------
    private fun jugar(modo: Modo, rival: Rival? = null, semilla: Int = 0, amigo: Int? = null) {
        hojas.toList().forEach { it.cerrar() }
        partida?.let { it.cerrar(); raiz.removeView(it) }
        voz.callar()
        val p = Partida(c, this, modo, rival, semilla, amigo, { v -> if (modo == Modo.DUELO) jugar(modo, v.siguiente()) else jugar(modo) }, ::quitarPartida)
        partida = p
        raiz.addView(p, raiz.indexOfChild(chispas), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        p.alpha = 0f; p.animate().alpha(1f).setDuration(250).start()
        encender()
    }
    private fun quitarPartida() {
        val p = partida ?: return
        partida = null
        p.animate().alpha(0f).setDuration(200).withEndAction { raiz.removeView(p) }.start()
        // Las invitaciones que quedan en el feed muestran al rival que toca ahora
        progreso.plan.forEachIndexed { i, x -> if (x.tipo == 'V') adaptador.notifyItemChanged(i) }
        refrescar(); raiz.post { encender() }
    }
    override fun duelo() = jugar(Modo.DUELO, Arena.rivales[progreso.rivalActual])
    override fun contrarreloj() = jugar(Modo.CONTRARRELOJ)
    override fun compartir(codigo: String, puntos: Int) {
        val t = "Te reto en BestMind. Hice $puntos puntos en ${Arena.RONDAS_RETO} preguntas, ¿me ganas?\n\nCódigo: $codigo\n\nEn la app toca la copa y escribe el código.\nDescarga (Android): https://github.com/Brody5xx/BestMind/releases/download/ultima-version/BestMind.apk"
        try { c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, t), "Enviar reto")) }
        catch (e: android.content.ActivityNotFoundException) { android.widget.Toast.makeText(c, "Código: $codigo", android.widget.Toast.LENGTH_LONG).show() }
    }

    fun abrirArena() {
        val cierre = progreso.ultimoCierre
        hoja("Arena", 0xFF15122B.toInt()) { l ->
            val gris = 0xB3FFF6EC.toInt(); val col = Tema.ENGANOS.acento
            fun titulo(t: String, arriba: Int = 28) = l.sumar(texto(c, t, 19f, CREMA, SERIF), arriba = arriba)
            fun boton(t: String, fuerte: Boolean, f: () -> Unit) = texto(c, t, 16f, if (fuerte) Tema.ENGANOS.abajo else CREMA, MEDIA).apply { gravity = Gravity.CENTER; isClickable = true; minHeight = dp(54); fondo(if (fuerte) col else 0x24FFFFFF, 18f); alTocar(f) }
            if (cierre != null) {
                val txt = "Quedaste en el puesto ${cierre.puesto}. " + when { cierre.ahora > cierre.antes -> "¡Subes a ${Arena.divisiones[cierre.ahora]}!"; cierre.ahora < cierre.antes -> "Bajas a ${Arena.divisiones[cierre.ahora]}. Esta semana la recuperas."; else -> "Sigues en ${Arena.divisiones[cierre.ahora]}." }
                val v = texto(c, txt, 16.5f, CREMA, MEDIA).apply { fondo(conAlfa(Arena.coloresDivision[cierre.ahora], 50), 16f, Arena.coloresDivision[cierre.ahora]); setPadding(dp(16), dp(13), dp(16), dp(14)) }
                l.sumar(v, arriba = 4); progreso.ultimoCierre = null
                if (cierre.ahora > cierre.antes) { sonido.nivel(); raiz.post { chispas.lanzar(raiz.width / 2f, raiz.height * 0.3f, Arena.coloresDivision[cierre.ahora], 80) } }
            }

            val r = Arena.rivales[progreso.rivalActual]
            titulo("Duelos", if (cierre != null) 20 else 4)
            val f = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
            f.addView(Cara(c, r.color, r.num), raiz.dp(76), raiz.dp(76))
            val d = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            d.sumar(texto(c, "${r.nombre}, ${r.apodo}", 17f, CREMA, MEDIA)); d.sumar(texto(c, "Rival ${r.num + 1} de 10. Has ganado ${progreso.duelosGanados} de ${progreso.duelosJugados} duelos.", 15f, gris), arriba = 2)
            f.addView(d, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = raiz.dp(12) })
            l.sumar(f, arriba = 6); l.sumar(boton("Retar a ${r.nombre}", true) { duelo() }, arriba = 10)

            titulo("Contrarreloj")
            l.sumar(texto(c, if (progreso.recordTiempo > 0) "Tu récord: ${progreso.recordTiempo} puntos en 60 segundos." else "¿Cuántas aciertas en 60 segundos? Todavía no tienes récord.", 15f, gris), arriba = 3)
            l.sumar(boton("Jugar contra el reloj", false) { contrarreloj() }, arriba = 10)

            titulo("Reta a un amigo")
            l.sumar(texto(c, "Los dos responden las mismas preguntas. Juega tú primero y envíale el código, o escribe el que te mandó.", 15f, gris), arriba = 3)
            l.sumar(boton("Crear un reto", false) { jugar(Modo.RETO, semilla = java.util.Random().nextInt(Arena.SEMILLAS)) }, arriba = 10)
            val fc = LinearLayout(c)
            val campo = android.widget.EditText(c).apply {
                hint = "Código"; textSize = 17f; setTextColor(CREMA); setHintTextColor(0x80FFF6EC.toInt()); isSingleLine = true
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                fondo(0x14FFFFFF, 18f, 0x40FFFFFF); setPadding(dp(16), 0, dp(16), 0); defaultFocusHighlightEnabled = false
            }
            val error = texto(c, "", 14.5f, 0xFFFF9A9A.toInt())
            fc.addView(campo, LinearLayout.LayoutParams(0, raiz.dp(54), 1f))
            fc.addView(boton("Entrar", false) {
                val x = Arena.leer(campo.text.toString(), progreso.extra.rapidas.size)
                if (x == null) error.text = "Ese código no es válido. Revísalo, y que los dos tengan la última versión de la app."
                else {
                    (c.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.hideSoftInputFromWindow(campo.windowToken, 0)
                    jugar(Modo.RETO, semilla = x.first, amigo = x.second)
                }
            }, LinearLayout.LayoutParams(raiz.dp(100), raiz.dp(54)).apply { marginStart = raiz.dp(8) })
            l.sumar(fc, arriba = 8); l.sumar(error, arriba = 4)

            val dv = progreso.division; val dc = Arena.coloresDivision[dv]
            titulo("Liga ${Arena.divisiones[dv]}", 20)
            val dias = progreso.diasLiga
            l.sumar(texto(c, "${if (dias == 1) "Termina hoy" else "Quedan $dias días"}. Los 3 primeros suben" + (if (dv > 0) " y los 3 últimos bajan." else ".") + " Todos tus puntos cuentan.", 15f, gris), arriba = 3)
            progreso.tablaLiga().forEachIndexed { i, x ->
                val fl = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(7), dp(16), dp(7)); if (x.yo) fondo(conAlfa(dc, 60), 14f, dc) }
                fl.addView(texto(c, "${i + 1}", 16f, if (i < 3) dc else gris, SERIF).apply { gravity = Gravity.CENTER }, raiz.dp(30), WRAP_CONTENT)
                fl.addView(texto(c, x.nombre, 16f, CREMA, if (x.yo) MEDIA else null), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = raiz.dp(10) })
                fl.addView(texto(c, "${x.puntos}", 16f, if (x.yo) CREMA else gris, MEDIA))
                l.sumar(fl, arriba = if (i == 0) 10 else 2)
            }
            l.sumar(texto(c, "Los rivales y los jugadores de la liga son personajes de la app. Para competir con gente de verdad, reta a un amigo.", 14f, 0x99FFF6EC.toInt()), arriba = 14)
        }
    }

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

        titulo("Frases ganadas")
        val fr = progreso.frases
        l.sumar(texto(c, "${fr.size} de ${progreso.extra.frases.size}. Salen en los cofres y son para usarlas tal cual.", 15f, gris), arriba = 4)
        fr.sortedByDescending { it.rareza }.forEach { f ->
            val v = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; fondo(conAlfa(f.color, 30), 16f, conAlfa(f.color, 110)); setPadding(dp(16), dp(11), dp(16), dp(13)) }
            v.sumar(texto(c, "${f.nombreRareza} · ${f.cuando}", 13f, f.color, MEDIA)); v.sumar(texto(c, f.texto, 16f), arriba = 2)
            l.sumar(v, arriba = 8)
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

        titulo("Trucos por día")
        val fm = LinearLayout(c); val ops = listOf(3, 5, 7, 10); val vs = ops.map { ficha("$it") }
        fun pintarMeta() = vs.forEachIndexed { i, v -> val si = progreso.meta == ops[i]; v.fondo(if (si) CREMA else 0x1FFFFFFF, 16f); v.setTextColor(if (si) 0xFF241019.toInt() else CREMA) }
        pintarMeta()
        vs.forEachIndexed { i, v ->
            v.alTocar { if (progreso.meta != ops[i]) { progreso.meta = ops[i]; pintarMeta(); cambiarPlan() } }
            fm.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = raiz.dp(8) })
        }
        l.sumar(fm, arriba = 8)

        titulo("Sonidos de los juegos")
        val so = ficha("")
        fun pintarSo() { val si = progreso.sonidos; so.text = if (si) "Encendidos" else "Apagados"; so.fondo(if (si) CREMA else 0x1FFFFFFF, 16f); so.setTextColor(if (si) 0xFF241019.toInt() else CREMA) }
        pintarSo(); so.alTocar { progreso.sonidos = !progreso.sonidos; pintarSo(); sonido.acierto(3) }
        l.sumar(so, arriba = 8)

        titulo("Voz automática")
        val vz = ficha("")
        fun pintarVoz() { val si = progreso.vozSola; vz.text = if (si) "Encendida: lee cada tarjeta" else "Apagada"; vz.fondo(if (si) CREMA else 0x1FFFFFFF, 16f); vz.setTextColor(if (si) 0xFF241019.toInt() else CREMA) }
        pintarVoz(); vz.alTocar { progreso.vozSola = !progreso.vozSola; pintarVoz() }
        l.sumar(vz, arriba = 8)

        titulo("Cómo funciona")
        l.sumar(texto(c, "1. Desliza hacia arriba: hay juegos, chats, trucos y cofres mezclados.\n2. Si aciertas varias seguidas haces combo y ganas hasta 25 puntos por jugada.\n3. En los trucos, toca para avanzar. Si lo vas a practicar, toca \"Lo voy a hacer\" y al día siguiente te pregunto.\n4. Los cofres traen puntos o frases para usar en tu vida.\n5. La barra de arriba es tu meta del día. Al llenarla sumas un día a tu racha, y puedes seguir si quieres.\n6. En la copa está la Arena: duelos, contrarreloj, retos con código y la liga de la semana.", 15.5f, gris).apply { setLineSpacing(0f, 1.35f) }, arriba = 6)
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
                'C' -> progreso.extra.let { e -> PaginaChat(h.marco.context, this@Pantalla, i, e.chats.first { it.id == pg.id }) }
                'X' -> progreso.extra.let { e -> PaginaRapida(h.marco.context, this@Pantalla, i, e.rapidas.first { it.id == pg.id }) }
                'B' -> progreso.extra.let { e -> PaginaLectura(h.marco.context, this@Pantalla, i, e.lecturas.first { it.id == pg.id }) }
                'G' -> PaginaMemoria(h.marco.context, this@Pantalla, i)
                'V' -> PaginaDuelo(h.marco.context, this@Pantalla)
                'S' -> PaginaCofre(h.marco.context, this@Pantalla, i)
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
