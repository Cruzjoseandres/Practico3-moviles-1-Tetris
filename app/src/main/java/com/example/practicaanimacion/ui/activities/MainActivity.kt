package com.example.practicaanimacion.ui.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.EditText
import android.widget.TextView
import android.widget.FrameLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.practicaanimacion.R
import com.example.practicaanimacion.audio.SoundEffects
import com.example.practicaanimacion.databinding.ActivityMainBinding
import com.example.practicaanimacion.models.EventoJuego
import com.example.practicaanimacion.repositories.PlayerProfileRepository
import com.example.practicaanimacion.viewmodels.TetrisViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var sounds: SoundEffects
    private val viewModel: TetrisViewModel by viewModels()
    private var lastLevel = 1
    private var touchX = 0f
    private var touchY = 0f
    private var lastDragY = 0f
    private var hasDragged = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        sounds = SoundEffects(this)
        val theme = PlayerProfileRepository(this).theme
        binding.tableroTetris.theme = theme
        binding.vistaSiguientePieza.theme = theme
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        refreshSoundIcon()
        setupListeners()
        setupObservers()
        viewModel.iniciarJuego()
    }

    private fun setupObservers() {
        viewModel.estadoJuego.observe(this) { state ->
            binding.tableroTetris.actualizarEstado(state)
            binding.vistaSiguientePieza.actualizarPieza(state.siguientePieza)
            binding.txtlevel.text = "${state.nivel} · ${state.lineasTotales}"
            binding.txtLineProgress.text = "${state.lineasTotales % 10}/10"
            if (state.nivel > lastLevel) sounds.levelUp()
            lastLevel = state.nivel
        }
        viewModel.puntaje.observe(this) { binding.txtPuntaje.text = it.toString() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.eventos.collect { event ->
                    when (event) {
                        is EventoJuego.PiezaFijada -> {
                            when {
                                event.lineas >= 4 -> sounds.tetris()
                                event.lineas > 0 -> sounds.lineClear(event.lineas, event.combo)
                                else -> sounds.drop()
                            }
                        }
                        is EventoJuego.FinJuego -> { sounds.gameOver(); showGameOver(event.puntajeFinal) }
                        is EventoJuego.Feedback -> binding.tableroTetris.mostrarFeedback(event.textos)
                        is EventoJuego.Recompensa -> { sounds.achievement(); showReward(event.texto) }
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        binding.btnHome.setOnClickListener { confirmLeave() }
        binding.btnSound.setOnClickListener { sounds.toggle(); refreshSoundIcon() }
        binding.btnPausa.setOnClickListener {
            viewModel.pausarJuego()
            if (viewModel.estaPausado) showPauseDialog()
            else binding.btnPausa.setImageResource(R.drawable.ic_pause_arcade)
        }
        binding.btnReiniciar.setOnClickListener {
            MaterialAlertDialogBuilder(this).setTitle("Reiniciar partida")
                .setMessage("¿Empezar una partida nueva?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Reiniciar") { _, _ -> restart() }.show()
        }
        binding.btnRotar.setOnClickListener { viewModel.rotar(); sounds.rotate() }
        binding.btnBajar.setOnClickListener { viewModel.bajar(); sounds.drop() }
        binding.tableroTouchZone.setOnTouchListener { view, event ->
            val density = resources.displayMetrics.density
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchX = event.x
                    touchY = event.y
                    lastDragY = event.y
                    hasDragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.y - touchY > 12 * density) {
                        hasDragged = true
                        val dragStep = 22 * density
                        while (event.y - lastDragY >= dragStep) {
                            if (viewModel.moverAbajo()) sounds.move()
                            lastDragY += dragStep
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!hasDragged &&
                        kotlin.math.abs(event.x - touchX) < 25 * density &&
                        kotlin.math.abs(event.y - touchY) < 15 * density
                    ) {
                        if (event.x < view.width / 2f) {
                            viewModel.moverIzquierda(); sounds.move()
                        } else {
                            viewModel.moverDerecha(); sounds.move()
                        }
                        view.performClick()
                    }
                    hasDragged = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> { hasDragged = false; true }
                else -> false
            }
        }
    }

    private fun restart() {
        viewModel.reiniciarJuego()
        lastLevel = 1
        binding.btnPausa.setImageResource(R.drawable.ic_pause_arcade)
    }

    private fun refreshSoundIcon() {
        binding.btnSound.setImageResource(if (sounds.enabled) R.drawable.ic_sound_on else R.drawable.ic_sound_off)
        binding.btnSound.contentDescription = if (sounds.enabled) "Silenciar sonido" else "Activar sonido"
        binding.btnSound.alpha = if (sounds.enabled) 1f else .5f
    }

    private fun showPauseDialog() {
        binding.btnPausa.setImageResource(android.R.drawable.ic_media_play)
        MaterialAlertDialogBuilder(this).setTitle("Pausa")
            .setMessage("La arcade te espera.")
            .setPositiveButton("Continuar") { _, _ -> viewModel.pausarJuego(); binding.btnPausa.setImageResource(R.drawable.ic_pause_arcade) }
            .setNeutralButton("Reiniciar") { _, _ -> restart() }
            .setNegativeButton("Menú") { _, _ -> viewModel.detenerJuego(); finish() }
            .setOnCancelListener { viewModel.pausarJuego(); binding.btnPausa.setImageResource(R.drawable.ic_pause_arcade) }
            .show()
    }

    private fun showReward(message: String) {
        val banner = TextView(this).apply {
            text = "✦  $message"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(16, 10, 16, 10)
            setBackgroundResource(R.drawable.bg_hud_card)
            elevation = 12 * resources.displayMetrics.density
        }
        binding.root.addView(banner, ConstraintLayout.LayoutParams(-1, -2).apply {
            topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            topMargin = (160 * resources.displayMetrics.density).toInt()
            marginStart = (24 * resources.displayMetrics.density).toInt()
            marginEnd = (24 * resources.displayMetrics.density).toInt()
        })
        banner.alpha = 0f
        banner.animate().alpha(1f).setDuration(180).start()
        lifecycleScope.launch {
            delay(2800)
            banner.animate().alpha(0f).setDuration(180).withEndAction { binding.root.removeView(banner) }.start()
        }
    }

    private fun showGameOver(score: Int) {
        val name = EditText(this).apply {
            hint = "Tu nombre"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(22, 8, 22, 8)
        }
        val dialog = MaterialAlertDialogBuilder(this).setTitle("GAME OVER")
            .setMessage("Puntaje final: $score\n¡Guarda tu marca en el Top 10!")
            .setView(name)
            .setCancelable(false)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Menú") { _, _ -> finish() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                viewModel.guardarPuntaje(this, name.text.toString().ifBlank { "Anónimo" }) {
                    startActivity(PuntajeList.newIntent(this)); finish()
                }
            }
        }
        dialog.show()
    }

    private fun confirmLeave() {
        MaterialAlertDialogBuilder(this).setTitle("Volver al menú")
            .setMessage("¿Salir de la partida?")
            .setNegativeButton("Continuar", null)
            .setPositiveButton("Salir") { _, _ -> viewModel.detenerJuego(); finish() }.show()
    }
    override fun onBackPressed() = confirmLeave()
    override fun onPause() {
        super.onPause()
        viewModel.pausarEnSegundoPlano()
        binding.btnPausa.setImageResource(android.R.drawable.ic_media_play)
    }
    override fun onDestroy() { sounds.close(); super.onDestroy() }
    companion object { fun newIntent(context: Context) = Intent(context, MainActivity::class.java) }
}
