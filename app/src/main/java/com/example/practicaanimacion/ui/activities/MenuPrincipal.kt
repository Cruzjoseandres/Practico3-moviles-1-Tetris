package com.example.practicaanimacion.ui.activities

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.practicaanimacion.BuildConfig
import com.example.practicaanimacion.databinding.ActivityMenuPrincipalBinding
import com.example.practicaanimacion.repositories.PlayerProfileRepository
import com.example.practicaanimacion.repositories.PuntajeRepository
import com.example.practicaanimacion.ui.components.showArcadeProfile
import com.example.practicaanimacion.ui.components.GameTheme
import com.example.practicaanimacion.updates.AvailableUpdate
import com.example.practicaanimacion.updates.DownloadState
import com.example.practicaanimacion.updates.UpdateManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MenuPrincipal : AppCompatActivity() {
    private lateinit var binding: ActivityMenuPrincipalBinding
    private lateinit var updates: UpdateManager
    private var checking = false
    private var handlingDownload = false
    private var installOffered = false
    private var receiverRegistered = false
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE &&
                intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) == updates.pendingId) {
                handleDownload()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMenuPrincipalBinding.inflate(layoutInflater)
        setContentView(binding.root)
        updates = UpdateManager(this)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.txtVersion.text = "Versión instalada: ${BuildConfig.VERSION_NAME}"
        binding.btnIniciarJuego.setOnClickListener { startActivity(MainActivity.newIntent(this)) }
        binding.btnScore.setOnClickListener { startActivity(PuntajeList.newIntent(this)) }
        binding.btnPerfil.setOnClickListener { showArcadeProfile(this) }
        binding.txtLogo.post {
            binding.txtLogo.paint.shader = LinearGradient(0f, 0f, binding.txtLogo.width.toFloat(), 0f,
                Color.parseColor("#D500F9"), Color.parseColor("#00E5FF"), Shader.TileMode.CLAMP)
            binding.txtLogo.invalidate()
        }
        binding.btnActualizar.setOnClickListener {
            installOffered = false
            if (updates.pendingId != -1L) handleDownload() else checkUpdates(manual = true)
        }
        checkUpdates(manual = false)
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(this, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
    }
    override fun onStop() {
        if (receiverRegistered) { unregisterReceiver(receiver); receiverRegistered = false }
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        showBadge()
        handleDownload()
    }

    private fun showBadge() {
        val profile = PlayerProfileRepository(this)
        binding.txtRango.text = "\u2605 ${profile.rank} \u00B7 Nivel XP ${profile.xpLevel} \u00B7 ${profile.xp} XP"
        binding.progresoXp.progress = profile.xp % 250
        lifecycleScope.launch {
            val record = PuntajeRepository.getPuntajes(this@MenuPrincipal).maxOfOrNull { it.puntaje } ?: 0
            binding.txtRecord.text = "R\u00E9cord: $record"
        }
    }

    private fun checkUpdates(manual: Boolean) {
        if (checking) return
        checking = true
        binding.btnActualizar.isEnabled = false
        lifecycleScope.launch {
            try {
                val update = updates.check()
                if (update != null) showUpdate(update)
                else if (manual) notify("Ya tienes la última versión disponible.")
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) { if (manual) notify("No se pudo buscar actualizaciones. Revisa tu conexión e inténtalo de nuevo.") }
            finally { checking = false; binding.btnActualizar.isEnabled = true }
        }
    }

    private fun showUpdate(update: AvailableUpdate) {
        MaterialAlertDialogBuilder(this).setTitle("Nueva versión: ${update.version}")
            .setMessage(update.notes.ifBlank { "Hay mejoras disponibles para TetrisJACP." })
            .setNegativeButton("Más tarde", null)
            .setPositiveButton("Actualizar ahora") { _, _ ->
                lifecycleScope.launch {
                    try {
                        updates.download(update)
                        installOffered = false
                        binding.btnActualizar.text = "Ver descarga / Instalar actualización"
                        notify("Descargando APK. Puedes seguir jugando.")
                        handleDownload()
                    } catch (error: CancellationException) { throw error }
                    catch (_: Exception) { notify("No se pudo iniciar la descarga. Inténtalo de nuevo.") }
                }
            }.show()
    }

    private fun handleDownload() {
        if (updates.pendingId == -1L || installOffered || handlingDownload) return
        handlingDownload = true
        lifecycleScope.launch {
            try {
                when (val state = updates.downloadState()) {
                    DownloadState.None -> Unit
                    DownloadState.Running -> binding.btnActualizar.text = "Descargando actualización…"
                    DownloadState.Failed -> {
                        updates.clear()
                        binding.btnActualizar.text = "Buscar actualizaciones"
                        notify("La descarga falló. Puedes volver a intentarlo.")
                    }
                    is DownloadState.Ready -> {
                        binding.btnActualizar.text = "Instalar actualización descargada"
                        if (!updates.canInstall()) {
                            installOffered = true
                            MaterialAlertDialogBuilder(this@MenuPrincipal).setTitle("Permitir instalación")
                                .setMessage("Autoriza a TetrisJACP a abrir el instalador. Android te pedirá confirmar la actualización.")
                                .setPositiveButton("Abrir ajustes") { _, _ ->
                                    installOffered = false
                                    startActivity(updates.permissionIntent())
                                }.setNegativeButton("Más tarde", null).show()
                        } else {
                            installOffered = true
                            startActivity(updates.installerIntent(state.file))
                        }
                    }
                }
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) { notify("No se pudo abrir el instalador. Busca una actualización de nuevo."); updates.clear() }
            finally { handlingDownload = false }
        }
    }

    private fun notify(message: String) = Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()

    override fun onBackPressed() {
        MaterialAlertDialogBuilder(this).setTitle("Salir").setMessage("¿Quieres salir del juego?")
            .setPositiveButton("Sí") { _, _ -> finishAffinity() }.setNegativeButton("No", null).show()
    }

    companion object {
        fun newIntent(context: Context): Intent = Intent(context, MenuPrincipal::class.java)
    }
}
