package com.example.practicaanimacion.models

data class EstadoJuego(
    val tableroActual: Array<Array<Square?>>,
    val piezaActual: Pieza?,
    val siguientePieza: Pieza?,
    val sombraPieza: List<Square>?,
    val nivel: Int,
    val activo: Boolean,
    val lineasTotales: Int = 0,
    val combo: Int = 0
)

sealed class EventoJuego {
    data class PiezaFijada(val lineas: Int, val combo: Int) : EventoJuego()
    data class FinJuego(val puntajeFinal: Int) : EventoJuego()
    data class Feedback(val textos: List<String>) : EventoJuego()
    data class Recompensa(val texto: String) : EventoJuego()
}
