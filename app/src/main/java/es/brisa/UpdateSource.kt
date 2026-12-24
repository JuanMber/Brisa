package es.brisa

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.InputStream
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

const val RELEASE_PAGE = "https://github.com/JuanMber/Brisa/releases/latest"
private const val API = "https://api.github.com/repos/JuanMber/Brisa"
private const val ALIAS = "brisa-updates"

// The private key never leaves Android Keystore. Do not store plaintext in saved UI state.
class UpdateAccess(context: Context) {
    private val prefs = context.getSharedPreferences("updates", 0)
    val configured
        get() = prefs.contains("access")

    fun record(version: String?) {
        prefs
            .edit()
            .putString("available", version)
            .putLong("last", System.currentTimeMillis())
            .apply()
    }

    fun dailyCheck(installed: String): String? {
        if (!configured) return null
        val elapsed = System.currentTimeMillis() - prefs.getLong("last", 0)
        if (elapsed !in 0L until 86400000L) {
            prefs.edit().putLong("last", System.currentTimeMillis()).apply()
            try {
                val result = UpdateSource.latest(token(), installed)
                if (configured) record(result)
            } catch (_: Exception) {
                // A failed background check must not interrupt a review session.
            }
        }
        return prefs.getString("available", null)?.let { newerRelease(it, installed) }
    }

    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun clear() {
        prefs.edit().clear().apply()
        store().deleteEntry(ALIAS)
    }

    fun save(token: String) {
        val key =
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                                ALIAS,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build()
                    )
                }
                .generateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val data = cipher.iv + cipher.doFinal(token.toByteArray())
        prefs.edit().putString("access", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
    }

    fun token(): String {
        try {
            val data = Base64.decode(prefs.getString("access", null)!!, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                store().getKey(ALIAS, null) as SecretKey,
                GCMParameterSpec(128, data, 0, 12),
            )
            return String(cipher.doFinal(data, 12, data.size - 12), Charsets.UTF_8)
        } catch (_: Exception) {
            throw UpdateProblem("Desconecta GitHub y vuelve a configurar el acceso.")
        }
    }
}

object UpdateSource {
    private inline fun <T> read(
        path: String,
        token: String,
        raw: Boolean,
        block: (InputStream) -> T,
    ): T {
        val connection = URL(API + path).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.useCaches = false
            connection.setRequestProperty(
                "Accept",
                if (raw) "application/vnd.github.raw+json" else "application/vnd.github+json",
            )
            connection.setRequestProperty("Authorization", "Bearer $token")
            when (connection.responseCode) {
                200 -> return connection.inputStream.use(block)
                401,
                403,
                404 ->
                    throw UpdateProblem(
                        "Revisa el acceso de lectura a JuanMber/Brisa y la caducidad del token. También puedes usar el navegador."
                    )
                else ->
                    throw UpdateProblem("GitHub no está disponible. Vuelve a intentarlo más tarde.")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun latest(token: String, installed: String) =
        read("/releases/latest", token, false) { input ->
            val json = JSONObject(input.bufferedReader().readText())
            newerRelease(json.getString("tag_name"), installed)
        }

    internal inline fun download(token: String, version: String, block: (InputStream) -> Unit) {
        require(newerRelease("v$version", "0.0.0") == version)
        read("/contents/Brisa-Personal-$version.apk?ref=distribucion", token, true, block)
    }
}
