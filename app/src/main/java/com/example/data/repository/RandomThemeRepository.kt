package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import com.example.data.model.ImageApiSource
import com.example.data.model.ShufflerSite
import com.example.data.model.ShufflerSiteKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class AdaptivePaletteColors(
    val isDark: Boolean,
    val accentArgb: Long,
    val onAccentArgb: Long,
    val bgStartArgb: Long,
    val bgEndArgb: Long,
    val keySurfaceArgb: Long,
    val specialKeyArgb: Long,
    val keyTextArgb: Long,
    val keyHintArgb: Long,
    val recommendedDimAlpha: Float,
    val recommendedKeyOpacity: Float
)

data class GeneratedThemeData(
    val localImagePath: String,
    val title: String,
    val sourceLabel: String,
    val siteKind: ShufflerSiteKind,
    val palette: AdaptivePaletteColors
)

private data class RemoteCandidate(
    val url: String,
    val title: String,
    val sourceLabel: String
)

class RandomThemeRepository(private val context: Context) {

    private val backdropsDir: File
        get() = File(context.filesDir, "theme_backdrops").apply { if (!exists()) mkdirs() }

    suspend fun fetchFromSites(
        sites: List<ShufflerSite>,
        preferDark: Boolean,
        preferLandscape: Boolean
    ): Result<GeneratedThemeData> = withContext(Dispatchers.IO) {
        runCatching {
            val activeSites = sites.filter { it.enabled }.shuffled()
            require(activeSites.isNotEmpty()) { "Enable or add at least one site to shuffle" }

            var lastError: Throwable? = null
            for (site in activeSites) {
                val siteResult = runCatching {
                    val candidates = fetchCandidatesForSite(site, preferLandscape).shuffled()
                    require(candidates.isNotEmpty()) { "No images returned from ${site.name}" }
                    tryDownloadFirstValid(candidates, site, preferDark)
                }
                if (siteResult.isSuccess) return@runCatching siteResult.getOrThrow()
                lastError = siteResult.exceptionOrNull()
            }
            throw (lastError ?: IllegalStateException("Could not load an image from any enabled site"))
        }
    }

    suspend fun fetchRandomTheme(
        source: ImageApiSource,
        preferDark: Boolean
    ): Result<GeneratedThemeData> = fetchFromSites(
        sites = listOf(
            ShufflerSite(
                id = source.id,
                name = source.displayName,
                kind = when (source) {
                    ImageApiSource.PICSUM -> ShufflerSiteKind.PICSUM
                    ImageApiSource.NASA -> ShufflerSiteKind.NASA
                    ImageApiSource.ARTIC -> ShufflerSiteKind.ARTIC
                    ImageApiSource.WIKIMEDIA -> ShufflerSiteKind.WIKIMEDIA
                },
                enabled = true
            )
        ),
        preferDark = preferDark,
        preferLandscape = true
    )

    suspend fun testSite(
        site: ShufflerSite,
        preferLandscape: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = fetchCandidatesForSite(site, preferLandscape)
            candidates.size
        }
    }

    private fun tryDownloadFirstValid(
        candidates: List<RemoteCandidate>,
        site: ShufflerSite,
        preferDark: Boolean
    ): GeneratedThemeData {
        val referer = runCatching {
            if (site.endpoint.isNotBlank()) {
                val uri = URI(site.endpoint.replace("{tag}", "test").replace("{page}", "1"))
                if (!uri.host.isNullOrBlank()) "https://${uri.host}/" else null
            } else null
        }.getOrNull()
        var lastError: Throwable? = null
        for (candidate in candidates.take(6)) {
            val attempt = runCatching {
                val validationError = validateSiteUrl(candidate.url)
                require(validationError == null) { validationError ?: "Invalid image URL" }

                val bytes = downloadBytes(candidate.url, maxBytes = 12 * 1024 * 1024, referer = referer)
                val bitmap = decodeCrispBitmap(bytes, maxWidth = 1440, maxHeight = 1440)
                    ?: error("Could not decode downloaded image")
                if (bitmap.width < 240 || bitmap.height < 180) {
                    bitmap.recycle()
                    error("Image too small (${bitmap.width}x${bitmap.height})")
                }

                val outFile = File(backdropsDir, "active_random_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                backdropsDir.listFiles()?.forEach { file ->
                    if (file.name.startsWith("active_random_") && file.absolutePath != outFile.absolutePath) {
                        runCatching { file.delete() }
                    }
                }

                val palette = extractAdaptivePalette(bitmap, preferDark)
                bitmap.recycle()

                GeneratedThemeData(
                    localImagePath = outFile.absolutePath,
                    title = candidate.title.take(64).ifBlank { site.name },
                    sourceLabel = candidate.sourceLabel.ifBlank { site.name },
                    siteKind = site.kind,
                    palette = palette
                )
            }
            if (attempt.isSuccess) return attempt.getOrThrow()
            lastError = attempt.exceptionOrNull()
        }
        throw (lastError ?: IllegalStateException("Could not download an image from ${site.name}"))
    }

    private fun fetchCandidatesForSite(
        site: ShufflerSite,
        preferLandscape: Boolean
    ): List<RemoteCandidate> {
        return when (site.kind) {
            ShufflerSiteKind.WAIFU_PICS -> fetchWaifuPicsCandidates(site)
            ShufflerSiteKind.NEKOS_BEST -> fetchNekosBestCandidates(site)
            ShufflerSiteKind.WAIFU_IM -> fetchWaifuImCandidates(site, preferLandscape)
            ShufflerSiteKind.SAFEBOORU -> fetchSafebooruCandidates(site, preferLandscape)
            ShufflerSiteKind.PICSUM -> fetchPicsumCandidates(site, preferLandscape)
            ShufflerSiteKind.NASA -> fetchNasaCandidates(site)
            ShufflerSiteKind.ARTIC -> fetchArticCandidates(site, preferLandscape)
            ShufflerSiteKind.WIKIMEDIA -> fetchWikimediaCandidates(site, preferLandscape)
            ShufflerSiteKind.CUSTOM_JSON -> fetchCustomJsonCandidates(site)
            ShufflerSiteKind.CUSTOM_IMAGE -> {
                val authed = applyAuthParams(site.endpoint.trim(), site.apiKey, site.userId)
                val err = validateSiteUrl(authed)
                require(err == null) { err ?: "Invalid URL" }
                listOf(RemoteCandidate(url = authed, title = site.name, sourceLabel = site.name))
            }
        }
    }

    private fun fetchWaifuPicsCandidates(site: ShufflerSite): List<RemoteCandidate> {
        val allowed = setOf(
            "waifu", "neko", "shinobu", "megumin", "cuddle", "hug", "awoo", "pat",
            "smug", "blush", "smile", "wave", "highfive", "handhold", "happy", "wink", "poke", "dance"
        )
        val requested = parseTags(site.tags).map { it.lowercase() }.filter { it in allowed }
        val category = (requested.ifEmpty { listOf("waifu", "neko", "shinobu", "megumin") }).random()
        val json = downloadText("https://api.waifu.pics/sfw/$category")
        val url = JSONObject(json).optString("url")
        if (!url.startsWith("https://")) return emptyList()
        return listOf(
            RemoteCandidate(
                url = url,
                title = "${category.replaceFirstChar { it.uppercase() }} art",
                sourceLabel = site.name
            )
        )
    }

    private fun fetchNekosBestCandidates(site: ShufflerSite): List<RemoteCandidate> {
        val allowed = setOf(
            "neko", "waifu", "kitsune", "husbando", "smile", "happy", "dance", "wave", "wink", "pat", "hug", "blush"
        )
        val requested = parseTags(site.tags).map { it.lowercase() }.filter { it in allowed }
        val category = (requested.ifEmpty { listOf("neko", "waifu", "kitsune") }).random()
        val json = downloadText("https://nekos.best/api/v2/$category?amount=3")
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<RemoteCandidate>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val url = obj.optString("url")
            if (!url.startsWith("https://")) continue
            val artist = obj.optString("artist_name").takeIf { it.isNotBlank() && it != "null" }
            val title = if (artist != null) "$category · $artist" else "${category.replaceFirstChar { it.uppercase() }} art"
            out.add(RemoteCandidate(url = url, title = title, sourceLabel = site.name))
        }
        return out
    }

    private fun fetchWaifuImCandidates(site: ShufflerSite, preferLandscape: Boolean): List<RemoteCandidate> {
        val requested = parseTags(site.tags).map { it.lowercase() }
        val tag = (requested.ifEmpty { listOf("waifu", "maid", "uniform") }).random()
        val encodedTag = URLEncoder.encode(tag, "UTF-8")

        fun query(landscapeOnly: Boolean): List<RemoteCandidate> {
            val orient = if (landscapeOnly) "&orientation=LANDSCAPE" else ""
            val url = "https://api.waifu.im/search?is_nsfw=false&included_tags=$encodedTag$orient"
            val json = downloadText(url)
            val images = JSONObject(json).optJSONArray("images") ?: return emptyList()
            val out = mutableListOf<RemoteCandidate>()
            for (i in 0 until images.length()) {
                val obj = images.optJSONObject(i) ?: continue
                if (obj.optBoolean("is_nsfw", false)) continue
                val imgUrl = obj.optString("url")
                if (!imgUrl.startsWith("https://")) continue
                val artist = obj.optJSONObject("artist")?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }
                val title = if (artist != null) "$tag · $artist" else "${tag.replaceFirstChar { it.uppercase() }} art"
                out.add(RemoteCandidate(url = imgUrl, title = title, sourceLabel = site.name))
            }
            return out
        }

        val first = if (preferLandscape) runCatching { query(true) }.getOrDefault(emptyList()) else emptyList()
        return first.ifEmpty { query(false) }
    }

    private fun fetchSafebooruCandidates(site: ShufflerSite, preferLandscape: Boolean): List<RemoteCandidate> {
        val userTags = parseTags(site.tags)
            .map { it.lowercase().replace(" ", "_") }
            .filter { !it.startsWith("rating:") }
        val chosenTag = userTags.randomOrNull()
        val tagQuery = buildString {
            append("rating:safe")
            if (!chosenTag.isNullOrBlank()) {
                append(" ")
                append(chosenTag)
            }
        }
        val pid = Random.nextInt(0, 6)
        val encoded = URLEncoder.encode(tagQuery, "UTF-8")
        val apiUrl = "https://safebooru.org/index.php?page=dapi&s=post&q=index&json=1&limit=30&pid=$pid&tags=$encoded"
        val raw = downloadText(apiUrl).trim()
        if (!raw.startsWith("[")) return emptyList()
        val arr = JSONArray(raw)
        val out = mutableListOf<RemoteCandidate>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rating = obj.optString("rating", "safe").lowercase()
            if (rating != "safe" && rating != "general" && rating != "s") continue
            val w = obj.optInt("width", 0)
            val h = obj.optInt("height", 0)
            if (preferLandscape && w > 0 && h > 0 && w < h * 1.1f) continue
            val fileUrl = obj.optString("file_url")
                .ifBlank {
                    val dir = obj.optString("directory")
                    val img = obj.optString("image")
                    if (dir.isNotBlank() && img.isNotBlank()) "https://safebooru.org/images/$dir/$img" else ""
                }
                .replace("http://", "https://")
            if (!fileUrl.startsWith("https://")) continue
            val lower = fileUrl.lowercase()
            if (lower.endsWith(".gif") || lower.endsWith(".webm") || lower.endsWith(".mp4")) continue
            val label = chosenTag?.replace("_", " ")?.replaceFirstChar { it.uppercase() } ?: "Safebooru art"
            out.add(RemoteCandidate(url = fileUrl, title = label, sourceLabel = site.name))
        }
        return out
    }

    private fun fetchCustomJsonCandidates(site: ShufflerSite): List<RemoteCandidate> {
        val rawEndpoint = site.endpoint.trim()
        val err = validateSiteUrl(sanitizePlaceholders(rawEndpoint))
        require(err == null) { err ?: "Invalid custom URL" }

        val tags = parseTags(site.tags)
        val pickedTag = tags.randomOrNull().orEmpty()
        val pickedPage = Random.nextInt(1, 6).toString()
        var resolvedUrl = rawEndpoint
        if (resolvedUrl.contains("{tag}")) {
            resolvedUrl = resolvedUrl.replace("{tag}", URLEncoder.encode(pickedTag, "UTF-8"))
        }
        if (resolvedUrl.contains("{page}")) {
            resolvedUrl = resolvedUrl.replace("{page}", pickedPage)
        }
        resolvedUrl = applyAuthParams(resolvedUrl, site.apiKey, site.userId)
        val errAfter = validateSiteUrl(resolvedUrl)
        require(errAfter == null) { errAfter ?: "Invalid resolved URL" }

        val referer = runCatching {
            val host = URI(resolvedUrl).host
            if (!host.isNullOrBlank()) "https://$host/" else null
        }.getOrNull()
        val response = downloadResponse(resolvedUrl, maxBytes = 4 * 1024 * 1024, referer = referer)
        val title = if (pickedTag.isNotBlank()) "${site.name} · $pickedTag" else site.name

        // If the endpoint itself serves an image directly, return it as a single candidate
        if (response.contentType.lowercase().startsWith("image/")) {
            return listOf(RemoteCandidate(url = response.finalUrl, title = title, sourceLabel = site.name))
        }

        val body = String(response.bytes, Charsets.UTF_8)
        val urls = ImageFeedParser.extractImageUrls(
            body = body,
            contentType = response.contentType,
            baseUrl = response.finalUrl,
            dotPathHint = site.jsonFieldHint,
            maxCount = 36
        )
        return urls
            .filter { validateSiteUrl(it) == null }
            .map { url -> RemoteCandidate(url = url, title = title, sourceLabel = site.name) }
    }

    private fun fetchPicsumCandidates(site: ShufflerSite, preferLandscape: Boolean): List<RemoteCandidate> {
        val page = Random.nextInt(1, 11)
        val json = downloadText("https://picsum.photos/v2/list?page=$page&limit=30")
        val arr = JSONArray(json)
        val out = mutableListOf<RemoteCandidate>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
            val w = obj.optInt("width", 0)
            val h = obj.optInt("height", 0)
            if (!preferLandscape || (w > 0 && h > 0 && w >= h * 1.15f)) {
                val author = obj.optString("author").ifBlank { "Picsum" }
                out.add(
                    RemoteCandidate(
                        url = "https://picsum.photos/id/$id/1280/720",
                        title = "Photo by $author",
                        sourceLabel = site.name
                    )
                )
            }
        }
        return out
    }

    private fun fetchNasaCandidates(site: ShufflerSite): List<RemoteCandidate> {
        val terms = parseTags(site.tags).ifEmpty { listOf("nebula", "galaxy", "aurora", "saturn", "milky way") }
        val query = URLEncoder.encode(terms.random(), "UTF-8")
        val json = downloadText("https://images-api.nasa.gov/search?q=$query&media_type=image&page_size=25")
        val items = JSONObject(json).optJSONObject("collection")?.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<RemoteCandidate>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val dataObj = item.optJSONArray("data")?.optJSONObject(0)
            val title = dataObj?.optString("title").orEmpty().ifBlank { "NASA Space Image" }
            val links = item.optJSONArray("links") ?: continue
            val href = links.optJSONObject(0)?.optString("href").orEmpty()
            if (href.startsWith("https://")) {
                out.add(RemoteCandidate(url = href, title = title, sourceLabel = site.name))
            }
        }
        return out
    }

    private fun fetchArticCandidates(site: ShufflerSite, preferLandscape: Boolean): List<RemoteCandidate> {
        val topics = parseTags(site.tags).ifEmpty { listOf("landscape", "mountains", "ocean", "sky", "garden") }
        val q = URLEncoder.encode(topics.random(), "UTF-8")
        val page = Random.nextInt(1, 5)
        val url = "https://api.artic.edu/api/v1/artworks/search?q=$q&query[term][is_public_domain]=true" +
            "&fields=id,title,artist_title,image_id,thumbnail&page=$page&limit=30"
        val json = downloadText(url)
        val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<RemoteCandidate>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val imageId = obj.optString("image_id").takeIf { it.isNotBlank() && it != "null" } ?: continue
            val thumb = obj.optJSONObject("thumbnail")
            val w = thumb?.optInt("width", 0) ?: 0
            val h = thumb?.optInt("height", 0) ?: 0
            if (preferLandscape && w > 0 && h > 0 && w < h * 1.15f) continue
            val title = obj.optString("title").ifBlank { "Public Domain Artwork" }
            val artist = obj.optString("artist_title").takeIf { it.isNotBlank() && it != "null" }
            val fullTitle = if (artist != null) "$title · $artist" else title
            out.add(
                RemoteCandidate(
                    url = "https://www.artic.edu/iiif/2/$imageId/full/1200,/0/default.jpg",
                    title = fullTitle,
                    sourceLabel = site.name
                )
            )
        }
        return out
    }

    private fun fetchWikimediaCandidates(site: ShufflerSite, preferLandscape: Boolean): List<RemoteCandidate> {
        val topics = parseTags(site.tags).ifEmpty { listOf("landscape mountain", "sunset ocean", "alpine lake", "autumn forest") }
        val encoded = URLEncoder.encode("filetype:bitmap ${topics.random()}", "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
            "&gsrsearch=$encoded&gsrnamespace=6&gsrlimit=20" +
            "&prop=imageinfo&iiprop=url|size|mime&iiurlwidth=1280&format=json"
        val json = downloadText(url)
        val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val out = mutableListOf<RemoteCandidate>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val pageObj = pages.optJSONObject(key) ?: continue
            val info = pageObj.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val mime = info.optString("mime")
            if (mime != "image/jpeg" && mime != "image/png") continue
            val w = info.optInt("width", 0)
            val h = info.optInt("height", 0)
            if (w < 600 || h <= 0) continue
            if (preferLandscape && w < h * 1.15f) continue
            val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
            if (!thumbUrl.startsWith("https://")) continue
            val cleanTitle = pageObj.optString("title")
                .removePrefix("File:")
                .substringBeforeLast(".")
                .replace("_", " ")
                .trim()
            out.add(
                RemoteCandidate(
                    url = thumbUrl,
                    title = cleanTitle.ifBlank { "Wikimedia Scenery" },
                    sourceLabel = site.name
                )
            )
        }
        return out
    }

    suspend fun importGalleryBackdropAndPalette(
        uri: Uri,
        preferDark: Boolean
    ): Result<Pair<String, AdaptivePaletteColors>> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeCrispBitmapFromUri(uri, maxWidth = 1440, maxHeight = 1440)
                ?: error("Could not read selected image")
            val outFile = File(backdropsDir, "active_gallery_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            backdropsDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("active_gallery_") && file.absolutePath != outFile.absolutePath) {
                    runCatching { file.delete() }
                }
            }
            val palette = extractAdaptivePalette(bitmap, preferDark)
            bitmap.recycle()
            outFile.absolutePath to palette
        }
    }

    suspend fun persistBackdropForSavedTheme(sourcePathOrUri: String?): String? = withContext(Dispatchers.IO) {
        if (sourcePathOrUri.isNullOrBlank()) return@withContext null
        runCatching {
            val target = File(backdropsDir, "saved_${System.currentTimeMillis()}.jpg")
            if (sourcePathOrUri.startsWith("/")) {
                val src = File(sourcePathOrUri)
                if (!src.exists()) return@withContext null
                if (src.parentFile?.absolutePath == backdropsDir.absolutePath && src.name.startsWith("saved_")) {
                    return@withContext src.absolutePath
                }
                src.copyTo(target, overwrite = true)
                return@withContext target.absolutePath
            }
            val uri = Uri.parse(sourcePathOrUri)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            target.absolutePath
        }.getOrNull()
    }

    private fun parseTags(raw: String): List<String> =
        raw.split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private data class HttpResponse(
        val bytes: ByteArray,
        val contentType: String,
        val finalUrl: String
    )

    private fun downloadText(urlString: String): String {
        val bytes = downloadBytes(urlString, maxBytes = 2 * 1024 * 1024)
        return String(bytes, Charsets.UTF_8)
    }

    private fun downloadBytes(urlString: String, maxBytes: Int, referer: String? = null): ByteArray =
        downloadResponse(urlString, maxBytes, referer).bytes

    private fun downloadResponse(urlString: String, maxBytes: Int, referer: String? = null): HttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) KeyCraftKeyboard/1.0")
            setRequestProperty("Accept", "application/json, application/xml, text/xml, text/html, image/*;q=0.9, */*;q=0.8")
            if (!referer.isNullOrBlank()) {
                setRequestProperty("Referer", referer)
            }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code from host")
            val contentType = conn.contentType.orEmpty()
            val finalUrl = conn.url?.toString()?.takeIf { it.startsWith("https://") } ?: urlString
            val bytes = conn.inputStream.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) error("Downloaded file exceeded limit")
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
            HttpResponse(bytes = bytes, contentType = contentType, finalUrl = finalUrl)
        } finally {
            conn.disconnect()
        }
    }

    private fun decodeCrispBitmap(bytes: ByteArray, maxWidth: Int, maxHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun decodeCrispBitmapFromUri(uri: Uri, maxWidth: Int, maxHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    fun extractAdaptivePalette(bitmap: Bitmap, preferDark: Boolean): AdaptivePaletteColors {
        val sample = Bitmap.createScaledBitmap(bitmap, 64, 48, true)
        val hueBins = FloatArray(12)
        val hueSumSin = DoubleArray(12)
        val hueSumCos = DoubleArray(12)
        val counts = IntArray(12)

        var totalR = 0L
        var totalG = 0L
        var totalB = 0L
        var totalLum = 0.0
        var pixelCount = 0

        val hsv = FloatArray(3)
        for (y in 0 until sample.height) {
            for (x in 0 until sample.width) {
                val px = sample.getPixel(x, y)
                val r = AndroidColor.red(px)
                val g = AndroidColor.green(px)
                val b = AndroidColor.blue(px)
                totalR += r
                totalG += g
                totalB += b
                totalLum += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                pixelCount++

                AndroidColor.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                if (sat > 0.18f && v > 0.15f && v < 0.96f) {
                    val bin = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                    val weight = sat * (1f - abs(v - 0.58f) * 0.7f)
                    hueBins[bin] += weight
                    val rad = Math.toRadians(hsv[0].toDouble())
                    hueSumSin[bin] += kotlin.math.sin(rad) * weight
                    hueSumCos[bin] += kotlin.math.cos(rad) * weight
                    counts[bin]++
                }
            }
        }
        if (sample != bitmap) sample.recycle()

        val avgR = (totalR / pixelCount.coerceAtLeast(1)).toInt()
        val avgG = (totalG / pixelCount.coerceAtLeast(1)).toInt()
        val avgB = (totalB / pixelCount.coerceAtLeast(1)).toInt()
        val avgLum = (totalLum / pixelCount.coerceAtLeast(1)).toFloat()

        var bestBin = 0
        var bestWeight = -1f
        for (i in 0 until 12) {
            if (hueBins[i] > bestWeight) {
                bestWeight = hueBins[i]
                bestBin = i
            }
        }

        val dominantHue = if (bestWeight > 0.5f && counts[bestBin] > 0) {
            val angle = Math.toDegrees(kotlin.math.atan2(hueSumSin[bestBin], hueSumCos[bestBin]))
            ((angle + 360.0) % 360.0).toFloat()
        } else {
            val avgHsv = FloatArray(3)
            AndroidColor.RGBToHSV(avgR, avgG, avgB, avgHsv)
            avgHsv[0]
        }

        val isDark = preferDark || avgLum < 0.58f

        val accentColor = if (isDark) {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.58f, 0.88f))
        } else {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.66f, 0.58f))
        }
        val accentLum = (0.299 * AndroidColor.red(accentColor) +
            0.587 * AndroidColor.green(accentColor) +
            0.114 * AndroidColor.blue(accentColor)) / 255.0
        val onAccent = if (accentLum > 0.54) 0xFF14161BL else 0xFFFFFFFFL

        val bgStart = if (isDark) {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.28f, 0.13f))
        } else {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.14f, 0.94f))
        }
        val bgEnd = if (isDark) {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.34f, 0.08f))
        } else {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.18f, 0.88f))
        }

        val keySurface = if (isDark) {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.22f, 0.24f))
        } else {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.06f, 0.98f))
        }
        val specialKey = if (isDark) {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.36f, 0.33f))
        } else {
            AndroidColor.HSVToColor(floatArrayOf(dominantHue, 0.22f, 0.84f))
        }

        val keyText = if (isDark) 0xFFF4F6FAL else 0xFF181B22L
        val keyHint = if (isDark) 0xFFC5CCDAL else 0xFF4B5260L

        val dimAlpha = if (isDark) {
            (0.28f + avgLum * 0.26f).coerceIn(0.28f, 0.52f)
        } else {
            (0.32f + (1f - avgLum) * 0.22f).coerceIn(0.28f, 0.52f)
        }
        val keyOpacity = if (isDark) 0.78f else 0.84f

        return AdaptivePaletteColors(
            isDark = isDark,
            accentArgb = accentColor.toLong() and 0xFFFFFFFFL,
            onAccentArgb = onAccent,
            bgStartArgb = bgStart.toLong() and 0xFFFFFFFFL,
            bgEndArgb = bgEnd.toLong() and 0xFFFFFFFFL,
            keySurfaceArgb = keySurface.toLong() and 0xFFFFFFFFL,
            specialKeyArgb = specialKey.toLong() and 0xFFFFFFFFL,
            keyTextArgb = keyText,
            keyHintArgb = keyHint,
            recommendedDimAlpha = (dimAlpha * 100f).roundToInt() / 100f,
            recommendedKeyOpacity = keyOpacity
        )
    }

    companion object {
        fun sanitizePlaceholders(rawUrl: String): String =
            rawUrl.replace("{tag}", "test")
                .replace("{page}", "1")
                .replace("{api_key}", "key")
                .replace("{user_id}", "uid")

        fun applyAuthParams(rawUrl: String, apiKey: String, userId: String): String {
            var url = rawUrl.trim()
            val cleanKey = apiKey.trim()
            val cleanUid = userId.trim()
            if (cleanKey.isNotEmpty()) {
                val encKey = URLEncoder.encode(cleanKey, "UTF-8")
                if (url.contains("{api_key}")) {
                    url = url.replace("{api_key}", encKey)
                } else if (!url.lowercase().contains("api_key=")) {
                    url += if (url.contains("?")) "&api_key=$encKey" else "?api_key=$encKey"
                }
            }
            if (cleanUid.isNotEmpty()) {
                val encUid = URLEncoder.encode(cleanUid, "UTF-8")
                if (url.contains("{user_id}")) {
                    url = url.replace("{user_id}", encUid)
                } else if (!url.lowercase().contains("user_id=")) {
                    url += if (url.contains("?")) "&user_id=$encUid" else "?user_id=$encUid"
                }
            }
            return url
        }

        fun validateSiteUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return "Enter an HTTPS URL"
            if (!trimmed.startsWith("https://")) return "URL must start with https://"
            val host = runCatching { URI(sanitizePlaceholders(trimmed)).host.orEmpty().lowercase() }.getOrDefault("")
            if (host.isBlank()) return "Enter a valid HTTPS URL"
            return null
        }

        fun decodeBackdropBitmap(context: Context, pathOrUri: String?): Bitmap? {
            if (pathOrUri.isNullOrBlank()) return null
            return runCatching {
                if (pathOrUri.startsWith("/")) {
                    val file = File(pathOrUri)
                    if (!file.exists()) return null
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    val uri = Uri.parse(pathOrUri)
                    if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                        BitmapFactory.decodeFile(uri.path)
                    } else {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                }
            }.getOrNull()
        }
    }
}
