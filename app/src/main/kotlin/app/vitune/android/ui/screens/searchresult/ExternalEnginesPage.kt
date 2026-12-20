package app.vitune.android.ui.screens.searchresult

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.vitune.android.LocalPlayerServiceBinder
import app.vitune.android.service.ExternalEngines
import app.vitune.android.utils.forcePlay
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val engines = listOf("YouTube Music", "YouTube", "SoundCloud", "PeerTube")

@Composable
fun ExternalEnginesPage(query: String) {
    val binder = LocalPlayerServiceBinder.current
    val scope = rememberCoroutineScope()
    val results = remember(query) { mutableStateListOf<ExternalEngines.Track>() }
    var loading by remember(query) { mutableStateOf(true) }
    var errors by remember(query) { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(query) {
        results.clear()
        loading = true
        val failures = mutableListOf<String>()
        engines.forEach { engine ->
            try {
                val found = withContext(Dispatchers.IO) { ExternalEngines.search(engine, query) }
                results.addAll(found)
            } catch (error: Exception) {
                failures += "$engine: ${error.message ?: "error de búsqueda"}"
            }
        }
        errors = failures
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Búsqueda online por motor con NewPipe; tocá un resultado para reproducirlo.", style = MaterialTheme.typography.bodySmall)
                if (loading) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(" Buscando YouTube Music, YouTube, SoundCloud y PeerTube…", style = MaterialTheme.typography.bodySmall)
                }
                errors.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!loading && results.isEmpty() && errors.size < engines.size) {
                    Text("Sin resultados online para esta búsqueda", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(results, key = { "${it.source}:${it.sourceUrl}" }) { track ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable {
                    scope.launch {
                        try {
                            val audioUrl = withContext(Dispatchers.IO) { ExternalEngines.resolveAudio(track.sourceUrl) }
                            val mediaItem = MediaItem.Builder()
                                .setMediaId(track.sourceUrl)
                                .setUri(audioUrl)
                                .setMediaMetadata(
                                    MediaMetadata.Builder()
                                        .setTitle(track.title)
                                        .setArtist("${track.artist} · ${track.source}")
                                        .setArtworkUri(track.thumbnailUrl?.toUri())
                                        .apply { track.durationSeconds.takeIf { it > 0 }?.let { setDurationMs(it * 1000) } }
                                        .build()
                                ).build()
                            binder?.player?.forcePlay(mediaItem)
                        } catch (error: Exception) {
                            errors = listOf("${track.source}: ${error.message ?: "no se pudo resolver el audio"}")
                        }
                    }
                }.padding(horizontal = 16.dp, vertical = 8.dp),

                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(track.title, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                    Text("${track.artist} · ${track.source}", maxLines = 1, style = MaterialTheme.typography.bodySmall)
                    if (track.durationSeconds > 0) Text("${track.durationSeconds / 60}:${(track.durationSeconds % 60).toString().padStart(2, '0')}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
