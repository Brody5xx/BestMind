package com.luisell.bestmind

enum class Tema(val letra: String, val nombre: String, val arriba: Int, val abajo: Int, val acento: Int) {
    MEMORIA("M", "Memoria", 0xFF5A1D45.toInt(), 0xFF150612.toInt(), 0xFFFF8A73.toInt()),
    LECTURA("L", "Leer mejor", 0xFF0A4260.toInt(), 0xFF020D16.toInt(), 0xFF6FD8F5.toInt()),
    ENGANOS("E", "Que no te engañen", 0xFF2F2A6E.toInt(), 0xFF090718.toInt(), 0xFFB9B4FF.toInt()),
    RESPETO("R", "Ganar respeto", 0xFF0F4A35.toInt(), 0xFF03130D.toInt(), 0xFF97E390.toInt()),
    VOCABULARIO("V", "Hablar y escribir", 0xFF5B3410.toInt(), 0xFF170C03.toInt(), 0xFFFFC66B.toInt());

    companion object { fun de(l: String) = values().firstOrNull { it.letra == l } }
}

class Tarjeta(
    val tema: Tema, val id: String, val gancho: String, val truco: String, val ejemplo: String, val hoy: String, val mas: String,
    val pregunta: String, val opciones: List<String>, val fuente: String
) {
    /** La opción correcta siempre es la primera en el archivo; en pantalla se mezclan. */
    val correcta get() = opciones[0]
}

object Contenido {
    fun leer(texto: String): List<Tarjeta> = texto.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { l ->
            val p = l.split("|").map { it.replace(" ~", "\n").replace("~", "\n") }
            Tarjeta(Tema.de(p[0])!!, p[1], p[2], p[3], p[4], p[5], p[6], p[7], p.subList(8, 11), p[11])
        }.toList()
}

/** Una página del feed: D = tarjeta, R = reto, M = misión pendiente, F = meta del día,
 *  C = chat, X = pregunta rápida, G = memoria, B = lectura relámpago, S = cofre, V = invitación a duelo. */
data class Pagina(val tipo: Char, val id: String) {
    override fun toString() = "$tipo:$id"
    companion object { fun de(s: String) = Pagina(s[0], s.substring(2)) }
}
