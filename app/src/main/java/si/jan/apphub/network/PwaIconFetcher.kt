package si.jan.apphub.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import si.jan.apphub.model.HubApp
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

data class CachedAppIcon(
    val bitmap: Bitmap,
    val isMaskable: Boolean,
    val sourceLabel: String,
    val originUrl: String
)

data class IconCandidate(
    val url: String,
    val isMaskable: Boolean,
    val sourceLabel: String,
    val priority: Int,
    val sizeScore: Int
)

@Serializable
private data class CachedIconMeta(
    val originUrl: String = "",
    val isMaskable: Boolean = false,
    val sourceLabel: String = "PWA ikona"
)

class PwaIconFetcher(private val context: Context) {

    private val cacheDir: File
        get() = File(context.filesDir, "pwa_icons").apply { mkdirs() }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(3000, TimeUnit.MILLISECONDS)
            .callTimeout(5000, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun loadCachedIcon(appId: String, expectedUrl: String? = null): CachedAppIcon? {
        val key = safeKey(appId)
        val pngFile = File(cacheDir, "$key.png")
        val metaFile = File(cacheDir, "$key.meta")
        if (!pngFile.exists() || !metaFile.exists()) return null

        return try {
            val meta = json.decodeFromString<CachedIconMeta>(metaFile.readText(Charsets.UTF_8))
            if (expectedUrl != null && meta.originUrl != expectedUrl) {
                return null
            }
            val bitmap = BitmapFactory.decodeFile(pngFile.absolutePath) ?: return null
            CachedAppIcon(
                bitmap = bitmap,
                isMaskable = meta.isMaskable,
                sourceLabel = meta.sourceLabel,
                originUrl = meta.originUrl
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchAndCacheIcon(
        app: HubApp,
        forceRefresh: Boolean = false
    ): CachedAppIcon? = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            loadCachedIcon(app.id, app.url)?.let { return@withContext it }
        }
        val baseUrl = app.url.trim()
        if (baseUrl.isBlank()) return@withContext null

        val origin = extractOrigin(baseUrl) ?: return@withContext null
        val candidates = mutableListOf<IconCandidate>()
        var manifestHref: String? = null

        // 1. Inspect entry HTML for manifest & touch/icon links
        val html = fetchText(baseUrl, MAX_TEXT_BYTES)
        if (html != null) {
            manifestHref = extractManifestHref(html, baseUrl)
            candidates += extractHtmlIconCandidates(html, baseUrl)
        }

        // 2. Fetch PWA manifest (declared or standard fallback paths)
        val manifestUrls = buildList {
            if (manifestHref != null) add(manifestHref)
            add("$origin/manifest.webmanifest")
            add("$origin/manifest.json")
        }.distinct()

        for (mUrl in manifestUrls) {
            val manifestText = fetchText(mUrl, MAX_TEXT_BYTES)
            if (manifestText != null && manifestText.trimStart().startsWith("{")) {
                val manifestCandidates = parseManifestIcons(manifestText, mUrl)
                if (manifestCandidates.isNotEmpty()) {
                    candidates += manifestCandidates
                    break
                }
            }
        }

        // 3. Always append standard /favicon.ico as last fallback
        candidates += IconCandidate(
            url = "$origin/favicon.ico",
            isMaskable = false,
            sourceLabel = "Favicon",
            priority = 40,
            sizeScore = 32
        )

        val ordered = candidates
            .distinctBy { it.url }
            .sortedWith(compareBy<IconCandidate> { it.priority }.thenByDescending { it.sizeScore })

        for (candidate in ordered) {
            val bitmap = downloadRasterBitmap(candidate.url) ?: continue
            val scaled = scaleBitmapIfNeeded(bitmap, MAX_ICON_PX)
            saveCachedIcon(app.id, scaled, candidate.isMaskable, candidate.sourceLabel, baseUrl)
            return@withContext CachedAppIcon(
                bitmap = scaled,
                isMaskable = candidate.isMaskable,
                sourceLabel = candidate.sourceLabel,
                originUrl = baseUrl
            )
        }
        null
    }

    fun deleteCachedIcon(appId: String) {
        val key = safeKey(appId)
        File(cacheDir, "$key.png").delete()
        File(cacheDir, "$key.meta").delete()
    }

    fun clearAllCachedIcons() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun saveCachedIcon(
        appId: String,
        bitmap: Bitmap,
        isMaskable: Boolean,
        sourceLabel: String,
        originUrl: String
    ) {
        val key = safeKey(appId)
        val pngFile = File(cacheDir, "$key.png")
        val metaFile = File(cacheDir, "$key.meta")
        FileOutputStream(pngFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val meta = CachedIconMeta(
            originUrl = originUrl,
            isMaskable = isMaskable,
            sourceLabel = sourceLabel
        )
        metaFile.writeText(json.encodeToString(meta), Charsets.UTF_8)
    }

    private fun fetchText(url: String, maxBytes: Int): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MyHub-Android/1.1")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val stream = body.byteStream()
                val bytes = stream.readNBytesCompat(maxBytes)
                String(bytes, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadRasterBitmap(url: String): Bitmap? {
        if (url.lowercase().substringBefore("?").endsWith(".svg")) return null
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MyHub-Android/1.1")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("svg") || contentType.contains("text/html")) return null
                val bytes = resp.body?.byteStream()?.readNBytesCompat(MAX_IMAGE_BYTES) ?: return null
                if (bytes.isEmpty()) return null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                if (bmp.width < 16 || bmp.height < 16) {
                    bmp.recycle()
                    null
                } else {
                    bmp
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxPx: Int): Bitmap {
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim <= maxPx) return bitmap
        val ratio = maxPx.toFloat() / maxDim.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val read = read(buf, 0, minOf(buf.size, limit - total))
            if (read == -1) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun safeKey(appId: String): String =
        appId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    companion object {
        private const val MAX_TEXT_BYTES = 256 * 1024
        private const val MAX_IMAGE_BYTES = 1024 * 1024
        private const val MAX_ICON_PX = 192

        private val LINK_TAG_REGEX = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val ATTR_REGEX = Regex(
            "([a-zA-Z0-9_-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))"
        )

        fun extractOrigin(url: String): String? {
            return try {
                val uri = URI(url)
                val scheme = uri.scheme ?: return null
                val host = uri.host ?: return null
                val port = if (uri.port != -1) ":${uri.port}" else ""
                "$scheme://$host$port"
            } catch (_: Exception) {
                null
            }
        }

        fun resolveRelativeUrl(baseUrl: String, href: String): String? {
            val trimmed = href.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("data:", ignoreCase = true)) return null
            return try {
                URI(baseUrl).resolve(trimmed).toString()
            } catch (_: Exception) {
                null
            }
        }

        fun extractManifestHref(html: String, baseUrl: String): String? {
            for (match in LINK_TAG_REGEX.findAll(html)) {
                val attrs = parseAttributes(match.value)
                val rel = attrs["rel"]?.lowercase().orEmpty()
                if (rel.split(Regex("\\s+")).contains("manifest")) {
                    val href = attrs["href"] ?: continue
                    return resolveRelativeUrl(baseUrl, href)
                }
            }
            return null
        }

        fun extractHtmlIconCandidates(html: String, baseUrl: String): List<IconCandidate> {
            val results = mutableListOf<IconCandidate>()
            for (match in LINK_TAG_REGEX.findAll(html)) {
                val attrs = parseAttributes(match.value)
                val rel = attrs["rel"]?.lowercase().orEmpty()
                val href = attrs["href"] ?: continue
                val type = attrs["type"]?.lowercase().orEmpty()
                if (type.contains("svg") || href.lowercase().substringBefore("?").endsWith(".svg")) {
                    continue
                }
                val resolved = resolveRelativeUrl(baseUrl, href) ?: continue
                val sizeScore = parseLargestDimension(attrs["sizes"])

                when {
                    rel.contains("apple-touch-icon") -> results += IconCandidate(
                        url = resolved,
                        isMaskable = true,
                        sourceLabel = "Apple Touch Icon",
                        priority = 20,
                        sizeScore = if (sizeScore > 0) sizeScore else 180
                    )
                    rel.split(Regex("\\s+")).contains("icon") -> results += IconCandidate(
                        url = resolved,
                        isMaskable = false,
                        sourceLabel = "HTML ikona",
                        priority = 30,
                        sizeScore = if (sizeScore > 0) sizeScore else 64
                    )
                }
            }
            return results
        }

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun parseManifestIcons(manifestJson: String, manifestUrl: String): List<IconCandidate> {
            val results = mutableListOf<IconCandidate>()
            try {
                val root = json.parseToJsonElement(manifestJson).jsonObject
                val icons = root["icons"]?.jsonArray ?: return emptyList()
                for (el in icons) {
                    val item = el as? JsonObject ?: continue
                    val src = item["src"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (src.isEmpty()) continue
                    val type = item["type"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                    if (type.contains("svg") || src.lowercase().substringBefore("?").endsWith(".svg")) {
                        continue
                    }
                    val resolved = resolveRelativeUrl(manifestUrl, src) ?: continue
                    val purpose = item["purpose"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                    val isMaskable = purpose.contains("maskable")
                    val dim = parseLargestDimension(item["sizes"]?.jsonPrimitive?.contentOrNull)
                    // Prefer 192..512px manifest icons cleanly
                    val sizeScore = when {
                        dim in 128..512 -> 1000 - kotlin.math.abs(dim - 192)
                        dim > 512 -> 500
                        dim > 0 -> dim
                        else -> 128
                    }
                    val label = if (isMaskable) "PWA manifest (maskable)" else "PWA manifest"
                    results += IconCandidate(
                        url = resolved,
                        isMaskable = isMaskable,
                        sourceLabel = label,
                        priority = 10,
                        sizeScore = sizeScore
                    )
                }
            } catch (_: Exception) {
                // Ignore malformed manifest JSON
            }
            return results
        }

        private fun parseAttributes(tag: String): Map<String, String> {
            val map = mutableMapOf<String, String>()
            for (m in ATTR_REGEX.findAll(tag)) {
                val key = m.groupValues[1].lowercase()
                val value = m.groupValues[2].ifEmpty {
                    m.groupValues[3].ifEmpty { m.groupValues[4] }
                }
                map[key] = value
            }
            return map
        }

        private fun parseLargestDimension(sizes: String?): Int {
            if (sizes.isNullOrBlank()) return 0
            return Regex("(\\d+)x(\\d+)", RegexOption.IGNORE_CASE)
                .findAll(sizes)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .maxOrNull() ?: 0
        }
    }
}
