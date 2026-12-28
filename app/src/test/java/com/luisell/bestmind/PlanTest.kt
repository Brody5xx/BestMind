package com.luisell.bestmind
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PlanTest {
    private val todas = Contenido.leer(File("src/main/assets/tarjetas.txt").readText())
    private val temas = Tema.values().toSet()
    @Test fun contenido() {
        assertEquals(40, todas.size); assertEquals(40, todas.map { it.id }.toSet().size)
        todas.forEach { assertEquals(it.id, 3, it.opciones.toSet().size); assertFalse(it.id, listOf(it.truco, it.ejemplo, it.hoy, it.mas, it.fuente).any { x -> x.isBlank() || '~' in x }) }
        Tema.values().forEach { t -> assertEquals(8, todas.count { it.tema == t }) }
    }
    @Test fun variosDiasSinRepetir() {
        val vistas = ArrayList<String>()
        repeat(5) { val e = Plan.elegir(todas, temas, vistas, emptySet(), 8); assertEquals(8, e.size); assertTrue(e.none { it.id in vistas }); vistas += e.map { it.id } }
        assertEquals(vistas.take(6), Plan.elegir(todas, temas, vistas, emptySet(), 6).map { it.id })
    }
    @Test fun pocosTemas() = assertEquals(8, Plan.elegir(todas, setOf(Tema.RESPETO), emptyList(), emptySet(), 20).size)
    @Test fun feed() {
        repeat(200) { s ->
            val d = Plan.elegir(todas, temas, emptyList(), emptySet(), 5); var n = 0
            val p = Plan.armar(d, listOf("m08", "v08"), true, java.util.Random(s.toLong()), s) { Pagina(it, "${n++}") }
            assertEquals('F', p.last().tipo); assertEquals(5, p.count { it.tipo == 'D' }); assertTrue(p.any { it.tipo == 'S' }); assertTrue(p.first().tipo in "CXGBV")
            p.zipWithNext { a, b -> assertNotEquals(a.tipo, b.tipo) }
            p.forEachIndexed { i, x -> if (x.tipo == 'R' && x.id in d.map { it.id }) assertTrue(p.take(i).contains(Pagina('D', x.id))) }
        }
    }
    @Test fun extra() {
        val e = Extra { File("src/main/assets/$it").readText() }
        assertEquals(60, e.palabras.toSet().size)
        (e.chats.map { it.opciones } + e.rapidas.map { it.opciones } + e.lecturas.map { it.opciones }).forEach { assertEquals(it.size, it.toSet().size) }
        assertEquals(24, e.frases.map { it.id }.toSet().size)
    }
    @Test fun repaso() {
        var r = Plan.trasAcierto(null, 100); assertEquals(Repaso(1, 101), r)
        r = Plan.trasAcierto(r, 101); assertEquals(Repaso(2, 104), r)
        assertEquals(Repaso(0, 105), Plan.trasFallo(104)); assertEquals(5, Plan.trasAcierto(Repaso(5, 0), 0).nivel)
    }
    private val rap = Extra { File("src/main/assets/$it").readText() }.rapidas
    @Test fun preguntasRapidas() {
        assertEquals(102, rap.size); assertEquals(102, rap.map { it.id }.toSet().size)
        assertEquals("frases repetidas", rap.size, rap.map { it.tipo + it.frase }.toSet().size)
        rap.forEach { assertEquals(it.id, setOf(0, 1), it.orden(java.util.Random()).toSet()) }
    }
    @Test fun codigos() {
        val r = java.util.Random(1)
        repeat(5000) {
            val s = r.nextInt(Arena.SEMILLAS); val p = 4 * r.nextInt(551); val c = Arena.codigo(s, p, 102)
            assertEquals(s to p, Arena.leer(c, 102)); assertEquals(s to p, Arena.leer(" " + c.lowercase().replace("0", "o").replace("1", "l"), 102))
            assertNull(Arena.leer(c, 103))
        }
        listOf("", "hola", "ABCD", "ABCD-EFGH").forEach { assertNull(Arena.leer(it, 102)) }
        assertEquals(Arena.preguntas(rap, 77, 10).map { it.id }, Arena.preguntas(rap, 77, 10).map { it.id })
        assertEquals(200, Arena.puntos(true, 1f, false)); assertEquals(400, Arena.puntos(true, 1f, true)); assertEquals(0, Arena.puntos(false, 1f, true))
        val u = rap.take(60).map { it.id }.toSet(); assertTrue(Arena.preguntas(rap, 5, 7, u).none { it.id in u })
    }
    @Test fun liga() {
        assertEquals(java.time.DayOfWeek.MONDAY, java.time.LocalDate.ofEpochDay(Arena.lunes(Arena.semana(20815))).dayOfWeek)
        for (s in 2900L..2960L) for (d in 0..5) {
            var antes = Arena.tabla(s, d, 0f, 1f, 0).associate { it.nombre to it.puntos }
            assertTrue(antes.values.all { it == 0 })
            for (k in 1..50) { val t = Arena.tabla(s, d, k / 50f, 1f, 100); val m = t.associate { it.nombre to it.puntos }; antes.keys.filter { it != "Tú" }.forEach { assertTrue(m.getValue(it) >= antes.getValue(it)) }; assertEquals(10, t.size); antes = m }
        }
        assertEquals(1, Arena.nuevaDivision(0, 3)); assertEquals(0, Arena.nuevaDivision(0, 10)); assertEquals(5, Arena.nuevaDivision(5, 1)); assertEquals(2, Arena.nuevaDivision(2, 5)); assertEquals(1, Arena.nuevaDivision(2, 8))
    }
    /** Alguien que acierta casi todo pero sin correr debe ganar a los primeros y sufrir con los últimos. */
    @Test fun dificultad() {
        val r = java.util.Random(3)
        val g = Arena.rivales.map { x -> (0 until 4000).count {
            var a = 0; var b = 0
            repeat(Arena.RONDAS) { k -> val d = k == Arena.RONDAS - 1; a += Arena.puntos(r.nextInt(100) < 82, 1 - (2500 + r.nextInt(2500)) / 8000f, d); b += Arena.puntos(r.nextInt(100) < x.acierto, 1 - (x.desde + r.nextInt(x.hasta - x.desde)) / 8000f, d) }
            a > b } / 40 }
        println("GANA% $g"); assertTrue(g[0] > 85); assertTrue(g[9] in 8..40); assertTrue(g[0] > g[4] && g[4] > g[9])
    }
}
