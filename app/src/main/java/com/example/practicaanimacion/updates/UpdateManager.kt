package com.example.practicaanimacion.updates

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.practicaanimacion.BuildConfig
import com.example.practicaanimacion.models.SemanticVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AvailableUpdate(val version: String, val notes: String, val apkUrl: String)
sealed interface DownloadState {
    data object None : DownloadState
    data object Running : DownloadState
    data class Ready(val file: File) : DownloadState
    data object Failed : DownloadState
}

class UpdateManager(context: Context) {
    private val context = context.applicationContext
    private val prefs = this.context.getSharedPreferences("apk_update", Context.MODE_PRIVATE)
    private val downloads = this.context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val pendingId: Long get() = prefs.getLong("id", -1)

    suspend fun check(): AvailableUpdate? = withContext(Dispatchers.IO) {
        val connection = URL(RELEASE_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 12000
            connection.readTimeout = 12000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "TetrisJACP/${BuildConfig.VERSION_NAME}")
            if (connection.responseCode == 404) return@withContext null
            check(connection.responseCode == 200) { "No se pudo consultar GitHub (${connection.responseCode})." }
            val release = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            if (release.optBoolean("prerelease") || release.optBoolean("draft")) return@withContext null
            val tag = release.getString("tag_name")
            val remote = SemanticVersion.parse(tag) ?: return@withContext null
            val local = SemanticVersion.parse(BuildConfig.VERSION_NAME) ?: return@withContext null
            if (remote <= local) return@withContext null
            val assets = release.getJSONArray("assets")
            for (index in 0 until assets.length()) {
                val asset = assets.getJSONObject(index)
                val address = asset.optString("browser_download_url")
                if (asset.optString("name").endsWith(".apk", ignoreCase = true) && trustedAsset(address)) {
                    return@withContext AvailableUpdate(tag, release.optString("body").take(8000), address)
                }
            }
            null
        } finally { connection.disconnect() }
    }

    suspend fun download(update: AvailableUpdate): Long = withContext(Dispatchers.IO) {
        require(trustedAsset(update.apkUrl))
        if (pendingId != -1L) {
            when (downloadState()) {
                is DownloadState.Ready, DownloadState.Running -> return@withContext pendingId
                else -> clear()
            }
        }
        val filename = "updates/tetris-${System.currentTimeMillis()}.apk"
        val request = DownloadManager.Request(Uri.parse(update.apkUrl))
            .setTitle("TetrisJACP ${update.version}")
            .setDescription("Descargando actualización")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, filename)
        val id = downloads.enqueue(request)
        prefs.edit().putLong("id", id).putString("file", filename).apply()
        id
    }

    suspend fun downloadState(): DownloadState = withContext(Dispatchers.IO) {
        if (pendingId == -1L) return@withContext DownloadState.None
        downloads.query(DownloadManager.Query().setFilterById(pendingId)).use { cursor ->
            if (!cursor.moveToFirst()) return@withContext DownloadState.Failed
            when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val filename = prefs.getString("file", null) ?: return@withContext DownloadState.Failed
                    val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), filename)
                    if (!file.isFile || file.length() == 0L) return@withContext DownloadState.Failed
                    val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                    val archivedVersion = SemanticVersion.parse(archive?.versionName.orEmpty())
                    val installedVersion = SemanticVersion.parse(BuildConfig.VERSION_NAME)
                    if (archive?.packageName == context.packageName && archivedVersion != null && installedVersion != null && archivedVersion <= installedVersion) {
                        // Después de instalar, descartar la descarga antigua sin volver a abrirla.
                        clear()
                        DownloadState.None
                    } else DownloadState.Ready(file)
                }
                DownloadManager.STATUS_FAILED -> DownloadState.Failed
                else -> DownloadState.Running
            }
        }
    }

    fun canInstall(): Boolean = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
    fun permissionIntent(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun installerIntent(file: File): Intent {
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            ?: error("No se pudo leer el APK descargado.")
        require(archive.packageName == context.packageName) { "El APK no corresponde a TetrisJACP." }
        val archiveVersion = SemanticVersion.parse(archive.versionName.orEmpty())
        val installedVersion = SemanticVersion.parse(BuildConfig.VERSION_NAME)
        require(archiveVersion != null && installedVersion != null && archiveVersion > installedVersion) { "El APK ya está instalado o es anterior." }
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    fun clear() { prefs.edit().clear().apply() }

    companion object {
        const val RELEASE_API = "https://api.github.com/repos/Cruzjoseandres/Practico3-moviles-1-Tetris/releases/latest"
        private fun trustedAsset(address: String): Boolean = address.startsWith("https://github.com/Cruzjoseandres/Practico3-moviles-1-Tetris/releases/download/")
    }
}
