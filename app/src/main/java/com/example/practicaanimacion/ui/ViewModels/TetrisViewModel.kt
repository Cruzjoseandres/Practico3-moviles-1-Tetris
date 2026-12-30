package com.example.practicaanimacion.viewmodels

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.practicaanimacion.db.models.Puntaje
import com.example.practicaanimacion.models.EstadoJuego
import com.example.practicaanimacion.models.EventoJuego
import com.example.practicaanimacion.models.TableroJuego
import com.example.practicaanimacion.observer.Observer
import com.example.practicaanimacion.repositories.PlayerProfileRepository
import com.example.practicaanimacion.repositories.PuntajeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TetrisViewModel(application: Application) : AndroidViewModel(application) {
    private val _estadoJuego = MutableLiveData<EstadoJuego>()
    val estadoJuego: LiveData<EstadoJuego> = _estadoJuego
    private val _puntaje = MutableLiveData(0)
    val puntaje: LiveData<Int> = _puntaje
    private val _nivel = MutableLiveData(1)
    val nivel: LiveData<Int> = _nivel
    private val effects = Channel<EventoJuego>(Channel.UNLIMITED)
    val eventos = effects.receiveAsFlow()
    private val tableroJuego = TableroJuego()
    private val profile = PlayerProfileRepository(application)
    private var loop: Job? = null
    private var juegoActivo = false
    private var started = false
    private var puntajeFinal = 0
    private var nivelFinal = 1
    var estaPausado = false
        private set

    init {
        tableroJuego.addObserver(object : Observer {
            override fun update() = publish()
        })
        tableroJuego.onPieceLocked = { lines, feedback ->
            effects.trySend(EventoJuego.PiezaFijada(lines, tableroJuego.combo))
            if (feedback.isNotEmpty()) effects.trySend(EventoJuego.Feedback(feedback))
            profile.recordPiece(tableroJuego, lines).forEach { effects.trySend(EventoJuego.Recompensa(it)) }
        }
    }

    private fun publish() {
        _puntaje.value = tableroJuego.obtenerPuntaje()
        _nivel.value = tableroJuego.obtenerNivel()
        _estadoJuego.value = EstadoJuego(
            tableroJuego.obtenerTablero(), tableroJuego.obtenerPiezaActual(),
            tableroJuego.obtenerSiguientePieza(), tableroJuego.obtenerSombraPieza(),
            tableroJuego.obtenerNivel(), juegoActivo, tableroJuego.lineasTotales, tableroJuego.combo
        )
    }

    fun iniciarJuego() {
        if (started) return
        started = true
        startSession()
    }

    private fun startSession() {
        loop?.cancel()
        estaPausado = false
        juegoActivo = true
        tableroJuego.reiniciar()
        if (!tableroJuego.generarNuevaPieza()) { finalizarJuego(); return }
        loop = viewModelScope.launch {
            var previous = SystemClock.elapsedRealtime()
            while (isActive && juegoActivo) {
                delay(16)
                val now = SystemClock.elapsedRealtime()
                if (!estaPausado) {
                    tableroJuego.avanzar((now - previous).coerceAtMost(50))
                    if (tableroJuego.obtenerPiezaActual() == null && !tableroJuego.generarNuevaPieza()) finalizarJuego()
                }
                previous = now
            }
        }
    }

    fun moverIzquierda() { if (juegoActivo && !estaPausado) tableroJuego.moverPiezaIzquierda() }
    fun moverDerecha() { if (juegoActivo && !estaPausado) tableroJuego.moverPiezaDerecha() }
    fun moverAbajo(): Boolean = juegoActivo && !estaPausado && tableroJuego.moverPiezaAbajo()
    fun rotar() { if (juegoActivo && !estaPausado) tableroJuego.rotarPieza() }
    fun bajar() {
        if (!juegoActivo || estaPausado) return
        tableroJuego.hardDrop()
        if (!tableroJuego.generarNuevaPieza()) finalizarJuego()
    }

    private fun finalizarJuego() {
        puntajeFinal = tableroJuego.obtenerPuntaje()
        nivelFinal = tableroJuego.obtenerNivel()
        detenerJuego()
        effects.trySend(EventoJuego.FinJuego(puntajeFinal))
    }

    fun guardarPuntaje(context: Context, nombre: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            PuntajeRepository.insertPuntaje(context.applicationContext, Puntaje(nombre, puntajeFinal, nivelFinal))
            onSaved()
        }
    }

    fun detenerJuego() {
        if (juegoActivo) profile.finish(tableroJuego).forEach { effects.trySend(EventoJuego.Recompensa(it)) }
        juegoActivo = false
        tableroJuego.desactivarJuego()
        loop?.cancel()
    }

    fun pausarJuego() { if (juegoActivo) estaPausado = !estaPausado }
    fun pausarEnSegundoPlano() { if (juegoActivo) estaPausado = true }
    fun reiniciarJuego() { detenerJuego(); startSession() }

    override fun onCleared() {
        detenerJuego()
        effects.close()
        super.onCleared()
    }
}
