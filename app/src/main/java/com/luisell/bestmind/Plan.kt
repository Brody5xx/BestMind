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

    /** Psicología sale el doble que los demás temas porque es el favorito. */
    private val ORDEN = listOf(Tema.PSICOLOGIA, Tema.VOCABULARIO, Tema.PSICOLOGIA, Tema.TECNOLOGIA, Tema.DINERO)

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

    /** Mezcla los datos con retos: repasos pendientes y preguntas sobre algo visto hace un momento. */
    fun armar(datos: List<Tarjeta>, pendientes: List<String>): List<Pagina> {
        val out = ArrayList<Pagina>()
        val cola = ArrayDeque(pendientes.filter { p -> datos.none { it.id == p } })
        datos.forEachIndexed { i, t ->
            out.add(Pagina('D', t.id))
            val k = i + 1
            if (k % 5 == 3) cola.removeFirstOrNull()?.let { out.add(Pagina('R', it)) }
            if (k % 5 == 0) {
                out.add(Pagina('R', datos[i - 3].id))
                cola.removeFirstOrNull()?.let { out.add(Pagina('R', it)) }
            }
        }
        out.add(Pagina('F', "fin"))
        return out
    }
}
