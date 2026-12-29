package es.brisa

import android.content.Context
import java.io.InputStream
import java.net.URL
import java.security.KeyStore
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

const val RELEASE_PAGE = "https://github.com/JuanMber/Brisa/releases/latest"
private const val LATEST = "https://api.github.com/repos/JuanMber/Brisa/releases/latest"
private const val DOWNLOADS = "https://raw.githubusercontent.com/JuanMber/Brisa/distribucion"

class UpdateAccess(context: Context) {
    private val prefs = context.getSharedPreferences("updates", 0)

    // Remove the optional 0.1.3 credential without ever decrypting it.
    fun removeLegacyAccess() {
        if (!prefs.contains("access") && !prefs.contains("deleteKey")) return
        prefs.edit().remove("access").putBoolean("deleteKey", true).apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore")
                .apply { load(null) }
                .deleteEntry("brisa-updates")
            prefs.edit().remove("deleteKey").apply()
        }
    }

    fun record(version: String?) {
        prefs
            .edit()
            .putString("available", version)
            .putLong("last", System.currentTimeMillis())
            .apply()
    }

    fun cached(installed: String): String? =
        prefs.getString("available", null)?.let { newerRelease(it, installed) }

    fun refresh(installed: String): String? {
        val elapsed = System.currentTimeMillis() - prefs.getLong("last", 0)
        if (shouldCheck(elapsed)) {
            try {
                record(UpdateSource.latest(installed))
            } catch (_: Exception) {
                // Keep the last known update and retry on the next foreground check.
            }
        }
        return cached(installed)
    }
}

object UpdateSource {
    private inline fun <T> read(url: String, block: (InputStream) -> T): T {
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", "Brisa-Personal-Android")
            when (connection.responseCode) {
                200 -> return connection.inputStream.use(block)
                403,
                429 ->
                    throw UpdateProblem(
                        "GitHub ha limitado las consultas. Inténtalo más tarde o usa el navegador."
                    )
                404 ->
                    throw UpdateProblem(
                        "La versión pública aún no está disponible. Prueba de nuevo más tarde."
                    )
                else -> throw UpdateProblem("No se pudo consultar GitHub. Prueba con el navegador.")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun latest(installed: String) =
        read(LATEST) { input ->
            val json = JSONObject(input.bufferedReader().readText())
            newerRelease(json.getString("tag_name"), installed)
        }

    internal inline fun download(version: String, block: (InputStream) -> Unit) {
        require(newerRelease("v$version", "0.0.0") == version)
        read("$DOWNLOADS/Brisa-Personal-$version.apk", block)
    }
}
