package com.luisell.bestmind

enum class Tema(val letra: String, val nombre: String, val arriba: Int, val abajo: Int, val acento: Int) {
    PSICOLOGIA("P", "Psicología", 0xFF5A1D45.toInt(), 0xFF150612.toInt(), 0xFFFF8A73.toInt()),
    VOCABULARIO("V", "Vocabulario", 0xFF5B3410.toInt(), 0xFF170C03.toInt(), 0xFFFFC66B.toInt()),
    TECNOLOGIA("T", "Tecnología", 0xFF0A4260.toInt(), 0xFF020D16.toInt(), 0xFF6FD8F5.toInt()),
    DINERO("D", "Dinero", 0xFF0F4A35.toInt(), 0xFF03130D.toInt(), 0xFF97E390.toInt());

    companion object { fun de(l: String) = values().first { it.letra == l } }
}

class Tarjeta(
    val tema: Tema, val id: String, val gancho: String, val respuesta: String, val mas: String,
    val pregunta: String, val opciones: List<String>, val fuente: String
) {
    /** La opción correcta siempre es la primera en el archivo; en pantalla se mezclan. */
    val correcta get() = opciones[0]
}

object Contenido {
    fun leer(texto: String): List<Tarjeta> = texto.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { l ->
            val p = l.split("|")
            Tarjeta(Tema.de(p[0]), p[1], p[2], p[3], p[4], p[5], p.subList(6, 9), p[9])
        }.toList()
}

/** Una página del feed: D = dato, R = reto, F = final del día. */
data class Pagina(val tipo: Char, val id: String) {
    override fun toString() = "$tipo:$id"
    companion object { fun de(s: String) = Pagina(s[0], s.substring(2)) }
}
