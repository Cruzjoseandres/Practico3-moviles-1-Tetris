package com.example.practicaanimacion.repositories

import android.content.Context
import com.example.practicaanimacion.models.GameRules
import com.example.practicaanimacion.models.TableroJuego
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DailyMission(val key: String, val label: String, val target: Int, val xp: Int)
data class Achievement(val id: String, val name: String, val earned: Boolean)

/** Perfil separado de Room: conserva intactos Puntaje y sus migraciones. */
class PlayerProfileRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("player_profile_v1", Context.MODE_PRIVATE)
    private val data = try { JSONObject(preferences.getString("profile", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
    private val thresholds = listOf(0, 500, 1500, 3500, 7000, 12000)
    val xp: Int get() = data.optInt("xp")
    val rankIndex: Int get() = thresholds.indexOfLast { xp >= it }.coerceAtLeast(0)
    val rank: String get() = RANKS[rankIndex]
    val xpLevel: Int get() = xp / 250 + 1
    val theme: Int get() = data.optInt("theme").coerceIn(0, 3)
    val date: String get() = day().getString("date")

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
    private fun day(): JSONObject {
        val current = today()
        if (data.optJSONObject("daily")?.optString("date") != current) {
            data.put("daily", JSONObject().put("date", current).put("level", 1).put("claimed", JSONArray()))
        }
        return data.getJSONObject("daily")
    }
    private fun ids(): MutableSet<String> {
        val array = data.optJSONArray("achievements") ?: JSONArray()
        return (0 until array.length()).map { array.getString(it) }.toMutableSet()
    }
    fun missions(): List<DailyMission> {
        val seed = date.sumOf { it.code }
        return listOf(
            DailyMission("lines", "Eliminar líneas", 10 + seed % 3 * 5, 100),
            DailyMission("tetrises", "Completar Tetris", 1 + seed % 2, 120),
            if (seed % 2 == 1) DailyMission("level", "Alcanzar nivel", 3, 100)
            else DailyMission("combo", "Conseguir combo", 3, 100)
        )
    }
    fun missionProgress(mission: DailyMission): Int = day().optInt(mission.key).coerceAtMost(mission.target)
    fun missionClaimed(mission: DailyMission): Boolean = claimed().contains(mission.key)
    private fun claimed(): Set<String> {
        val array = day().optJSONArray("claimed") ?: JSONArray()
        return (0 until array.length()).map { array.getString(it) }.toSet()
    }
    fun achievements(): List<Achievement> {
        val unlocked = ids()
        return ACHIEVEMENTS.map { (id, name) -> Achievement(id, name, id in unlocked) }
    }
    fun themeUnlocked(index: Int): Boolean = index == 0 || rankIndex >= index || ids().size >= index * 3
    fun selectTheme(index: Int): Boolean {
        if (index !in 0..3 || !themeUnlocked(index)) return false
        data.put("theme", index); save(); return true
    }
    private fun increment(key: String, amount: Int) { data.put(key, data.optInt(key) + amount) }
    private fun maximum(key: String, value: Int) { data.put(key, maxOf(data.optInt(key), value)) }
    fun recordPiece(game: TableroJuego, lines: Int): List<String> {
        val daily = day()
        increment("lines", lines)
        increment("tetrises", if (lines == 4) 1 else 0)
        increment("backToBacks", if (game.backToBack) 1 else 0)
        maximum("bestCombo", game.mejorCombo)
        maximum("bestLevel", game.obtenerNivel())
        maximum("bestLines", game.lineasTotales)
        daily.put("lines", daily.optInt("lines") + lines)
        daily.put("tetrises", daily.optInt("tetrises") + if (lines == 4) 1 else 0)
        daily.put("level", maxOf(daily.optInt("level"), game.obtenerNivel()))
        daily.put("combo", maxOf(daily.optInt("combo"), game.mejorCombo))
        return rewards()
    }
    fun finish(game: TableroJuego): List<String> {
        increment("games", 1)
        val earned = GameRules.sessionXp(game.obtenerPuntaje(), game.lineasTotales, game.obtenerNivel(), game.mejorCombo, game.tetrises)
        increment("xp", earned)
        return listOf("Partida completada: +$earned XP") + rewards()
    }
    private fun rewards(): List<String> {
        val previousRank = preferences.getInt("rank", 0)
        val messages = mutableListOf<String>()
        val daily = day()
        val claimed = claimed().toMutableSet()
        for (mission in missions()) {
            if (daily.optInt(mission.key) >= mission.target && claimed.add(mission.key)) {
                increment("xp", mission.xp)
                messages.add("Misión completada: ${mission.label} · +${mission.xp} XP")
            }
        }
        daily.put("claimed", JSONArray(claimed.toList()))
        val conditions = listOf(
            data.optInt("tetrises") >= 1, data.optInt("bestCombo") >= 3,
            data.optInt("bestCombo") >= 5, data.optInt("bestLevel") >= 5,
            data.optInt("bestLevel") >= 10, data.optInt("bestLines") >= 40,
            data.optInt("lines") >= 100, data.optInt("games") >= 5,
            data.optInt("backToBacks") >= 1, xp >= 1500
        )
        val unlocked = ids()
        ACHIEVEMENTS.forEachIndexed { index, (id, name) ->
            if (conditions[index] && unlocked.add(id)) messages.add("Logro desbloqueado: $name")
        }
        data.put("achievements", JSONArray(unlocked.toList()))
        if (rankIndex > previousRank) messages.add("Nuevo rango: $rank")
        save()
        return messages
    }
    private fun save() { preferences.edit().putString("profile", data.toString()).putInt("rank", rankIndex).apply() }

    companion object {
        val RANKS = listOf("Bronce", "Plata", "Oro", "Platino", "Diamante", "Leyenda")
        val ACHIEVEMENTS = listOf(
            "tetris" to "Primer Tetris", "combo3" to "Combo x3", "combo5" to "Combo x5",
            "level5" to "Nivel 5", "level10" to "Nivel 10", "lines40" to "40 líneas en una partida",
            "lines100" to "100 líneas acumuladas", "games5" to "5 partidas jugadas",
            "b2b" to "Tetris consecutivos", "gold" to "Rango Oro"
        )
    }
}
