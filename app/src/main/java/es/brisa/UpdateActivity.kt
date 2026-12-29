package es.brisa

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.*

private const val INSTALL_VERSION = "es.brisa.INSTALL_VERSION"

@Composable
fun UpdateNotice(visible: Boolean) {
    val context = LocalContext.current
    if (context.packageName != "es.brisa.personal") return
    val owner = LocalLifecycleOwner.current
    var offered by remember { mutableStateOf<String?>(null) }
    var postponed by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(owner) {
        val access = UpdateAccess(context)
        val installed = context.installedVersion().name
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            offered = access.cached(installed)
            while (isActive) {
                offered = withContext(Dispatchers.IO) { access.refresh(installed) }
                delay(CHECK_INTERVAL_MS)
            }
        }
    }
    val version = offered ?: return
    if (!visible || postponed == version) return
    Card(
        wide.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        shape = round,
        colors = CardDefaults.cardColors(containerColor = pine, contentColor = mist),
    ) {
        Column(Modifier.padding(16.dp), vertical) {
            Text("Hay una nueva versión de Brisa · $version", fontWeight = Bold)
            Row(wide, horizontal, androidx.compose.ui.Alignment.CenterVertically) {
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(context, UpdateActivity::class.java)
                                .putExtra(INSTALL_VERSION, version)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors =
                        ButtonDefaults.buttonColors(containerColor = lime, contentColor = pine),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Text("Instalar actualización", fontWeight = Bold)
                }
                TextButton({ postponed = version }) { Text("Más tarde", color = mist) }
            }
        }
    }
}

@Composable
fun UpdatesButton() {
    val context = LocalContext.current
    if (context.packageName == "es.brisa.personal") {
        TextButton({ context.startActivity(Intent(context, UpdateActivity::class.java)) }) {
            Text("Actualizaciones")
        }
    }
}

@Suppress("DEPRECATION")
private fun PackageInfo.identity() =
    InstalledApk(
        packageName,
        longVersionCode,
        versionName.orEmpty(),
        signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty(),
    )

@Suppress("DEPRECATION")
fun Context.installedVersion() =
    packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES).identity()

class UpdateActivity : ComponentActivity() {
    private val current by lazy { installedVersion() }
    private val access by lazy { UpdateAccess(applicationContext) }
    private val apk by lazy { File(cacheDir, "updates/brisa.apk") }
    private var busy by mutableStateOf(false)
    private var status by mutableStateOf("")
    private var latest by mutableStateOf<String?>(null)
    private var ready by mutableStateOf<String?>(null)

    private val permission =
        registerForActivityResult(StartActivityForResult()) {
            if (packageManager.canRequestPackageInstalls()) install()
            else
                status =
                    "Android necesita permiso para instalar desde Brisa. Puedes volver a intentarlo."
        }
    private val picker =
        registerForActivityResult(OpenDocument()) { uri ->
            if (uri != null && uri.scheme == "content")
                task("Comprobando archivo…") {
                    val name =
                        withContext(Dispatchers.IO) {
                            val input =
                                contentResolver.openInputStream(uri)
                                    ?: throw UpdateProblem("No se pudo leer el archivo.")
                            input.use { stage(it, null) }
                        }
                    ready = name
                    status = "Archivo verificado. Android te pedirá confirmación."
                }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BrisaTheme { Screen() } }
        val selected = intent.getStringExtra(INSTALL_VERSION)
        if (savedInstanceState == null && selected != null) {
            latest = selected
            download(selected)
        } else if (apk.isFile)
            task("Comprobando descarga…") {
                ready =
                    withContext(Dispatchers.IO) {
                        try {
                            verify(apk, null)
                        } catch (_: Exception) {
                            apk.delete()
                            null
                        }
                    }
                status = if (ready != null) "Archivo verificado." else ""
            }
        else checkRelease()
    }

    private fun task(label: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = label
        lifecycleScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateProblem) {
                status = e.message.orEmpty()
            } catch (_: Exception) {
                status =
                    "No se pudo completar la operación. Revisa la conexión y el espacio disponible."
            } finally {
                busy = false
            }
        }
    }

    private fun checkRelease() =
        task("Consultando GitHub…") {
            latest = null
            latest =
                withContext(Dispatchers.IO) {
                    UpdateSource.latest(current.name).also { access.record(it) }
                }
            status =
                if (latest == null) "Ya tienes la última versión."
                else "Disponible · Brisa Personal $latest"
        }

    private fun download(version: String) =
        task("Preparando Brisa $version…") {
            withContext(Dispatchers.IO) {
                val cached = apk.isFile && runCatching { verify(apk, version) }.isSuccess
                if (!cached) UpdateSource.download(version) { stage(it, version) }
            }
            ready = version
            status = "Descarga verificada. Pulsa Instalar para continuar."
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                openInstaller(version)
            }
        }

    private fun verify(file: File, expected: String?): String {
        val candidate =
            packageManager
                .getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                ?.identity()
                ?: throw UpdateProblem("Elige un APK de Brisa Personal válido, sin comprimir.")
        validateUpdate(current, candidate, expected)
        return candidate.name
    }

    private suspend fun stage(input: InputStream, expected: String?): String {
        val job = currentCoroutineContext()
        val tmp = File.createTempFile("update-", ".apk", cacheDir)
        try {
            var mb = 0L
            tmp.outputStream().use { out ->
                copyApk(input, out) { bytes ->
                    job.ensureActive()
                    if (bytes / 1048576 > mb) {
                        mb = bytes / 1048576
                        val label = "Recibidos $mb MB…"
                        runOnUiThread { status = label }
                    }
                }
            }
            val name = verify(tmp, expected)
            job.ensureActive()
            apk.parentFile!!.mkdirs()
            if (!tmp.renameTo(apk)) throw UpdateProblem("No se pudo guardar la descarga.")
            return name
        } finally {
            tmp.delete()
        }
    }

    private fun install(): Unit =
        task("Verificando la firma…") {
            val version = withContext(Dispatchers.IO) { verify(apk, ready) }
            openInstaller(version)
        }

    private fun openInstaller(version: String) {
        if (!packageManager.canRequestPackageInstalls()) {
            status = "Permite instalar desde Brisa y vuelve aquí."
            permission.launch(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                )
            )
        } else {
            val uri = FileProvider.getUriForFile(this, "$packageName.updates", apk)
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
            status =
                "Confirma la actualización a $version en Android. Si la cancelas, puedes reintentarlo."
        }
    }

    private fun browse(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            status = "No se pudo abrir el navegador."
        }
    }

    @Composable
    private fun Screen() {
        Column(Modifier.fillMaxSize()) {
            Header("Actualizaciones", { finish() })
            Column(wide.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), vertical) {
                Card(
                    wide,
                    shape = round,
                    colors = CardDefaults.cardColors(containerColor = pine, contentColor = mist),
                ) {
                    Column(Modifier.padding(20.dp), vertical) {
                        Text("Brisa Personal · ${current.name}", fontWeight = Bold)
                        if (status.isNotEmpty()) Text(status)
                        if (busy) LinearProgressIndicator(modifier = wide, color = lime)
                        else if (ready != null) Action("Instalar $ready", ::install, bright = true)
                        else if (latest != null)
                            Action(
                                "Instalar actualización",
                                { latest?.let { download(it) } },
                                bright = true,
                            )
                        else Action("Buscar actualizaciones", { checkRelease() }, bright = true)
                    }
                }
                if (ready != null) {
                    TextButton(
                        {
                            apk.delete()
                            ready = null
                            status = ""
                        },
                        enabled = !busy,
                    ) {
                        Text("Descartar descarga")
                    }
                } else {
                    Text(
                        "Brisa busca actualizaciones al abrir la app y cada cinco minutos mientras la usas. Tus fotos y vídeos se quedan en el móvil.",
                        color = mute,
                    )
                    Heading("Con el navegador")
                    Text(
                        "Si falla la descarga, abre la última versión en GitHub. Descarga el APK y selecciónalo aquí para verificarlo.",
                        color = mute,
                    )
                    OutlinedButton({ browse(RELEASE_PAGE) }, wide, enabled = !busy) {
                        Text("Abrir última versión")
                    }
                    OutlinedButton({ picker.launch(arrayOf("*/*")) }, wide, enabled = !busy) {
                        Text("Seleccionar APK descargado")
                    }
                }
                Text(
                    "Brisa comprueba la firma y la versión. Android siempre te pedirá permiso para instalar.",
                    color = mute,
                )
            }
        }
    }
}
