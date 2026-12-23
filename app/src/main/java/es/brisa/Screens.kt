package es.brisa

import android.net.Uri
import android.util.Size
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.*

val pine = Color(0xff123D39)
val lime = Color(0xffC8F585)
val mist = Color(0xffF3F6F1)
val peach = Color(0xffFFDCCC)
val mute = Color(0xff526860)
val round = RoundedCornerShape(24.dp)
val wide = Modifier.fillMaxWidth()
val horizontal = Arrangement.spacedBy(10.dp)
val vertical = Arrangement.spacedBy(12.dp)

@Composable
fun BrisaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme =
            lightColorScheme(
                primary = pine,
                secondary = mute,
                background = mist,
                onBackground = pine,
            )
    ) {
        Surface(Modifier.fillMaxSize(), color = mist, contentColor = pine) {
            Box(Modifier.safeDrawingPadding().padding(horizontal = 18.dp)) { content() }
        }
    }
}

@Composable
fun Center(body: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
        body,
    )
}

@Composable
fun Welcome(error: Boolean, request: () -> Unit, settings: () -> Unit) = Center {
    Image(painterResource(R.drawable.brisa), null, Modifier.size(88.dp).clip(round))
    Text(
        if (error) "No se pudo leer la galería" else "Tu galería, más ligera",
        fontSize = 26.sp,
        fontWeight = Bold,
    )
    Text(
        "Brisa necesita acceso a tus fotos y vídeos para revisarlos contigo. Todo se procesa en este móvil.",
        color = mute,
    )
    Text("Nada se mueve a la papelera hasta que confirmes el lote en Android.", color = mute)
    Action(if (error) "Reintentar" else "Dar acceso", request)
    TextButton(settings) { Text("Abrir permisos en Ajustes") }
}

@Composable
fun Action(label: String, click: () -> Unit, enabled: Boolean = true, bright: Boolean = false) {
    Button(
        click,
        wide.heightIn(min = 54.dp),
        enabled,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (bright) lime else pine,
                contentColor = if (bright) pine else Color.White,
            ),
    ) {
        Text(label, fontSize = 16.sp, fontWeight = Bold)
    }
}

@Composable
fun Header(label: String, back: () -> Unit, end: @Composable () -> Unit = {}) {
    Row(wide.heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        Text(label, Modifier.weight(1f), fontWeight = Bold, fontSize = 20.sp, maxLines = 2)
        end()
    }
}

@Composable
fun Heading(text: String) {
    Text(text, Modifier.padding(top = 10.dp), fontSize = 20.sp, fontWeight = Bold)
}

@Composable
fun Tile(icon: ImageVector, tint: Color, label: String, data: List<Media>, click: () -> Unit) {
    Row(
        wide
            .clip(round)
            .background(Color.White)
            .clickable(enabled = data.isNotEmpty(), onClick = click)
            .padding(14.dp),
        horizontal,
        Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(46.dp).background(tint, CircleShape).padding(11.dp),
            tint = pine,
        )
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = Bold)
            Text("${data.size} pendientes", color = mute, fontSize = 13.sp)
        }
        Text(data.total(), fontWeight = Bold, fontSize = 14.sp)
    }
}

@Composable
fun Home(
    all: List<Media>,
    ready: List<Media>,
    marked: List<Media>,
    days: Int,
    partial: Boolean,
    request: () -> Unit,
    settings: () -> Unit,
    bin: () -> Unit,
    start: (String, List<Media>, Boolean) -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val captures = remember(ready, days) { ready.filter { it.capture(days, now) } }
    val videos = remember(ready) { ready.filter { it.bigVideo }.sortedByDescending { it.bytes } }
    val downloads = remember(ready) { ready.filter { it.download } }
    val folders =
        remember(all) {
            all.groupBy { it.folder }.entries.sortedByDescending { it.value.sumOf(Media::bytes) }
        }
    val pending = remember(ready) { ready.groupBy { it.folder } }
    var months by remember { mutableStateOf(false) }
    Column {
        Row(wide.height(68.dp), horizontal, Alignment.CenterVertically) {
            Image(painterResource(R.drawable.brisa), null, Modifier.size(38.dp).clip(CircleShape))
            Text("Brisa", Modifier.weight(1f), fontWeight = Bold, fontSize = 27.sp)
            IconButton(settings) { Icon(Icons.Default.Settings, "Ajustes") }
        }
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = vertical,
            contentPadding = PaddingValues(bottom = 18.dp),
        ) {
            if (partial)
                item {
                    TextButton(request) { Text("Acceso limitado  ·  Seleccionar más archivos") }
                }
            item {
                Box(wide.clip(round).background(pine)) {
                    Canvas(Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        drawCircle(Color(0xffFFB995), w * .055f, Offset(w * .83f, h * .23f))
                        repeat(6) { i ->
                            val y = h * (.39f + i * .042f)
                            drawPath(
                                Path().apply {
                                    moveTo(w * .57f, y)
                                    cubicTo(
                                        w * .76f,
                                        y - h * .26f,
                                        w * .82f,
                                        y + h * .09f,
                                        w * 1.07f,
                                        y - h * .22f,
                                    )
                                },
                                lime.copy(alpha = .65f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
                            )
                        }
                    }
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            "GALERÍA LOCAL",
                            color = lime,
                            letterSpacing = 2.sp,
                            fontSize = 12.sp,
                            fontWeight = Bold,
                        )
                        Text(all.total(), color = Color.White, fontSize = 36.sp, fontWeight = Bold)
                        Text(
                            "${all.size} archivos · ${ready.size} por revisar",
                            color = Color.White,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(9.dp))
                        Action(
                            if (ready.isEmpty()) "Sin pendientes" else "Sesión rápida   →",
                            { start("Sesión rápida", ready.take(200), false) },
                            ready.isNotEmpty(),
                            true,
                        )
                    }
                }
            }
            item {
                Row(wide.horizontalScroll(rememberScrollState()), horizontal) {
                    OutlinedButton({ months = true }, enabled = ready.isNotEmpty()) {
                        Text("Por mes")
                    }
                    OutlinedButton(
                        {
                            start(
                                "Por tamaño",
                                ready.sortedByDescending { it.bytes }.take(200),
                                false,
                            )
                        },
                        enabled = ready.isNotEmpty(),
                    ) {
                        Text("Más pesados")
                    }
                    OutlinedButton(
                        { start("Al azar", ready.shuffled().take(200), false) },
                        enabled = ready.isNotEmpty(),
                    ) {
                        Text("Al azar")
                    }
                }
                Heading("Para revisar")
            }
            item {
                Tile(Icons.Default.DateRange, peach, "Capturas +$days días", captures) {
                    start("Capturas", captures, true)
                }
            }
            item {
                Tile(Icons.Default.PlayArrow, Color(0xffDCD9FA), "Vídeos ≥ 100 MB", videos) {
                    start("Vídeos grandes", videos, true)
                }
            }
            item {
                Tile(Icons.Default.Email, lime, "Chats y descargas", downloads) {
                    start("Chats y descargas", downloads, true)
                }
            }
            item { Heading("Carpetas") }
            items(folders) { (path, files) ->
                val data = pending[path].orEmpty()
                Row(
                    wide
                        .clickable(enabled = data.isNotEmpty()) {
                            start(path.substringAfterLast('/'), data, true)
                        }
                        .padding(vertical = 6.dp),
                    horizontal,
                    Alignment.CenterVertically,
                ) {
                    Thumb(files.first())
                    Column(Modifier.weight(1f)) {
                        Text(path, fontWeight = Bold)
                        Text(
                            "${files.size} archivos · ${data.size} pendientes",
                            fontSize = 13.sp,
                            color = mute,
                        )
                    }
                    Text(files.total())
                }
            }
        }
        Box(Modifier.padding(vertical = 8.dp)) {
            Action("Selección   ·   ${marked.size}   ·   ${marked.total()}", bin)
        }
    }
    if (months) {
        val groups =
            remember(ready) {
                val fmt = SimpleDateFormat("MMMM yyyy", spanish)
                ready.groupBy { fmt.format(Date(it.date)) }.toList()
            }
        AlertDialog(
            { months = false },
            title = { Text("Elige un mes") },
            text = {
                LazyColumn {
                    items(groups) { (month, data) ->
                        TextButton({
                            months = false
                            start(month, data, true)
                        }) {
                            Text("$month  ·  ${data.size}")
                        }
                    }
                }
            },
            confirmButton = { TextButton({ months = false }) { Text("Cerrar") } },
        )
    }
}

@Composable
fun Thumb(item: Media, large: Boolean = false) {
    val resolver = LocalContext.current.contentResolver
    val side = if (large) 1440 else 180
    var error by remember(item.key) { mutableStateOf(false) }
    val bitmap by
        produceState<ImageBitmap?>(null, item.key, side) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                            resolver
                                .loadThumbnail(Uri.parse(item.uri), Size(side, side), null)
                                .asImageBitmap()
                        }
                        .getOrNull()
                }
            error = value == null
        }
    Box(
        if (large) Modifier.fillMaxSize()
        else Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(mist),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let {
            Image(
                it,
                item.name,
                Modifier.fillMaxSize(),
                contentScale = if (large) ContentScale.Fit else ContentScale.Crop,
            )
        }
            ?: if (error)
                Text(
                    if (large) "Vista previa no disponible" else "—",
                    color = if (large) Color.White else mute,
                )
            else CircularProgressIndicator(Modifier.size(24.dp), color = if (large) lime else pine)
    }
}

@Composable
fun Review(
    data: List<Media>,
    position: Int,
    label: String,
    back: () -> Unit,
    bin: () -> Unit,
    undo: () -> Unit,
    decide: (Media, Choice) -> Unit,
    total: () -> String,
) {
    Column(Modifier.fillMaxSize(), vertical) {
        Header(label, back) { TextButton(undo, enabled = position > 0) { Text("Deshacer") } }
        LinearProgressIndicator(
            progress = { position.toFloat() / data.size.coerceAtLeast(1) },
            modifier = wide,
        )
        Row(wide, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("$position de ${data.size}", fontWeight = Bold)
            TextButton(bin) { Text("Selección · ${total()} en sesión") }
        }
        val item = data.getOrNull(position)
        if (item == null) {
            Heading("Sesión terminada")
            Text("Has revisado $position archivos. Has marcado ${total()} en esta sesión.")
            Action("Revisar selección", bin)
            TextButton(back) { Text("Volver al inicio") }
        } else
            key(item.key) {
                var drag by remember { mutableStateOf(Offset.Zero) }
                var playing by remember { mutableStateOf(false) }
                val threshold =
                    with(androidx.compose.ui.platform.LocalDensity.current) { 76.dp.toPx() }
                val direction = gesture(drag.x, drag.y, threshold)
                Box(
                    wide
                        .weight(1f)
                        .graphicsLayer {
                            translationX = drag.x
                            translationY = drag.y
                            rotationZ = drag.x / 48
                        }
                        .clip(round)
                        .background(Color(0xff102421))
                        .pointerInput(item.key) {
                            detectDragGestures(
                                onDragEnd = {
                                    gesture(drag.x, drag.y, threshold)?.let { decide(item, it) }
                                    drag = Offset.Zero
                                },
                                onDragCancel = { drag = Offset.Zero },
                            ) { change, delta ->
                                change.consume()
                                drag += delta
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (playing) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(item.uri))
                                    setMediaController(MediaController(ctx))
                                    setOnCompletionListener { playing = false }
                                    setOnErrorListener { _, _, _ ->
                                        playing = false
                                        true
                                    }
                                    start()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            onRelease = { it.stopPlayback() },
                        )
                    } else {
                        Thumb(item, true)
                        if (item.video)
                            FilledIconButton({ playing = true }) {
                                Icon(Icons.Default.PlayArrow, "Reproducir")
                            }
                    }
                    if (direction != null)
                        Text(
                            when (direction) {
                                Choice.KEEP -> "Conservar"
                                Choice.MARK -> "Marcar"
                                Choice.PROTECT -> "Proteger"
                            },
                            Modifier.background(
                                    if (direction == Choice.MARK) peach else lime,
                                    round,
                                )
                                .padding(18.dp),
                            fontWeight = Bold,
                        )
                }
                Column {
                    Text(item.info(), fontWeight = Bold)
                    Text(item.folder, color = mute, maxLines = 1)
                }
                Row(wide.padding(bottom = 12.dp), Arrangement.SpaceEvenly) {
                    @Composable
                    fun Option(label: String, icon: ImageVector, tint: Color, choice: Choice) {
                        Column(
                            Modifier.clickable { decide(item, choice) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                icon,
                                null,
                                Modifier.size(56.dp).background(tint, CircleShape).padding(15.dp),
                            )
                            Text(label, fontSize = 13.sp)
                        }
                    }
                    Option("← Marcar", Icons.Default.Delete, peach, Choice.MARK)
                    Option("↑ Proteger", Icons.Default.Star, Color.White, Choice.PROTECT)
                    Option("Conservar →", Icons.Default.Check, lime, Choice.KEEP)
                }
            }
    }
}

@Composable
fun FileRow(item: Media, click: () -> Unit, remove: Boolean = false) {
    Row(
        wide.clip(round).background(Color.White).clickable(onClick = click).padding(12.dp),
        horizontal,
        Alignment.CenterVertically,
    ) {
        Thumb(item)
        Column(Modifier.weight(1f)) {
            Text(item.name, maxLines = 1, fontWeight = Bold)
            Text(item.info(), fontSize = 13.sp, color = mute)
        }
        if (remove) Icon(Icons.Default.Close, "Quitar de la selección")
    }
}

@Composable
fun Candidates(label: String, data: List<Media>, back: () -> Unit, start: (List<Media>) -> Unit) {
    Column(Modifier.fillMaxSize(), vertical) {
        Header(label, back)
        Text("${data.size} archivos · ${data.total()}")
        LazyColumn(Modifier.weight(1f), verticalArrangement = vertical) {
            items(data, key = { it.key }) { item -> FileRow(item, { start(listOf(item)) }) }
        }
        Action("Revisar en orden", { start(data) })
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun Bin(
    marked: List<Media>,
    allowed: List<Media>,
    back: () -> Unit,
    remove: (Media) -> Unit,
    clear: () -> Unit,
    send: (List<Media>) -> Unit,
) {
    val batch = allowed.take(200)
    val ids = batch.map { it.key }.toSet()
    Column(Modifier.fillMaxSize(), vertical) {
        Header("Selección", back) {
            TextButton(clear, enabled = marked.isNotEmpty()) { Text("Desmarcar todo") }
        }
        Heading("${marked.size} archivos · ${marked.total()}")
        if (marked.isEmpty()) Text("Aquí aparecerá lo que marques al deslizar a la izquierda.")
        else {
            Text(
                "Toca un archivo para quitarlo. Android pedirá confirmación y gestionará el plazo de recuperación.",
                color = mute,
            )
            LazyColumn(Modifier.weight(1f), verticalArrangement = vertical) {
                marked
                    .groupBy { it.folder }
                    .forEach { (folder, files) ->
                        item { Text("$folder · ${files.total()}", fontWeight = Bold) }
                        items(files, key = { it.key }) { item ->
                            if (item.key !in ids) Text("Fuera del lote actual", color = mute)
                            FileRow(item, { remove(item) }, true)
                        }
                    }
            }
            if (allowed.size < marked.size)
                Text("Los favoritos protegidos y las carpetas excluidas quedan fuera.")
            Action(
                "A la papelera · ${batch.size} · ${batch.total()}",
                { send(batch) },
                batch.isNotEmpty(),
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
fun Options(
    all: List<Media>,
    days: Int,
    protect: Boolean,
    excluded: Set<String>,
    back: () -> Unit,
    age: (Int) -> Unit,
    favorites: (Boolean) -> Unit,
    folders: (Set<String>) -> Unit,
    reset: () -> Unit,
    settings: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    Column {
        Header("Ajustes", back)
        LazyColumn(verticalArrangement = vertical) {
            item {
                Row(wide, Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Proteger favoritos de Android", Modifier.weight(1f))
                    Switch(protect, favorites)
                }
                Text("Las estrellas que marques en Brisa solo se guardan aquí.", color = mute)
                Heading("Antigüedad de capturas")
                Row(wide.horizontalScroll(rememberScrollState()), horizontal) {
                    listOf(7, 30, 60, 90).forEach { n ->
                        FilterChip(days == n, { age(n) }, { Text("$n días") })
                    }
                }
                TextButton(settings) { Text("Permisos de la galería") }
                TextButton({ confirm = true }) {
                    Text("Restablecer historial y protecciones de Brisa")
                }
                Heading("Carpetas incluidas")
            }
            items(all.map { it.folder }.distinct().sorted()) { folder ->
                Row(wide, verticalAlignment = Alignment.CenterVertically) {
                    Text(folder, Modifier.weight(1f))
                    Checkbox(
                        folder !in excluded,
                        { folders(if (it) excluded - folder else excluded + folder) },
                    )
                }
            }
        }
    }
    if (confirm)
        AlertDialog(
            { confirm = false },
            title = { Text("¿Revisar de nuevo?") },
            text = {
                Text(
                    "Se olvidarán las decisiones de conservar y proteger. La selección pendiente se mantiene."
                )
            },
            confirmButton = {
                TextButton({
                    reset()
                    confirm = false
                }) {
                    Text("Restablecer")
                }
            },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancelar") } },
        )
}
