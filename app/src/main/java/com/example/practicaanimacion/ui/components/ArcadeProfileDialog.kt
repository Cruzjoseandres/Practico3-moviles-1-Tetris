package com.example.practicaanimacion.ui.components

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.example.practicaanimacion.R
import com.example.practicaanimacion.repositories.PlayerProfileRepository

fun showArcadeProfile(activity: AppCompatActivity) {
    val profile = PlayerProfileRepository(activity)
    val root = activity.layoutInflater.inflate(R.layout.dialog_perfil, null)
    val content = root.findViewById<LinearLayout>(R.id.perfilContenido)
    root.findViewById<TextView>(R.id.perfilSubtitulo).text =
        "${profile.rank} · Nivel XP ${profile.xpLevel} · ${profile.xp} XP"
    val dialog = AlertDialog.Builder(activity).setView(root).create()
    root.findViewById<TextView>(R.id.cerrarPerfil).setOnClickListener { dialog.dismiss() }
    fun text(value: String, color: Int = R.color.text_primary, size: Float = 13f) =
        TextView(activity).apply {
            this.text = value
            setTextColor(ContextCompat.getColor(activity, color))
            textSize = size
            setPadding(8, 8, 8, 8)
        }
    fun title(value: String) { content.addView(text(value, R.color.neon_cyan, 16f)) }
    title("Misiones diarias · ${profile.date}")
    profile.missions().forEach { mission ->
        val done = profile.missionClaimed(mission)
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 8, 10, 8)
            setBackgroundResource(R.drawable.bg_hud_card)
        }
        card.addView(text("${if (done) "✓ " else ""}${mission.label}   ${profile.missionProgress(mission)}/${mission.target} · +${mission.xp} XP",
            if (done) R.color.emerald else R.color.text_primary))
        card.addView(ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = mission.target
            progress = profile.missionProgress(mission)
            progressDrawable = ContextCompat.getDrawable(activity, R.drawable.progress_xp_neon)
            layoutParams = LinearLayout.LayoutParams(-1, (6 * activity.resources.displayMetrics.density).toInt())
        })
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }
    title("Temas del tablero")
    val grid = GridLayout(activity).apply { columnCount = 2 }
    GameTheme.names.forEachIndexed { index, name ->
        val unlocked = profile.themeUnlocked(index)
        val active = profile.theme == index
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#14182A"))
                cornerRadius = 12 * activity.resources.displayMetrics.density
                setStroke((activity.resources.displayMetrics.density * if (active) 2 else 1).toInt(),
                    Color.parseColor(if (active) "#00E5FF" else "#334155"))
            }
        }
        card.addView(text(name, R.color.text_primary, 12f))
        val dots = LinearLayout(activity)
        val swatchSize = (18 * activity.resources.displayMetrics.density).toInt()
        GameTheme.swatches(index).take(5).forEach { color ->
            dots.addView(View(activity).apply {
                background = GradientDrawable().apply { setColor(color); shape = GradientDrawable.OVAL }
            }, LinearLayout.LayoutParams(swatchSize, swatchSize).apply { marginEnd = 4 })
        }
        card.addView(dots)
        card.addView(text(if (active) "ACTIVO" else if (unlocked) "USAR" else "🔒 Rango ${PlayerProfileRepository.RANKS[index]} o ${index * 3} logros",
            if (active) R.color.neon_cyan else R.color.text_secondary, 10f))
        if (unlocked) card.setOnClickListener {
            profile.selectTheme(index)
            dialog.dismiss()
            showArcadeProfile(activity)
        }
        grid.addView(card, GridLayout.LayoutParams().apply {
            width = 0
            columnSpec = GridLayout.spec(index % 2, 1f)
            setMargins(3, 3, 3, 3)
        })
    }
    content.addView(grid, LinearLayout.LayoutParams(-1, -2))
    title("Logros · ${profile.achievements().count { it.earned }}/${profile.achievements().size}")
    profile.achievements().forEach {
        content.addView(text("${if (it.earned) "✓" else "·"}  ${it.name}",
            if (it.earned) R.color.neon_cyan else R.color.text_secondary))
    }
    dialog.show()
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialog.window?.setLayout((activity.resources.displayMetrics.widthPixels * .92f).toInt(),
        (activity.resources.displayMetrics.heightPixels * .83f).toInt())
}
