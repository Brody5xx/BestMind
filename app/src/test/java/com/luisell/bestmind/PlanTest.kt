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
    @Test fun retos() {
        val d = Plan.elegir(todas, temas, emptyList(), emptySet(), 6)
        assertEquals(5, d.take(5).map { it.tema }.toSet().size)
        val p = Plan.armar(d, listOf("m08", "v08", "r08"))
        assertEquals('F', p.last().tipo); assertEquals(5, p.count { it.tipo == 'R' })
        p.forEachIndexed { i, x -> if (x.tipo == 'R' && x.id in d.map { it.id }) assertTrue(p.take(i).contains(Pagina('D', x.id))) }
    }
    @Test fun repaso() {
        var r = Plan.trasAcierto(null, 100); assertEquals(Repaso(1, 101), r)
        r = Plan.trasAcierto(r, 101); assertEquals(Repaso(2, 104), r)
        assertEquals(Repaso(0, 105), Plan.trasFallo(104)); assertEquals(5, Plan.trasAcierto(Repaso(5, 0), 0).nivel)
    }
}
