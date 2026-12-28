package com.luisell.bestmind

/** Repaso de una tarjeta: nivel (0 a 5) y el día en que toca volver a preguntarla. */
data class Repaso(val nivel: Int, val dia: Long)

object Plan {
    /** Días de espera según el nivel. Cada acierto aleja el repaso; un fallo lo trae a mañana. */
    private val ESPERA = longArrayOf(1, 3, 7, 16, 35)

    fun trasAcierto(r: Repaso?, hoy: Long): Repaso {
        val n = ((r?.nivel ?: 0) + 1).coerceAtMost(5)
        return Repaso(n, hoy + ESPERA[n - 1])
    }
    fun trasFallo(hoy: Long) = Repaso(0, hoy + 1)

    private val ORDEN = Tema.values()

    /** Elige [n] tarjetas: primero las nuevas; si se acaban, las que hace más tiempo no salen. */
    fun elegir(todas: List<Tarjeta>, temas: Set<Tema>, vistas: List<String>, fuera: Set<String>, n: Int): List<Tarjeta> {
        val libres = todas.filter { it.tema in temas && it.id !in fuera }
        val orden = vistas.withIndex().associate { it.value to it.index }
        val nuevas = Tema.values().associateWith { t -> ArrayDeque(libres.filter { it.tema == t && it.id !in orden }) }
        val viejas = ArrayDeque(libres.filter { it.id in orden }.sortedBy { orden[it.id] })
        val salida = ArrayList<Tarjeta>()
        var i = 0
        while (salida.size < n) {
            if (nuevas.values.all { it.isEmpty() }) {
                salida.add(viejas.removeFirstOrNull() ?: break)
            } else {
                nuevas.getValue(ORDEN[i % ORDEN.size]).removeFirstOrNull()?.let { salida.add(it) }
                i++
            }
        }
        return salida
    }

    /** Entre tarjeta y tarjeta van dos juegos, siempre distintos al anterior. */
    private const val RUEDA = "CXGXVXBXCGXVCXGB"

    /**
     * Arma el feed. [juego] da el siguiente juego de cada tipo; [turno] es por dónde va la rueda.
     * Los cofres caen cada 4 a 7 páginas, sin que se sepa cuándo.
     */
    fun armar(datos: List<Tarjeta>, pendientes: List<String>, conFinal: Boolean, azar: java.util.Random, turno: Int, juego: (Char) -> Pagina): List<Pagina> {
        val out = ArrayList<Pagina>()
        val cola = ArrayDeque(pendientes.filter { p -> datos.none { it.id == p } })
        var t = turno; var cofre = 4 + azar.nextInt(4)
        fun poner(p: Pagina) { out.add(p); if (--cofre == 0) { out.add(juego('S')); cofre = 4 + azar.nextInt(4) } }
        datos.forEachIndexed { i, d ->
            repeat(2) { poner(juego(RUEDA[t++ % RUEDA.length])) }
            poner(Pagina('D', d.id))
            val k = i + 1
            if (k % 3 == 0) poner(Pagina('R', datos[i - 2].id)) else cola.removeFirstOrNull()?.let { poner(Pagina('R', it)) }
        }
        if (datos.isEmpty()) repeat(4) { poner(juego(RUEDA[t++ % RUEDA.length])) }
        if (conFinal) out.add(Pagina('F', "fin"))
        return out
    }
}
