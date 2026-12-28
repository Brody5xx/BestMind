package com.luisell.bestmind

class Chat(val id: String, val tema: Tema, val nombre: String, val mensajes: List<String>, val opciones: List<String>, val bien: String, val mal: String, val leccion: String)
class Rapida(val id: String, val tema: Tema, val tipo: String, val frase: String, val opciones: List<String>, val explica: String) {
    private val fija get() = opciones.any { it == "Mentira" || it == "Estafa" }
    /** Dos palabras cortas caben lado a lado. */
    val corta get() = opciones.all { it.length < 9 }
    /** Verdad y Estafa van siempre a la izquierda; lo demás se mezcla. */
    fun orden(azar: java.util.Random) = if (fija) (if (opciones[0] in listOf("Verdad", "Estafa")) listOf(0, 1) else listOf(1, 0)) else listOf(0, 1).shuffled(azar)
}
class Lectura(val id: String, val tema: Tema, val titulo: String, val texto: String, val pregunta: String, val opciones: List<String>)
class Frase(val id: String, val rareza: Int, val cuando: String, val texto: String) {
    val nombreRareza get() = when (rareza) { 1 -> "Común"; 2 -> "Rara"; else -> "Épica" }
    val color get() = when (rareza) { 1 -> Tema.LECTURA.acento; 2 -> Tema.ENGANOS.acento; else -> Tema.VOCABULARIO.acento }
}

/** El contenido de los juegos. */
class Extra(leer: (String) -> String) {
    private fun filas(t: String) = t.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("|") }.toList()
    val chats = filas(leer("chats.txt")).map { Chat(it[0], Tema.de(it[1])!!, it[2], it[3].split("~"), it.subList(4, 7), it[7], it[8], it[9]) }
    val rapidas = filas(leer("rapidas.txt")).map { Rapida(it[0], Tema.de(it[1])!!, it[2], it[3], it.subList(4, 6), it[6]) }
    val lecturas = filas(leer("lecturas.txt")).map { Lectura(it[0], Tema.de(it[1])!!, it[2], it[3], it[4], it.subList(5, 8)) }
    val frases = filas(leer("frases.txt")).map { Frase(it[0], it[1].toInt(), it[2], it[3]) }

    /** Palabras del juego de memoria. */
    val palabras = ("Luna Perro Llave Pan Reloj Barco Fuego Silla Queso Tren Gato Lápiz Nube Zapato Café Puente Limón Radio Mesa Flor Botella Avión Libro Ratón Espejo Pizza Tambor Lluvia Camisa Pájaro Moneda Escalera " +
        "Helado Guitarra Carta Tigre Ventana Jabón Montaña Dado Sombrero Pez Lámpara Arroz Corona Bicicleta Hormiga Martillo Playa Uva Payaso Cuchara Volcán Globo Nieve Cebolla Robot Isla Anillo Pelota").split(" ")
}

/** Qué hay dentro de un cofre. */
class Premio(val puntos: Int, val frase: Frase?)
