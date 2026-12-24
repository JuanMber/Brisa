package es.brisa

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

// The review card is out of composition while seeking, so a drag cannot classify a file.
@Composable
fun VideoPreview(item: Media, close: () -> Unit) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val uri = remember(item.uri) { Uri.parse(item.uri) }
    var failure by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Header("Vista previa", close)
        if (failure) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                Text("No se pudo reproducir el vídeo. Comprueba el acceso al archivo o prueba con otro reproductor.")
                Button({ attempt++; failure = false }) { Text("Reintentar") }
                OutlinedButton({
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "video/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    try {
                        context.startActivity(Intent.createChooser(intent, "Abrir vídeo con"))
                    } catch (_: RuntimeException) {
                        Toast.makeText(context, "No se pudo abrir el archivo", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Abrir con otra aplicación") }
            }
        } else key(item.key, attempt) {
            val player = remember { ExoPlayer.Builder(context).build() }
            DisposableEffect(player, lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) player.pause()
                }
                val listener = object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        failure = true
                    }
                }
                lifecycle.addObserver(observer)
                player.addListener(listener)
                player.setAudioAttributes(AudioAttributes.DEFAULT, true)
                player.setHandleAudioBecomingNoisy(true)
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.play()
                onDispose {
                    lifecycle.removeObserver(observer)
                    player.removeListener(listener)
                    player.release()
                }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        keepScreenOn = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                    }
                },
                modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
                onRelease = { it.player = null },
            )
        }
        Box(Modifier.padding(vertical = 8.dp)) { Action("Volver a la revisión", close) }
    }
}
