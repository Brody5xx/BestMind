package com.luisell.bestmind
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PlanTest {
    private val todas = Contenido.leer(File("src/main/assets/tarjetas.txt").readText())
    private val temas = Tema.values().toSet()
    @Test fun contenido() {
        assertEquals(60, todas.size); assertEquals(60, todas.map { it.id }.toSet().size)
        todas.forEach { assertEquals(it.id, 3, it.opciones.toSet().size); assertTrue(it.id, it.opciones.none { o -> o.isBlank() }) }
    }
    @Test fun seisDiasSinRepetir() {
        val vistas = ArrayList<String>()
        repeat(6) { d ->
            val e = Plan.elegir(todas, temas, vistas, emptySet(), 10)
            assertEquals(10, e.size); assertTrue("día $d", e.none { it.id in vistas }); vistas += e.map { it.id }
        }
        val e = Plan.elegir(todas, temas, vistas, emptySet(), 10)   // ya no hay nuevas: vuelven las más antiguas
        assertEquals(vistas.take(10), e.map { it.id })
    }
    @Test fun pocosTemas() = assertEquals(12, Plan.elegir(todas, setOf(Tema.DINERO), emptyList(), emptySet(), 20).size)
    @Test fun retos() {
        val d = Plan.elegir(todas, temas, emptyList(), emptySet(), 10)
        val p = Plan.armar(d, listOf("p24", "v12"))
        assertEquals('F', p.last().tipo); assertEquals(4, p.count { it.tipo == 'R' }); assertEquals(1, p.count { it.tipo == 'F' })
        p.forEachIndexed { i, x -> if (x.tipo == 'R' && x.id in d.map { it.id }) assertTrue(p.take(i).contains(Pagina('D', x.id))) }
    }
    @Test fun repaso() {
        var r = Plan.trasAcierto(null, 100); assertEquals(Repaso(1, 101), r)
        r = Plan.trasAcierto(r, 101); assertEquals(Repaso(2, 104), r)
        assertEquals(Repaso(0, 105), Plan.trasFallo(104)); assertEquals(5, Plan.trasAcierto(Repaso(5, 0), 0).nivel)
    }
}
