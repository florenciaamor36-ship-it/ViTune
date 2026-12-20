package app.vitune.android.service

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** NewPipe-backed search and stream resolution for non-Innertube catalogs. */
object ExternalEngines {
    data class Track(
        val title: String,
        val artist: String,
        val durationSeconds: Long,
        val thumbnailUrl: String?,
        val source: String,
        val sourceUrl: String
    )

    private val lock = Any()
    @Volatile private var initialized = false

    private val downloader = object : Downloader() {
        override fun execute(request: Request): Response {
            val connection = URL(request.url()).openConnection() as HttpURLConnection
            connection.requestMethod = request.httpMethod()
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("User-Agent", "CandyTune/0.2 (Android; La Clave Argentina)")
            request.headers().forEach { (name, values) -> connection.setRequestProperty(name, values.joinToString(", ")) }
            request.dataToSend()?.let { bytes ->
                connection.doOutput = true
                connection.outputStream.use { it.write(bytes) }
            }
            try {
                val code = connection.responseCode
                val body = (if (code in 200..399) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() } ?: ""
                val headers = connection.headerFields.filterKeys { it != null }.mapValues { it.value ?: emptyList() }
                return Response(code, connection.responseMessage ?: "", headers, body, connection.url.toString())
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun init() = synchronized(lock) {
        if (!initialized) {
            NewPipe.init(downloader, Localization("es", "AR"))
            initialized = true
        }
    }

    fun search(engine: String, query: String): List<Track> {
        require(query.isNotBlank())
        init()
        val serviceName = when (engine) {
            "YouTube" -> "YouTube"
            "YouTube Music" -> "YouTube"
            "SoundCloud" -> "SoundCloud"
            "PeerTube" -> "PeerTube"
            else -> error("Motor no admitido: $engine")
        }
        val service = NewPipe.getService(serviceName)
        val filters = if (engine == "YouTube Music") listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS) else emptyList()
        val handler = service.searchQHFactory.fromQuery(query, filters, "")
        val info = synchronized(lock) { SearchInfo.getInfo(service, handler) }
        return info.relatedItems.filterIsInstance<StreamInfoItem>().take(25).map { item ->
            Track(
                title = item.name ?: "Sin título",
                artist = item.uploaderName?.takeIf(String::isNotBlank) ?: engine,
                durationSeconds = item.duration.coerceAtLeast(0L),
                thumbnailUrl = item.thumbnails.firstOrNull()?.url,
                source = engine,
                sourceUrl = item.url
            )
        }
    }

    fun resolveAudio(sourceUrl: String): String {
        init()
        val service = NewPipe.getServiceByUrl(sourceUrl)
        val info = synchronized(lock) { StreamInfo.getInfo(service, sourceUrl) }
        return info.audioStreams.maxByOrNull { it.averageBitrate }?.url
            ?: info.hlsUrl?.takeIf(String::isNotBlank)
            ?: info.dashMpdUrl?.takeIf(String::isNotBlank)
            ?: error("NewPipe no encontró un stream de audio reproducible")
    }
}
