package es.brisa

import android.Manifest.permission.*
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*

enum class Page {
    HOME,
    REVIEW,
    BIN,
    SETTINGS,
    LIST,
}

class MainActivity : ComponentActivity() {
    private val decisions by lazy { getSharedPreferences("history", 0) }
    private val prefs by lazy { getSharedPreferences("options", 0) }
    private val choices = mutableStateMapOf<String, Choice>()
    private var gallery by mutableStateOf<List<Media>>(emptyList())
    private var page by mutableStateOf(Page.HOME)
    private var queue by mutableStateOf<List<Media>>(emptyList())
    private var titleText by mutableStateOf("")
    private var index by mutableIntStateOf(0)
    private var loading by mutableStateOf(true)
    private var access by mutableStateOf(false)
    private var partial by mutableStateOf(false)
    private var failed by mutableStateOf(false)
    private var days by mutableIntStateOf(30)
    private var protect by mutableStateOf(true)
    private var excluded by mutableStateOf(emptySet<String>())
    private var job: Job? = null

    private val permissions = registerForActivityResult(RequestMultiplePermissions()) { refresh() }
    private val trash =
        registerForActivityResult(StartIntentSenderForResult()) {
            if (it.resultCode == RESULT_OK) {
                val sent = prefs.getStringSet("pending", emptySet()).orEmpty()
                val editor = decisions.edit()
                sent.forEach { key ->
                    choices.remove(key)
                    editor.remove(key)
                }
                editor.apply()
                page = Page.HOME
                toast("Lote enviado a la papelera de Android")
            } else toast("Cancelado. Se conserva la selección.")
            prefs.edit().remove("pending").apply()
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch(Dispatchers.IO) { UpdateAccess(applicationContext).removeLegacyAccess() }
        enableEdgeToEdge()
        days = prefs.getInt("days", 30)
        protect = prefs.getBoolean("protect", true)
        excluded = prefs.getStringSet("excluded", emptySet()).orEmpty().toSet()
        decisions.all.forEach { (key, value) -> choices[key] = Choice.valueOf(value.toString()) }
        setContent {
            BrisaTheme {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { App() }
                    // Delay the banner during gestures, playback and trash confirmation.
                    UpdateNotice(visible = !loading && (page == Page.HOME || page == Page.SETTINGS))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun request() {
        permissions.launch(
            when {
                Build.VERSION.SDK_INT >= 34 ->
                    arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
                Build.VERSION.SDK_INT >= 33 -> arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO)
                else -> arrayOf(READ_EXTERNAL_STORAGE)
            }
        )
    }

    private fun granted(permission: String) = checkSelfPermission(permission) == 0

    private fun accessTypes(): Pair<Boolean, Boolean> {
        val legacy = Build.VERSION.SDK_INT < 33 && granted(READ_EXTERNAL_STORAGE)
        val selected = Build.VERSION.SDK_INT >= 34 && granted(READ_MEDIA_VISUAL_USER_SELECTED)
        val photos = legacy || granted(READ_MEDIA_IMAGES)
        val videos = legacy || granted(READ_MEDIA_VIDEO)
        return (photos || selected) to (videos || selected)
    }

    private fun readGallery(): List<Media> {
        val (images, videos) = accessTypes()
        return scan(contentResolver, images, videos)
    }

    private fun refresh() {
        job?.cancel()
        val (images, videos) = accessTypes()
        access = images || videos
        partial =
            Build.VERSION.SDK_INT >= 33 &&
                !(granted(READ_MEDIA_IMAGES) && granted(READ_MEDIA_VIDEO))
        failed = false
        loading = access
        if (!access) {
            gallery = emptyList()
            page = Page.HOME
            return
        }
        job =
            lifecycleScope.launch {
                try {
                    val fresh = withContext(Dispatchers.IO) { readGallery() }
                    if (gallery != fresh && (page == Page.REVIEW || page == Page.LIST))
                        page = Page.HOME
                    gallery = fresh
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                } finally {
                    if (isActive) loading = false
                }
            }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun decide(item: Media, choice: Choice?) {
        val editor = decisions.edit()
        if (choice == null) {
            choices.remove(item.key)
            editor.remove(item.key)
        } else {
            choices[item.key] = choice
            editor.putString(item.key, choice.name)
        }
        editor.apply()
    }

    private fun send(batch: List<Media>) {
        if (batch.isEmpty() || loading) return
        loading = true
        job =
            lifecycleScope.launch {
                try {
                    val request =
                        withContext(Dispatchers.IO) {
                            val current = readGallery().associateBy { it.key }
                            require(
                                batch.all {
                                    current[it.key] == it &&
                                        it.folder !in excluded &&
                                        !(protect && it.favorite)
                                }
                            )
                            MediaStore.createTrashRequest(
                                contentResolver,
                                batch.map { Uri.parse(it.uri) },
                                true,
                            )
                        }
                    prefs.edit().putStringSet("pending", batch.map { it.key }.toSet()).apply()
                    trash.launch(IntentSenderRequest.Builder(request.intentSender).build())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast("No se pudo validar el lote. Revisa los permisos y la selección.")
                    refresh()
                }
            }
    }

    private fun start(label: String, data: List<Media>, list: Boolean = false) {
        titleText = label
        queue = data
        index = 0
        page = if (list) Page.LIST else Page.REVIEW
    }

    @Composable
    private fun App() {
        BackHandler(page != Page.HOME) { page = Page.HOME }
        val settings = {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName"),
                )
            )
        }
        when {
            loading -> Center { CircularProgressIndicator() }
            !access || failed -> Welcome(failed, { if (failed) refresh() else request() }, settings)
            page == Page.REVIEW ->
                Review(
                    queue,
                    index,
                    titleText,
                    { page = Page.HOME },
                    { page = Page.BIN },
                    { if (index > 0) decide(queue[--index], null) },
                    { item, choice ->
                        if (item == queue.getOrNull(index)) {
                            decide(item, choice)
                            index++
                        }
                    },
                    { queue.take(index).filter { choices[it.key] == Choice.MARK }.total() },
                )
            page == Page.SETTINGS ->
                Options(
                    gallery,
                    days,
                    protect,
                    excluded,
                    { page = Page.HOME },
                    {
                        days = it
                        prefs.edit().putInt("days", it).apply()
                    },
                    {
                        protect = it
                        prefs.edit().putBoolean("protect", it).apply()
                    },
                    {
                        excluded = it
                        prefs.edit().putStringSet("excluded", it).apply()
                    },
                    {
                        val editor = decisions.edit()
                        choices
                            .filterValues { it != Choice.MARK }
                            .keys
                            .forEach {
                                choices.remove(it)
                                editor.remove(it)
                            }
                        editor.apply()
                        toast("Historial restablecido")
                    },
                    settings,
                )
            page == Page.LIST ->
                Candidates(titleText, queue, { page = Page.HOME }) { start(titleText, it) }
            else -> {
                val marked = gallery.filter { choices[it.key] == Choice.MARK }
                if (page == Page.BIN) {
                    Bin(
                        marked,
                        marked.filter { it.folder !in excluded && !(protect && it.favorite) },
                        { page = Page.HOME },
                        { decide(it, null) },
                        {
                            val editor = decisions.edit()
                            marked.forEach {
                                choices.remove(it.key)
                                editor.remove(it.key)
                            }
                            editor.apply()
                        },
                        ::send,
                    )
                } else {
                    val ready = gallery.filter { it.eligible(choices[it.key], excluded, protect) }
                    Home(
                        gallery,
                        ready,
                        marked,
                        days,
                        partial,
                        ::request,
                        { page = Page.SETTINGS },
                        { page = Page.BIN },
                        ::start,
                    )
                }
            }
        }
    }
}
