package com.luisell.bestmind

import android.content.Context
import java.time.LocalDate

/** Todo lo que la app recuerda. Vive solo en el teléfono. */
class Progreso(c: Context, private val todas: List<Tarjeta>, val extra: Extra) {
    private val p = c.getSharedPreferences("best_mind", Context.MODE_PRIVATE)
    val porId = todas.associateBy { it.id }
    val total get() = todas.size

    init {
        // Cuando cambia el contenido se empieza el día de nuevo, sin perder puntos ni racha
        val v = p.getInt("contenido", 1)
        if (v < CONTENIDO) {
            val e = p.edit().putInt("contenido", CONTENIDO).remove("diaPlan").remove("plan").remove("meta")
            if (v < 2) e.remove("temas")
            e.apply()
        }
    }
    private companion object { const val CONTENIDO = 3 }

    fun hoy(): Long = LocalDate.now().toEpochDay()
    private fun lista(k: String) = (p.getString(k, "") ?: "").split(",").filter { it.isNotEmpty() }
    private fun poner(k: String, l: Collection<String>) = p.edit().putString(k, l.joinToString(",")).apply()

    // Tarjetas destapadas, de la más antigua a la más reciente
    val vistas: List<String> get() = lista("vistas").filter { it in porId }
    val guardadas: List<String> get() = lista("guardadas").filter { it in porId }
    fun guardada(id: String) = id in lista("guardadas")
    fun alternarGuardada(id: String): Boolean {
        val l = lista("guardadas").toMutableList()
        val esta = l.remove(id)
        if (!esta) l.add(0, id)
        poner("guardadas", l)
        return !esta
    }

    fun repaso(id: String): Repaso? = p.getString("r_$id", null)?.split(":")?.let { Repaso(it[0].toInt(), it[1].toLong()) }
    private fun ponerRepaso(id: String, r: Repaso) = p.edit().putString("r_$id", "${r.nivel}:${r.dia}").apply()
    fun pendientes(n: Int): List<String> {
        val h = hoy()
        return vistas.filter { porId.getValue(it).tema in temas }
            .mapNotNull { id -> repaso(id)?.let { id to it.dia } }
            .filter { it.second <= h }.sortedBy { it.second }.take(n).map { it.first }
    }
    fun aprendidas(t: Tema? = null) = vistas.count { (t == null || porId.getValue(it).tema == t) && (repaso(it)?.nivel ?: 0) >= 3 }

    /** Todo lo que suma puntos suma también para la liga de la semana. */
    var puntos: Int get() = p.getInt("puntos", 0)
        set(v) {
            val liga = p.getInt("ligaPuntos", 0) + maxOf(0, v - puntos)
            p.edit().putInt("puntos", v).putInt("ligaPuntos", liga).apply()
        }
    var meta: Int get() = p.getInt("meta", 5); set(v) = p.edit().putInt("meta", v).apply()
    var vozSola: Boolean get() = p.getBoolean("voz", false); set(v) = p.edit().putBoolean("voz", v).apply()
    var temas: Set<Tema>
        get() = lista("temas").mapNotNull { Tema.de(it) }.toSet().ifEmpty { Tema.values().toSet() }
        set(v) = poner("temas", v.map { it.letra })

    /** La racha sigue viva si el último día completo fue hoy o ayer. */
    val racha: Int get() = if (p.getLong("ultimo", 0) >= hoy() - 1) p.getInt("racha", 0) else 0
    fun completarDia(): Boolean {
        val h = hoy(); val u = p.getLong("ultimo", 0)
        if (u == h) return false
        p.edit().putInt("racha", if (u == h - 1) p.getInt("racha", 0) + 1 else 1).putLong("ultimo", h).apply()
        return true
    }

    // ---- Niveles, combo y premios ----
    var sonidos: Boolean get() = p.getBoolean("sonidos", true); set(v) = p.edit().putBoolean("sonidos", v).apply()
    private fun piso(n: Int) = 30 * n * (n - 1)
    val nivel: Int get() { var n = 1; while (puntos >= piso(n + 1)) n++; return n }
    val avanceNivel: Float get() { val n = nivel; return (puntos - piso(n)) / (piso(n + 1) - piso(n)).toFloat() }
    val faltaNivel: Int get() = piso(nivel + 1) - puntos
    var combo = 0; private set
    var nivelMemoria: Int get() = p.getInt("memoria", 4); set(v) = p.edit().putInt("memoria", v.coerceIn(4, 9)).apply()
    var velocidad: Int get() = p.getInt("velocidad", 230); set(v) = p.edit().putInt("velocidad", v.coerceIn(150, 500)).apply()
    val frases: List<Frase> get() { val l = lista("frases"); return extra.frases.filter { it.id in l } }

    /** Suma el combo y los puntos. Devuelve cuántos puntos ganó. */
    private fun premiar(bien: Boolean): Int {
        combo = if (bien) combo + 1 else 0
        val g = if (bien) 5 * minOf(combo, 5) else 0
        puntos += g
        return g
    }
    fun jugar(pos: Int, opcion: Int): Int {
        if (respuestaHoy(pos) != null) return 0
        poner("respuestas", lista("respuestas") + "$pos=$opcion")
        return premiar(opcion == 0)
    }
    /** La mitad de los cofres trae una frase nueva; los demás, puntos. */
    fun abrirCofre(pos: Int, azar: java.util.Random = java.util.Random()): Premio {
        poner("respuestas", lista("respuestas") + "$pos=9")
        val tiene = lista("frases"); val faltan = extra.frases.filter { it.id !in tiene }
        if (faltan.isNotEmpty() && azar.nextInt(100) < 55) {
            val d = azar.nextInt(100); val r = if (d < 60) 1 else if (d < 90) 2 else 3
            val f = (faltan.filter { it.rareza == r }.ifEmpty { faltan }).let { it[azar.nextInt(it.size)] }
            poner("frases", tiene + f.id); puntos += 10
            return Premio(10, f)
        }
        val g = if (azar.nextInt(100) < 15) 100 else 10 + 5 * azar.nextInt(7)
        puntos += g
        return Premio(g, null)
    }
    /** Va dando los juegos en un orden mezclado y sin repetir hasta agotarlos. */
    private fun juego(t: Char): Pagina {
        val k = "n$t"; val i = p.getInt(k, 0); p.edit().putInt(k, i + 1).apply()
        fun <T> turno(l: List<T>): T = l.shuffled(java.util.Random(41L + i / l.size))[i % l.size]
        return Pagina(t, when (t) {
            'C' -> turno(extra.chats.filter { it.tema in temas }.ifEmpty { extra.chats }).id
            'X' -> turno(extra.rapidas.filter { it.tema in temas }.ifEmpty { extra.rapidas }).id
            'B' -> turno(extra.lecturas).id
            else -> "$i"
        })
    }
    private fun armar(datos: List<Tarjeta>, pend: List<String>, conFinal: Boolean): List<Pagina> {
        val t = p.getInt("rueda", 0); p.edit().putInt("rueda", t + maxOf(datos.size * 2, 4)).apply()
        return Plan.armar(datos, pend, conFinal, java.util.Random(), t, ::juego)
    }
    private val conocidos = porId.keys + extra.chats.map { it.id } + extra.rapidas.map { it.id } + extra.lecturas.map { it.id }

    // ---- Competencia ----
    val rivalActual: Int get() = p.getInt("rival", 0)
    val duelosGanados: Int get() = p.getInt("duelosG", 0)
    val duelosJugados: Int get() = p.getInt("duelosJ", 0)
    val recordTiempo: Int get() = p.getInt("recordT", 0)
    /** Últimas preguntas que salieron, para no repetirlas pronto. */
    val usadas: Set<String> get() = lista("usadas").toSet()
    fun marcarUsada(id: String) = poner("usadas", (lista("usadas") - id + id).takeLast(60))
    fun sumar(n: Int): Int { puntos += n; return n }
    fun cerrarDuelo(r: Rival, gano: Boolean): Int {
        val primera = gano && r.num == rivalActual
        val e = p.edit().putInt("duelosJ", duelosJugados + 1)
        if (gano) e.putInt("duelosG", duelosGanados + 1)
        if (primera) e.putInt("rival", minOf(r.num + 1, 9))
        e.apply()
        return sumar(if (!gano) 5 else 25 + 5 * r.num + if (primera) 25 else 0)
    }
    fun cerrarTiempo(n: Int): Int {
        val record = n > recordTiempo
        if (record) p.edit().putInt("recordT", n).apply()
        return sumar(minOf(n / 10, 60) + if (record) 20 else 0)
    }

    /** Resultado de la semana pasada que todavía no ha visto. */
    var ultimoCierre: CierreLiga? = null
    val division: Int get() = p.getInt("division", 0)
    val puntosLiga: Int get() = p.getInt("ligaPuntos", 0)
    private fun ms(dia: Long) = LocalDate.ofEpochDay(dia).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    /** Cierra la semana que terminó. Devuelve cómo quedó, si la jugó. */
    fun revisarLiga(ahora: Long = System.currentTimeMillis()): CierreLiga? {
        val s = Arena.semana(hoy()); val v = p.getLong("ligaSemana", -1)
        if (v == s) return null
        val antes = division; val mios = puntosLiga
        var cierre: CierreLiga? = null
        val e = p.edit().putLong("ligaSemana", s).putInt("ligaPuntos", 0)
        if (v < 0) e.putLong("ligaDesde", ahora)      // la primera semana empieza el día en que llega
        else {
            e.putLong("ligaDesde", ms(Arena.lunes(s)))
            if (mios > 0) {
                val puesto = Arena.tabla(v, antes, 1f, porcion(v), mios).indexOfFirst { it.yo } + 1
                val ahoraDiv = Arena.nuevaDivision(antes, puesto)
                e.putInt("division", ahoraDiv); cierre = CierreLiga(puesto, antes, ahoraDiv); ultimoCierre = cierre
            }
        }
        e.apply()
        return cierre
    }
    private fun porcion(s: Long): Float { val f = ms(Arena.lunes(s + 1)); return ((f - p.getLong("ligaDesde", ms(Arena.lunes(s)))) / 604_800_000f).coerceIn(0.05f, 1f) }
    fun tablaLiga(ahora: Long = System.currentTimeMillis()): List<Puesto> {
        val s = p.getLong("ligaSemana", Arena.semana(hoy())); val ini = p.getLong("ligaDesde", ahora); val fin = ms(Arena.lunes(s + 1))
        return Arena.tabla(s, division, (ahora - ini) / maxOf(1L, fin - ini).toFloat(), porcion(s), puntosLiga)
    }
    val puesto: Int get() = tablaLiga().indexOfFirst { it.yo } + 1
    val diasLiga: Int get() = (Arena.lunes(Arena.semana(hoy()) + 1) - hoy()).toInt()

    // ---- Misiones: lo que se propuso poner en práctica ----
    private fun conDia() = lista("misiones").map { it.split("@") }.filter { it.size == 2 && it[0] in porId }
    val misiones: List<String> get() = conDia().map { it[0] }
    val hechas: Int get() = p.getInt("hechas", 0)
    /** La más antigua que se propuso antes de hoy. */
    private fun misionAnterior() = conDia().filter { it[1].toLong() < hoy() }.minByOrNull { it[1].toLong() }?.get(0)
    fun alternarMision(id: String): Boolean {
        val l = lista("misiones").toMutableList()
        val esta = l.removeAll { it.startsWith("$id@") }
        if (!esta) l.add("$id@${hoy()}")
        poner("misiones", l)
        return !esta
    }
    fun cumplirMision(id: String) {
        if (id !in misiones) return
        alternarMision(id)
        p.edit().putInt("hechas", hechas + 1).apply()
        puntos += 10
    }

    // ---- El plan de hoy ----
    var plan: List<Pagina> = emptyList(); private set
    var posicion: Int get() = p.getInt("pos", 0); set(v) = p.edit().putInt("pos", v).apply()
    val destapadasHoy: Set<String> get() = lista("destapadas").toSet()
    /** Respuesta que dio en cada reto de hoy: id de la tarjeta a opción elegida (0 es la correcta). */
    fun respuestaHoy(pos: Int): Int? = lista("respuestas").firstOrNull { it.startsWith("$pos=") }?.substringAfter("=")?.toInt()
    val aciertosHoy get() = lista("respuestas").count { it.endsWith("=0") }
    val retosHoy get() = lista("respuestas").count { !it.endsWith("=9") }
    val datosHoy get() = plan.count { it.tipo == 'D' }

    private fun guardarPlan(l: List<Pagina>) { plan = l; poner("plan", l.map { it.toString() }) }

    /** Devuelve true si empezó un día nuevo. */
    fun prepararHoy(): Boolean {
        val h = hoy()
        if (p.getLong("diaPlan", -1) == h) {
            if (plan.isEmpty()) plan = lista("plan").map { Pagina.de(it) }.filter { it.tipo in "FGSV" || it.id in conocidos }
            if (plan.isNotEmpty()) return false
        }
        p.edit().putLong("diaPlan", h).putInt("pos", 0).putString("destapadas", "").putString("respuestas", "").apply()
        val inicio = listOfNotNull(misionAnterior()?.let { Pagina('M', it) })
        guardarPlan(inicio + armar(Plan.elegir(todas, temas, vistas, emptySet(), meta), pendientes(meta / 2), true))
        return true
    }

    /** El feed no se acaba: agrega otra tanda cuando se acerca el final. Devuelve cuántas páginas sumó. */
    fun alargar(): Int {
        val fuera = plan.takeLast(40).filter { it.tipo != 'M' }.map { it.id }.toSet()
        val nuevas = armar(Plan.elegir(todas, temas, vistas, fuera, 2), pendientes(1).filter { it !in fuera }, false)
        guardarPlan(plan + nuevas)
        return nuevas.size
    }

    /** Al cambiar temas o meta, conserva lo que ya pasó y rehace el resto. */
    fun rehacerResto() {
        val hasta = maxOf(posicion, lista("respuestas").maxOfOrNull { it.substringBefore("=").toInt() } ?: 0)
        val antes = plan.take(hasta + 1)
        val fuera = antes.filter { it.tipo != 'M' }.map { it.id }.toSet()
        val pasoMeta = antes.any { it.tipo == 'F' }
        val faltan = if (pasoMeta) 2 else meta - antes.count { it.tipo == 'D' }
        val datos = if (faltan > 0) Plan.elegir(todas, temas, vistas, fuera, faltan) else emptyList()
        guardarPlan(antes + armar(datos, pendientes(meta / 2).filter { it !in fuera }, !pasoMeta))
    }

    /** Marca una tarjeta como destapada. Devuelve true la primera vez de hoy. */
    fun destapar(id: String): Boolean {
        if (id in destapadasHoy) return false
        poner("destapadas", destapadasHoy + id)
        poner("vistas", vistas.filter { it != id } + id)
        if (repaso(id) == null) ponerRepaso(id, Plan.trasFallo(hoy()))
        puntos += 2
        return true
    }

    fun responder(pos: Int, id: String, opcion: Int): Int {
        if (respuestaHoy(pos) != null) return 0
        ponerRepaso(id, if (opcion == 0) Plan.trasAcierto(repaso(id), hoy()) else Plan.trasFallo(hoy()))
        return jugar(pos, opcion)
    }
}
