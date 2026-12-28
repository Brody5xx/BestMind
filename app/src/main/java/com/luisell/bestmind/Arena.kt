package com.luisell.bestmind

import java.util.Random

/** Personajes de la app. Cada uno acierta más y responde más rápido que el anterior. */
class Rival(val num: Int, val nombre: String, val apodo: String, val acierto: Int, val desde: Int, val hasta: Int, val color: Int, val reto: String)

class Puesto(val nombre: String, val puntos: Int, val yo: Boolean, val color: Int)
class CierreLiga(val puesto: Int, val antes: Int, val ahora: Int)

/** Las reglas de la competencia, separadas de las pantallas para poder probarlas. */
object Arena {
    const val RONDAS = 7
    const val RONDAS_RETO = 10
    const val MS = 8000L

    val rivales = listOf(
        Rival(0, "Pipo", "el distraído", 48, 4200, 7200, 0xFFFFC66B.toInt(), "¿Ya empezamos? Estaba mirando una mosca."),
        Rival(1, "Lola", "la optimista", 55, 3900, 6800, 0xFFFF9DB5.toInt(), "¡Hoy gano yo! Lo presiento."),
        Rival(2, "Beto", "el hablador", 60, 3600, 6400, 0xFF8ED1FC.toInt(), "Te cuento mi estrategia... bueno, mejor no."),
        Rival(3, "Nina", "la curiosa", 66, 3300, 5900, 0xFFB9B4FF.toInt(), "Leí tres libros esta semana. ¿Y tú?"),
        Rival(4, "Rocco", "el terco", 70, 3000, 5400, 0xFFFF8A73.toInt(), "Nadie me ha ganado hoy. Es temprano, pero cuenta."),
        Rival(5, "Maya", "la rápida", 74, 1900, 3900, 0xFF97E390.toInt(), "Parpadea y ya respondí."),
        Rival(6, "Don Gil", "el maestro", 80, 2800, 4900, 0xFFE8D5A8.toInt(), "La prisa es mala consejera, muchacho."),
        Rival(7, "Kira", "la detective", 84, 2400, 4400, 0xFF6FD8F5.toInt(), "Ya sé cuál vas a fallar."),
        Rival(8, "Zeta", "la máquina", 88, 1800, 3400, 0xFFC7D0DC.toInt(), "Probabilidad de que me ganes: baja."),
        Rival(9, "La Sombra", "nadie sabe quién es", 93, 1500, 3000, 0xFFFFE27A.toInt(), "Llegaste lejos. Hasta aquí.")
    )

    /** De 100 a 200 según lo rápido; siempre múltiplo de 4 para que quepa en el código. */
    fun puntos(bien: Boolean, resta: Float, doble: Boolean) = if (!bien) 0 else (100 + 4 * Math.round(25 * resta.coerceIn(0f, 1f))) * if (doble) 2 else 1

    /** Preguntas de una partida. Con la misma semilla salen siempre las mismas, para retar a un amigo. */
    fun preguntas(todas: List<Rapida>, semilla: Long, n: Int, usadas: Set<String> = emptySet()): List<Rapida> {
        val m = todas.shuffled(Random(semilla))
        return (m.filter { it.id !in usadas } + m.filter { it.id in usadas }).take(n)
    }

    // ---- Código para retar a un amigo: sin letras que se confundan ----
    private const val ABC = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    const val SEMILLAS = 32 * 32 * 32 * 32
    private fun letras(n: Int, k: Int): String { var x = n; val s = StringBuilder(); repeat(k) { s.append(ABC[x % 32]); x /= 32 }; return s.reverse().toString() }
    private fun control(semilla: Int, p: Int, total: Int) = ABC[(semilla * 7 + p * 13 + total) % 32]
    fun codigo(semilla: Int, puntos: Int, total: Int) = letras(semilla, 4) + "-" + letras(puntos / 4, 2) + control(semilla, puntos / 4, total)
    /** Devuelve semilla y puntos, o null si está mal escrito o es de otra versión. */
    fun leer(t: String, total: Int): Pair<Int, Int>? {
        val s = t.uppercase().replace('O', '0').replace('I', '1').replace('L', '1').filter { it in ABC }
        if (s.length != 7) return null
        fun num(x: String) = x.fold(0) { a, ch -> a * 32 + ABC.indexOf(ch) }
        val sem = num(s.substring(0, 4)); val p = num(s.substring(4, 6))
        return if (s[6] == control(sem, p, total) && p <= 550) sem to p * 4 else null
    }

    // ---- Liga semanal ----
    val divisiones = listOf("Bronce", "Plata", "Oro", "Rubí", "Diamante", "Leyenda")
    val coloresDivision = listOf(0xFFD99A6C.toInt(), 0xFFC9D3DE.toInt(), 0xFFFFC94D.toInt(), 0xFFFF7D93.toInt(), 0xFF7FE0FF.toInt(), 0xFFC9A6FF.toInt())
    private val METAS = intArrayOf(500, 900, 1400, 2000, 2800, 3800)
    private val FUERZAS = floatArrayOf(0.25f, 0.4f, 0.55f, 0.7f, 0.85f, 1f, 1.15f, 1.3f, 1.5f)
    private val NOMBRES = listOf("Nora", "Teo", "Vera", "Iker", "Alma", "Bruno", "Zoe", "Saúl", "Mía")

    /** La semana empieza el lunes. */
    fun semana(dia: Long) = Math.floorDiv(dia + 3, 7L)
    fun lunes(semana: Long) = semana * 7 - 3

    /**
     * Tabla de la semana. [avance] va de 0 a 1 y [porcion] es cuánta semana se juega.
     * Los personajes van sumando a ratos, como lo haría una persona, y nunca pierden puntos.
     */
    fun tabla(semana: Long, division: Int, avance: Float, porcion: Float, mios: Int): List<Puesto> {
        val fuerzas = FUERZAS.toList().shuffled(Random(semana * 31 + division))
        val otros = NOMBRES.mapIndexed { i, n ->
            val r = Random(semana * 131 + i * 17 + division * 7)
            val ratos = FloatArray(28) { val x = r.nextFloat(); if (x < 0.45f) 0f else x }
            val pos = avance.coerceIn(0f, 1f) * 28
            var s = 0f; for (k in 0 until 28) s += ratos[k] * (pos - k).coerceIn(0f, 1f)
            val total = METAS[division] * fuerzas[i] * (0.95f + 0.1f * r.nextFloat()) * porcion
            Puesto(n, (total * s / ratos.sum() / 5).toInt() * 5, false, rivales[i].color)
        }
        return (otros + Puesto("Tú", mios, true, CREMA)).sortedWith(compareByDescending<Puesto> { it.puntos }.thenByDescending { it.yo })
    }
    fun nuevaDivision(division: Int, puesto: Int) = when { puesto <= 3 -> minOf(division + 1, 5); puesto >= 8 -> maxOf(division - 1, 0); else -> division }
}
