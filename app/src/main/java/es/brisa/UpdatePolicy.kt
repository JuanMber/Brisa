package es.brisa

import java.io.InputStream
import java.io.OutputStream

class UpdateProblem(message: String) : Exception(message)

data class InstalledApk(
    val id: String,
    val code: Long,
    val name: String,
    val certificates: Set<String>,
)

fun validateUpdate(current: InstalledApk, candidate: InstalledApk, expected: String? = null) {
    if (candidate.id != current.id)
        throw UpdateProblem("El APK no corresponde a esta instalación de Brisa.")
    if (candidate.certificates.isEmpty() || candidate.certificates != current.certificates)
        throw UpdateProblem("La firma no coincide. Conserva tu instalación actual.")
    if (candidate.code <= current.code)
        throw UpdateProblem("Ya tienes esta versión o una más reciente.")
    if (expected != null && candidate.name != expected)
        throw UpdateProblem("El APK no coincide con la versión publicada.")
}

fun newerRelease(tag: String, installed: String): String? {
    fun parts(value: String): List<Int> {
        if (!Regex("""[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}""").matches(value))
            throw UpdateProblem("GitHub devolvió una versión no reconocida.")
        return value.split('.').map { it.toInt() }
    }
    val version = tag.removePrefix("v")
    val old = parts(installed)
    val next = parts(version)
    for (index in next.indices) {
        if (next[index] != old[index]) return if (next[index] > old[index]) version else null
    }
    return null
}

const val MAX_APK = 128L * 1024 * 1024

fun copyApk(input: InputStream, output: OutputStream, progress: (Long) -> Unit) {
    val buffer = ByteArray(65536)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > MAX_APK) throw UpdateProblem("El archivo supera el límite de 128 MB.")
        output.write(buffer, 0, n)
        progress(total)
    }
    if (total == 0L) throw UpdateProblem("El archivo está vacío.")
}

// Limit rapid resume events while allowing a fresh check when returning to the app.
const val CHECK_INTERVAL_MS = 5 * 60_000L

fun shouldCheck(elapsedMs: Long): Boolean = elapsedMs !in 0L until 60_000L
