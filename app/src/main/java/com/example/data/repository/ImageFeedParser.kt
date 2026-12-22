package com.example.data.repository

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URI

/**
 * Generic parser that extracts HTTPS image URLs from JSON APIs, XML/RSS/Atom feeds,
 * or standard HTML pages returned by user-configured endpoints.
 */
object ImageFeedParser {

    private val priorityJsonKeys = listOf(
        "file_url", "large_file_url", "sample_url", "jpeg_url", "png_url",
        "image_url", "full", "original", "large", "url", "image", "src", "download_url", "href"
    )

    private val lowPriorityKeyTokens = listOf("preview", "thumb", "avatar", "icon", "favicon", "badge", "logo")

    private val priorityXmlAttrs = listOf(
        "file_url", "large_file_url", "sample_url", "jpeg_url", "png_url",
        "image_url", "url", "href", "src"
    )

    private val priorityXmlTags = setOf(
        "file_url", "large_file_url", "sample_url", "jpeg_url", "png_url",
        "image_url", "image", "url", "enclosure", "content"
    )

    private val metaImageRegex = Regex(
        """<meta[^>]+(?:property|name)\s*=\s*["'](?:og:image|og:image:secure_url|twitter:image)["'][^>]+content\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val metaImageRevRegex = Regex(
        """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["'](?:og:image|og:image:secure_url|twitter:image)["']""",
        RegexOption.IGNORE_CASE
    )
    private val imgSrcRegex = Regex(
        """<img[^>]+(?:data-original|data-src|src)\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val hrefImageRegex = Regex(
        """href\s*=\s*["']([^"']+\.(?:jpe?g|png|webp)(?:\?[^"']*)?)["']""",
        RegexOption.IGNORE_CASE
    )

    fun extractImageUrls(
        body: String,
        contentType: String,
        baseUrl: String,
        dotPathHint: String = "",
        maxCount: Int = 36
    ): List<String> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return emptyList()

        val lowerCt = contentType.lowercase()
        val parsed = when {
            lowerCt.contains("json") || trimmed.startsWith("{") || trimmed.startsWith("[") ->
                runCatching { parseJsonUrls(trimmed, baseUrl, dotPathHint, maxCount) }.getOrDefault(emptyList())
            lowerCt.contains("xml") || lowerCt.contains("rss") || lowerCt.contains("atom") ||
                (trimmed.startsWith("<?xml") || (trimmed.startsWith("<") && !trimmed.lowercase().startsWith("<!doctype html") && !trimmed.lowercase().startsWith("<html"))) ->
                runCatching { parseXmlUrls(trimmed, baseUrl, maxCount) }.getOrDefault(emptyList())
                    .ifEmpty { parseHtmlUrls(trimmed, baseUrl, maxCount) }
            else -> parseHtmlUrls(trimmed, baseUrl, maxCount)
        }
        return parsed.distinct().take(maxCount)
    }

    fun resolveHttpsUrl(raw: String, baseUrl: String): String? {
        val cleaned = raw.trim()
            .replace("&amp;", "&")
            .replace("\\/", "/")
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("data:") || cleaned.startsWith("javascript:") || cleaned.startsWith("blob:")) {
            return null
        }
        val candidate = when {
            cleaned.startsWith("https://") -> cleaned
            cleaned.startsWith("//") -> "https:$cleaned"
            cleaned.startsWith("http://") -> "https://${cleaned.removePrefix("http://")}"
            else -> runCatching { URI(baseUrl).resolve(cleaned).toString() }.getOrNull() ?: return null
        }
        if (!candidate.startsWith("https://")) return null
        val host = runCatching { URI(candidate).host.orEmpty() }.getOrDefault("")
        return candidate.takeIf { host.isNotBlank() }
    }

    fun looksLikeImageUrl(url: String): Boolean {
        val lower = url.lowercase()
        val path = lower.substringBefore('?').substringBefore('#')
        val query = lower.substringAfter('?', "")
        if (path.endsWith(".gif") || path.endsWith(".webm") || path.endsWith(".mp4") ||
            path.endsWith(".svg") || path.endsWith(".ico") || path.endsWith(".css") ||
            path.endsWith(".js") || path.endsWith(".html") || path.endsWith(".php")
        ) {
            // Allow php/script endpoints only if they explicitly carry an image format parameter
            val hasImgParam = query.contains("format=jpg") || query.contains("format=jpeg") ||
                query.contains("format=png") || query.contains("format=webp") ||
                query.contains("fm=jpg") || query.contains("fm=png") || query.contains("fm=webp")
            return hasImgParam
        }
        if (path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(".webp")) {
            return true
        }
        return query.contains("format=jpg") || query.contains("format=jpeg") ||
            query.contains("format=png") || query.contains("format=webp") ||
            query.contains("fm=jpg") || query.contains("fm=png") || query.contains("fm=webp")
    }

    private fun parseJsonUrls(
        body: String,
        baseUrl: String,
        dotPathHint: String,
        maxCount: Int
    ): List<String> {
        val root: Any = if (body.startsWith("[")) JSONArray(body) else JSONObject(body)
        val primary = mutableListOf<String>()
        val fallback = mutableListOf<String>()

        val hint = dotPathHint.trim()
        if (hint.isNotEmpty()) {
            collectByDotPath(root, hint, baseUrl, primary, maxCount)
        }
        if (primary.isEmpty()) {
            collectFromJsonNode(root, baseUrl, primary, fallback, maxCount)
        }
        return if (primary.isNotEmpty()) primary else fallback
    }

    private fun collectByDotPath(
        root: Any,
        path: String,
        baseUrl: String,
        out: MutableList<String>,
        maxCount: Int
    ) {
        val tokens = path.split(".").filter { it.isNotBlank() }

        fun walk(node: Any?, index: Int) {
            if (node == null || out.size >= maxCount) return
            if (index >= tokens.size) {
                if (node is String) {
                    resolveHttpsUrl(node, baseUrl)?.takeIf { looksLikeImageUrl(it) }?.let { out.add(it) }
                }
                return
            }
            val token = tokens[index]
            val bracketIdx = token.indexOf('[')
            if (bracketIdx >= 0 && token.endsWith("]")) {
                val key = token.substring(0, bracketIdx)
                val idxStr = token.substring(bracketIdx + 1, token.length - 1)
                val container = if (key.isNotEmpty() && node is JSONObject) node.opt(key) else node
                if (container is JSONArray) {
                    if (idxStr == "*" || idxStr.isEmpty()) {
                        for (i in 0 until container.length().coerceAtMost(maxCount * 2)) {
                            walk(container.opt(i), index + 1)
                        }
                    } else {
                        val idx = idxStr.toIntOrNull()
                        if (idx != null) walk(container.opt(idx), index + 1)
                    }
                }
            } else {
                when (node) {
                    is JSONObject -> walk(node.opt(token), index + 1)
                    is JSONArray -> {
                        val asIdx = token.toIntOrNull()
                        if (asIdx != null) {
                            walk(node.opt(asIdx), index + 1)
                        } else {
                            // Automatically traverse arrays when dot-path crosses an array field
                            for (i in 0 until node.length().coerceAtMost(maxCount * 2)) {
                                walk(node.opt(i), index)
                            }
                        }
                    }
                }
            }
        }

        walk(root, 0)
    }

    private fun collectFromJsonNode(
        node: Any?,
        baseUrl: String,
        primary: MutableList<String>,
        fallback: MutableList<String>,
        maxCount: Int
    ) {
        if (node == null || primary.size >= maxCount) return
        when (node) {
            is JSONObject -> {
                for (k in priorityJsonKeys) {
                    val v = node.opt(k)
                    if (v is String) {
                        val resolved = resolveHttpsUrl(v, baseUrl)
                        if (resolved != null && looksLikeImageUrl(resolved)) {
                            val target = if (lowPriorityKeyTokens.any { k.lowercase().contains(it) }) fallback else primary
                            target.add(resolved)
                            if (primary.size >= maxCount) return
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && primary.size < maxCount) {
                    val k = keys.next()
                    val v = node.opt(k)
                    if (v is JSONObject || v is JSONArray) {
                        collectFromJsonNode(v, baseUrl, primary, fallback, maxCount)
                    } else if (v is String && k !in priorityJsonKeys) {
                        val resolved = resolveHttpsUrl(v, baseUrl)
                        if (resolved != null && looksLikeImageUrl(resolved)) {
                            val isLow = lowPriorityKeyTokens.any { k.lowercase().contains(it) || resolved.lowercase().contains("/$it") }
                            if (isLow) {
                                if (fallback.size < maxCount) fallback.add(resolved)
                            } else {
                                primary.add(resolved)
                            }
                        }
                    }
                }
            }
            is JSONArray -> {
                val limit = node.length().coerceAtMost(80)
                for (i in 0 until limit) {
                    if (primary.size >= maxCount) return
                    collectFromJsonNode(node.opt(i), baseUrl, primary, fallback, maxCount)
                }
            }
        }
    }

    private fun parseXmlUrls(body: String, baseUrl: String, maxCount: Int): List<String> {
        val primary = mutableListOf<String>()
        val fallback = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(body))

        var currentTag = ""
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && primary.size < maxCount) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    for (i in 0 until parser.attributeCount) {
                        val attrName = parser.getAttributeName(i).orEmpty().lowercase()
                        val attrVal = parser.getAttributeValue(i).orEmpty()
                        if (attrVal.isBlank()) continue
                        val resolved = resolveHttpsUrl(attrVal, baseUrl) ?: continue
                        if (!looksLikeImageUrl(resolved)) continue
                        val isLow = lowPriorityKeyTokens.any { attrName.contains(it) }
                        if (attrName in priorityXmlAttrs && !isLow) {
                            primary.add(resolved)
                        } else if (fallback.size < maxCount) {
                            fallback.add(resolved)
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text.orEmpty().trim()
                    if (text.isNotEmpty() && (currentTag in priorityXmlTags || text.startsWith("https://") || text.startsWith("//"))) {
                        val resolved = resolveHttpsUrl(text, baseUrl)
                        if (resolved != null && looksLikeImageUrl(resolved)) {
                            val isLow = lowPriorityKeyTokens.any { currentTag.contains(it) }
                            if (isLow) {
                                if (fallback.size < maxCount) fallback.add(resolved)
                            } else {
                                primary.add(resolved)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> currentTag = ""
            }
            eventType = parser.next()
        }
        return if (primary.isNotEmpty()) primary else fallback
    }

    private fun parseHtmlUrls(body: String, baseUrl: String, maxCount: Int): List<String> {
        val primary = mutableListOf<String>()
        val fallback = mutableListOf<String>()

        fun addCandidate(raw: String, isMeta: Boolean) {
            val resolved = resolveHttpsUrl(raw, baseUrl) ?: return
            if (!looksLikeImageUrl(resolved)) return
            val lower = resolved.lowercase()
            val isTinyAsset = lowPriorityKeyTokens.any { lower.contains(it) } || lower.contains("sprite") || lower.contains("banner-ad")
            if (isMeta || !isTinyAsset) {
                if (primary.size < maxCount) primary.add(resolved)
            } else if (fallback.size < maxCount) {
                fallback.add(resolved)
            }
        }

        metaImageRegex.findAll(body).forEach { addCandidate(it.groupValues[1], isMeta = true) }
        metaImageRevRegex.findAll(body).forEach { addCandidate(it.groupValues[1], isMeta = true) }
        hrefImageRegex.findAll(body).forEach { addCandidate(it.groupValues[1], isMeta = false) }
        imgSrcRegex.findAll(body).forEach { addCandidate(it.groupValues[1], isMeta = false) }

        return if (primary.isNotEmpty()) primary else fallback
    }
}
