package com.example.practicaanimacion.ui.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.practicaanimacion.databinding.ActivityMainBinding
import com.example.practicaanimacion.models.EventoJuego
import com.example.practicaanimacion.viewmodels.TetrisViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.practicaanimacion.repositories.PlayerProfileRepository

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val viewModel: TetrisViewModel by viewModels()
    private val rewardQueue = Channel<String>(Channel.UNLIMITED)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val theme = PlayerProfileRepository(this).theme
        binding.tableroTetris.theme = theme
        binding.vistaSiguientePieza.theme = theme

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupEventListeners()
        setupObservers()

        viewModel.iniciarJuego()
        lifecycleScope.launch {
            for (message in rewardQueue) {
                // El toast del sistema aparece también encima del diálogo de fin.
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                delay(3500)
            }
        }
    }

    private fun setupObservers() {

        viewModel.estadoJuego.observe(this) { estado ->
            binding.tableroTetris.actualizarEstado(estado)
            binding.vistaSiguientePieza.actualizarPieza(estado.siguientePieza)
            binding.txtlevel.text = "Nivel: ${estado.nivel}\nLíneas: ${estado.lineasTotales}\n${estado.lineasTotales % 10}/10"
        }


        viewModel.puntaje.observe(this) { puntaje ->
            binding.txtPuntaje.text = "Puntaje: $puntaje"

        }

        viewModel.nivel.observe(this) { nivel ->
            binding.txtlevel.contentDescription = "Nivel $nivel"

        }


        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.eventos.collect { evento ->
                when (evento) {
                    is EventoJuego.FinJuego -> mostrarDialogoFinJuego(evento.puntajeFinal)
                    is EventoJuego.Feedback -> binding.tableroTetris.mostrarFeedback(evento.textos)
                    is EventoJuego.Recompensa -> rewardQueue.trySend(evento.texto)
                }
            }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupEventListeners() {
        binding.btnRotar.setOnClickListener { viewModel.rotar() }
        binding.btnBajar.setOnClickListener { viewModel.bajar() }

        binding.btnPausa.setOnClickListener {
            viewModel.pausarJuego()
            if (viewModel.estaPausado) {
                binding.btnPausa.setImageResource(android.R.drawable.ic_media_play)
            } else {
                binding.btnPausa.setImageResource(android.R.drawable.ic_media_pause)
            }
        }

        binding.btnReiniciar.setOnClickListener {
            viewModel.reiniciarJuego()
            binding.btnPausa.setImageResource(android.R.drawable.ic_media_pause)
        }

        binding.tableroTetris.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                val mitad = binding.tableroTetris.width / 2
                if (event.x < mitad) viewModel.moverIzquierda()
                if (event.x >= mitad) viewModel.moverDerecha()
                true
            }
            else false
        }
    }

    override fun onBackPressed() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Salir")
            .setMessage("¿Estás seguro de que quieres salir del juego?")
            .setPositiveButton("Sí") { _, _ ->
                viewModel.detenerJuego()
                super.onBackPressed()
            }
            .setNegativeButton("No", null)
            .show()

    }


    private fun mostrarDialogoFinJuego(puntajeFinal: Int) {
        val nombreEditText = EditText(this)
        nombreEditText.hint = "Ingresa tu nombre"

        MaterialAlertDialogBuilder(this)
            .setTitle("Juego Terminado")
            .setMessage("Tu puntaje final es: $puntajeFinal")
            .setView(nombreEditText)
            .setPositiveButton("Guardar") { _, _ ->
                val nombre = nombreEditText.text.toString().ifEmpty { "Anónimo" }
                viewModel.guardarPuntaje(this, nombre)
                val intent = PuntajeList.newIntent(this)
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Cancelar", null)
            .setCancelable(false)
            .show()
    }

    override fun onPause() {
        super.onPause()
        viewModel.pausarEnSegundoPlano()
        binding.btnPausa.setImageResource(android.R.drawable.ic_media_play)
    }


    companion object {
        fun newIntent(context: Context): Intent {
            return Intent(context, MainActivity::class.java)
        }


    }
}
