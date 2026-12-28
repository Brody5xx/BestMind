package com.luisell.bestmind

import android.content.Context
import java.time.LocalDate

/** Todo lo que la app recuerda. Vive solo en el teléfono. */
class Progreso(c: Context, private val todas: List<Tarjeta>) {
    private val p = c.getSharedPreferences("best_mind", Context.MODE_PRIVATE)
    val porId = todas.associateBy { it.id }
    val total get() = todas.size

    init {
        // El contenido cambió por completo: se empieza el día de nuevo, sin perder puntos ni racha
        if (p.getInt("contenido", 1) < CONTENIDO)
            p.edit().putInt("contenido", CONTENIDO).remove("diaPlan").remove("plan").remove("temas").remove("meta").apply()
    }
    private companion object { const val CONTENIDO = 2 }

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

    var puntos: Int get() = p.getInt("puntos", 0); set(v) = p.edit().putInt("puntos", v).apply()
    var meta: Int get() = p.getInt("meta", 6); set(v) = p.edit().putInt("meta", v).apply()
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
    val retosHoy get() = lista("respuestas").size
    val datosHoy get() = plan.count { it.tipo == 'D' }

    private fun guardarPlan(l: List<Pagina>) { plan = l; poner("plan", l.map { it.toString() }) }

    /** Devuelve true si empezó un día nuevo. */
    fun prepararHoy(): Boolean {
        val h = hoy()
        if (p.getLong("diaPlan", -1) == h) {
            if (plan.isEmpty()) plan = lista("plan").map { Pagina.de(it) }.filter { it.tipo == 'F' || it.id in porId }
            if (plan.isNotEmpty()) return false
        }
        p.edit().putLong("diaPlan", h).putInt("pos", 0).putString("destapadas", "").putString("respuestas", "").apply()
        val inicio = listOfNotNull(misionAnterior()?.let { Pagina('M', it) })
        guardarPlan(inicio + Plan.armar(Plan.elegir(todas, temas, vistas, emptySet(), meta), pendientes(meta / 2)))
        return true
    }

    /** Agrega tres tarjetas más al terminar. */
    fun otraRonda() {
        val antes = plan.dropLast(1)
        val fuera = antes.filter { it.tipo != 'M' }.map { it.id }.toSet()
        val datos = Plan.elegir(todas, temas, vistas, fuera, 3).ifEmpty { Plan.elegir(todas, temas, vistas, emptySet(), 3) }
        guardarPlan(antes + Plan.armar(datos, pendientes(1).filter { it !in fuera }))
    }

    /** Al cambiar temas o meta, conserva lo que ya pasó y rehace el resto. */
    fun rehacerResto() {
        val hasta = maxOf(posicion, lista("respuestas").maxOfOrNull { it.substringBefore("=").toInt() } ?: 0)
        val antes = plan.take(hasta + 1).filter { it.tipo != 'F' }
        val fuera = antes.filter { it.tipo != 'M' }.map { it.id }.toSet()
        val faltan = meta - antes.count { it.tipo == 'D' }
        val datos = if (faltan > 0) Plan.elegir(todas, temas, vistas, fuera, faltan) else emptyList()
        guardarPlan(antes + Plan.armar(datos, pendientes(meta / 2).filter { it !in fuera }))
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

    fun responder(pos: Int, id: String, opcion: Int) {
        if (respuestaHoy(pos) != null) return
        poner("respuestas", lista("respuestas") + "$pos=$opcion")
        ponerRepaso(id, if (opcion == 0) Plan.trasAcierto(repaso(id), hoy()) else Plan.trasFallo(hoy()))
        if (opcion == 0) puntos += 5
    }
}
