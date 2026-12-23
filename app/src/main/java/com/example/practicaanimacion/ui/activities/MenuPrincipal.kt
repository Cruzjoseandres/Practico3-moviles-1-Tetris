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
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.practicaanimacion.BuildConfig
import com.example.practicaanimacion.databinding.ActivityMenuPrincipalBinding
import com.example.practicaanimacion.repositories.PlayerProfileRepository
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
        binding.btnPerfil.setOnClickListener { showProfile() }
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
        binding.txtRango.text = "${profile.rank} · Nivel XP ${profile.xpLevel}\n${profile.xp} XP"
        binding.progresoXp.progress = profile.xp % 250
    }

    private fun showProfile() {
        val profile = PlayerProfileRepository(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (20 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        fun text(value: String) { content.addView(TextView(this).apply { text = value; setPadding(0, 8, 0, 8) }) }
        text("${profile.rank} · ${profile.xp} XP\nLogros")
        profile.achievements().forEach { text("${if (it.earned) "✓" else "○"} ${it.name}") }
        text("Misiones diarias · ${profile.date}")
        profile.missions().forEach { mission ->
            text("${if (profile.missionClaimed(mission)) "✓" else "○"} ${mission.label}: ${profile.missionProgress(mission)}/${mission.target} · ${mission.xp} XP")
        }
        text("Temas")
        val themeButtons = mutableListOf<Button>()
        GameTheme.names.forEachIndexed { index, name ->
            val button = Button(this).apply {
                isEnabled = profile.themeUnlocked(index)
                text = if (isEnabled) "${if (profile.theme == index) "✓ " else ""}$name" else "$name · ${PlayerProfileRepository.RANKS[index]} o ${index * 3} logros"
                setOnClickListener {
                    profile.selectTheme(index)
                    themeButtons.forEachIndexed { themeIndex, themeButton ->
                        if (themeButton.isEnabled) themeButton.text = "${if (themeIndex == index) "✓ " else ""}${GameTheme.names[themeIndex]}"
                    }
                    Snackbar.make(binding.root, "Tema seleccionado: $name", Snackbar.LENGTH_SHORT).show()
                }
            }
            themeButtons.add(button)
            content.addView(button)
        }
        MaterialAlertDialogBuilder(this).setTitle("Perfil / Logros / Misiones / Temas")
            .setView(ScrollView(this).apply { addView(content) }).setPositiveButton("Cerrar", null).show()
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
