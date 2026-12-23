package com.example.practicaanimacion.models

import com.example.practicaanimacion.observer.Observable
import com.example.practicaanimacion.observer.Observer
import kotlin.math.pow

class TableroJuego(private val ancho: Int = 10, private val alto: Int = 20) : Observable {
    private val tablero = Array(alto) { Array(ancho) { null as Square? } }
    private val observadores = mutableListOf<Observer>()
    private var piezaActual: Pieza? = null
    private var siguientePieza: Pieza? = FabricarPiezas.crearPiezaAleatoria(this)
    private var puntaje = 0
    private var nivel = 1
    private var velocidadCaida = 1000L
    private var juegoActivo = true
    var lineasTotales = 0
        private set
    var combo = 0
        private set
    var mejorCombo = 0
        private set
    var tetrises = 0
        private set
    var backToBack = false
        private set
    private var ultimoTetris = false
    private val lock = LockDelay()
    private var gravityElapsed = 0L
    var onPieceLocked: ((Int, List<String>) -> Unit)? = null


    fun generarNuevaPieza(): Boolean {
        lock.reset()
        gravityElapsed = 0L
        piezaActual = siguientePieza ?: FabricarPiezas.crearPiezaAleatoria(this)
        siguientePieza = FabricarPiezas.crearPiezaAleatoria(this)
        notifyObservers()
        return piezaActual?.let { !verificarColision(it, 0, 0) } ?: false
    }

    fun moverPiezaIzquierda(): Boolean {
        if (piezaActual != null && puedeMoverPieza(piezaActual!!, -1, 0)) {
            val grounded = enSuelo()
            piezaActual?.moverIzquierda()
            lock.move(grounded, enSuelo())
            notifyObservers()
            return true
        }
        return false
    }

    fun moverPiezaDerecha(): Boolean {
        if (piezaActual != null && puedeMoverPieza(piezaActual!!, 1, 0)) {
            val grounded = enSuelo()
            piezaActual?.moverDerecha()
            lock.move(grounded, enSuelo())
            notifyObservers()
            return true
        }
        return false
    }

    fun moverPiezaAbajo(): Boolean {
        if (piezaActual != null && puedeMoverPieza(piezaActual!!, 0, 1)) {
            piezaActual?.moverAbajo()
            if (enSuelo()) lock.contact()
            notifyObservers()
            return true
        } else if (piezaActual != null) {
            lock.contact()
            return false
        }
        return false
    }

    fun rotarPieza(): Boolean {
        val pieza = piezaActual ?: return false
        val before = pieza.obtenerCuadrados().map { it.x to it.y }
        val grounded = enSuelo()
        pieza.rotar()
        val success = before != pieza.obtenerCuadrados().map { it.x to it.y }
        if (success) lock.move(grounded, enSuelo())
        notifyObservers()
        return success
    }

    fun puedeMoverPieza(pieza: Pieza, dx: Int, dy: Int): Boolean {
        val cuadrados = pieza.obtenerCuadrados()

        for (cuadrado in cuadrados) {
            val x = (cuadrado.x / Square.ANCHO_CUADRADO).toInt() + dx
            val y = (cuadrado.y / Square.ALTO_CUADRADO).toInt() + dy

            if (x < 0 || x >= ancho || y < 0 || y >= alto) {
                return false
            }

            if (y >= 0 && tablero[y][x] != null) {
                return false
            }
        }

        return true
    }


    private fun verificarColision(pieza: Pieza, dx: Int, dy: Int): Boolean {
        val cuadrados = pieza.obtenerCuadrados()

        for (cuadrado in cuadrados) {
            val x = (cuadrado.x / Square.ANCHO_CUADRADO).toInt() + dx
            val y = (cuadrado.y / Square.ALTO_CUADRADO).toInt() + dy


            if (x < 0 || x >= ancho || y >= alto || (y >= 0 && tablero[y][x] != null)) {
                return true
            }
        }

        return false
    }

   private fun fijarPieza() {
       piezaActual?.let { pieza ->
           val cuadrados = pieza.obtenerCuadrados()
           for (cuadrado in cuadrados) {
               val x = (cuadrado.x / Square.ANCHO_CUADRADO).toInt()
               val y = (cuadrado.y / Square.ALTO_CUADRADO).toInt()
               if (y >= 0 && y < alto && x >= 0 && x < ancho) {
                   tablero[y][x] = Square(
                       x * Square.ANCHO_CUADRADO,
                       y * Square.ALTO_CUADRADO,
                       cuadrado.color
                   )
               }
           }
           val lineasEliminadas = eliminarLineasCompletas()
           val previousLevel = nivel
           actualizarPuntuacion(lineasEliminadas)
           val feedback = buildList {
               when (lineasEliminadas) {
                   2 -> add("¡DOBLE!")
                   3 -> add("¡TRIPLE!")
                   4 -> add("¡TETRIS!")
               }
               if (combo >= 2) add("¡COMBO x$combo!")
               if (backToBack) add("¡TETRIS CONSECUTIVOS!")
               if (nivel > previousLevel) add("¡SUBES DE NIVEL!")
           }
           onPieceLocked?.invoke(lineasEliminadas, feedback)
       }
       piezaActual = null
       notifyObservers()
   }


    private fun eliminarLineasCompletas(): Int {
        val filasCompletas = mutableListOf<Int>()

        for (y in alto - 1 downTo 0) {
            if (tablero[y].all { it != null }) {
                filasCompletas.add(y)
            }
        }
        if (filasCompletas.isEmpty()) return 0

        val nuevoTablero = Array(alto) { Array<Square?>(ancho) { null } }
        var nuevaFila = alto - 1

        for (y in alto - 1 downTo 0) {
            if (y !in filasCompletas) {
                for (x in 0 until ancho) {
                    nuevoTablero[nuevaFila][x] = tablero[y][x]
                    nuevoTablero[nuevaFila][x]?.y = nuevaFila * Square.ALTO_CUADRADO
                }
                nuevaFila--
            }
        }

        for (y in 0 until alto) {
            for (x in 0 until ancho) {
                tablero[y][x] = nuevoTablero[y][x]
            }
        }
        notifyObservers()
        return filasCompletas.size
    }




    private fun actualizarPuntuacion(lineasEliminadas: Int) {
        backToBack = false
        if (lineasEliminadas == 0) { combo = 0; return }
        combo++
        mejorCombo = maxOf(mejorCombo, combo)
        backToBack = lineasEliminadas == 4 && ultimoTetris
        ultimoTetris = lineasEliminadas == 4
        if (lineasEliminadas == 4) tetrises++

        val base = (100 * 2.0.pow(lineasEliminadas - 1).toInt()) * (nivel * 2)
        puntaje += base + (combo - 1) * 50 * nivel + if (backToBack) base / 2 else 0

        lineasTotales += lineasEliminadas
        nivel = lineasTotales / 10 + 1

        velocidadCaida = GameRules.fallSpeed(nivel)

        notifyObservers()
    }


    fun obtenerTablero(): Array<Array<Square?>> {
        return tablero.map { it.clone() }.toTypedArray()
    }

    fun obtenerPiezaActual(): Pieza? = piezaActual

    fun obtenerSiguientePieza(): Pieza? = siguientePieza

    fun obtenerPuntaje(): Int = puntaje

    fun obtenerNivel(): Int = nivel

    fun obtenerVelocidadCaida(): Long = velocidadCaida

    fun desactivarJuego() {
        juegoActivo = false
    }

    override fun addObserver(observer: Observer) {
        observadores.add(observer)
    }

    override fun notifyObservers() {
        observadores.forEach { it.update() }
    }

    fun establecerNivel(nivel: Int) {
        this.nivel = nivel
        velocidadCaida = GameRules.fallSpeed(nivel)
    }

    fun reiniciar() {
        for (y in 0 until alto) {
            for (x in 0 until ancho) {
                tablero[y][x] = null
            }
        }
        puntaje = 0
        nivel = 1
        lineasTotales = 0
        combo = 0
        mejorCombo = 0
        tetrises = 0
        backToBack = false
        ultimoTetris = false
        lock.reset()
        gravityElapsed = 0L
        FabricarPiezas.reiniciarBolsa(this)
        velocidadCaida = 1000L
        juegoActivo = true
        piezaActual = null
        siguientePieza = FabricarPiezas.crearPiezaAleatoria(this)
        notifyObservers()
    }

    fun obtenerSombraPieza(): List<Square>? {
        val pieza = piezaActual ?: return null
        var dy = 0
        while (puedeMoverPieza(pieza, 0, dy + 1)) {
            dy++
        }
        return pieza.obtenerCuadrados().map { square ->
            Square(
                square.x,
                square.y + dy * Square.ALTO_CUADRADO,
                square.color
            )
        }
    }

    private fun enSuelo(): Boolean = piezaActual?.let { !puedeMoverPieza(it, 0, 1) } ?: false

    fun avanzar(ms: Long) {
        if (piezaActual == null || !juegoActivo) return
        if (lock.advance(ms, enSuelo())) { fijarPieza(); return }
        gravityElapsed += ms
        if (gravityElapsed >= velocidadCaida) {
            gravityElapsed %= velocidadCaida
            moverPiezaAbajo()
        }
    }

    fun hardDrop() {
        val piece = piezaActual ?: return
        while (puedeMoverPieza(piece, 0, 1)) piece.moverAbajo()
        fijarPieza()
    }
}
