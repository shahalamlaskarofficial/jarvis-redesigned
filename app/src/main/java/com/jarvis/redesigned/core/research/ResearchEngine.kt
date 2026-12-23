package com.jarvis.redesigned.core.research

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class NewsHeadline(val title: String, val source: String, val link: String)

object HtmlTextExtractor {
    private val scriptStyleRegex = Regex("<(script|style|noscript)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val titleRegex = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")

    fun extractTitle(html: String): String {
        val raw = titleRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
        return whitespaceRegex.replace(decodeEntities(raw), " ").trim()
    }

    fun extractReadableText(html: String, maxChars: Int = 3200): String {
        val noScripts = scriptStyleRegex.replace(html, " ")
        val stripped = tagRegex.replace(noScripts, " ")
        return whitespaceRegex.replace(decodeEntities(stripped), " ").trim().take(maxChars)
    }

    private fun decodeEntities(s: String): String = s
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
}

@Singleton
class ResearchEngine @Inject constructor(
    private val httpClient: OkHttpClient
) {
    suspend fun deepResearch(topic: String): String = withContext(Dispatchers.IO) {
        val clean = topic.trim()
        if (clean.isEmpty()) return@withContext "Enter a topic to research."

        val wikiDeferred = async { fetchWikipediaSummary(clean) }
        val ddgDeferred = async { fetchDuckDuckGoSummary(clean) }
        val wiki = wikiDeferred.await()
        val ddg = ddgDeferred.await()

        buildString {
            appendLine("Deep Research Report: \"$clean\"")
            appendLine()
            if (wiki != null) {
                appendLine("• Encyclopedia Summary (Wikipedia):")
                appendLine(wiki)
                appendLine()
            }
            if (ddg != null) {
                appendLine("• Quick Knowledge Graph (DuckDuckGo):")
                appendLine(ddg)
                appendLine()
            }
            if (wiki == null && ddg == null) {
                append("No instant encyclopedia entry matched \"$clean\". Try a shorter keyword or enable Gemini Cloud AI.")
            }
        }.trim()
    }

    suspend fun analyzeWebsite(rawUrl: String): String = withContext(Dispatchers.IO) {
        val url = rawUrl.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        if (!url.startsWith("https://")) return@withContext "For security, Website Analysis only connects to HTTPS URLs."
        try {
            val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 15) JARVIS-Redesigned/5.0").build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext "Website returned HTTP ${resp.code} for $url."
                val html = resp.body?.string().orEmpty().take(180_000)
                val title = HtmlTextExtractor.extractTitle(html).ifBlank { url }
                val body = HtmlTextExtractor.extractReadableText(html, maxChars = 1400)
                val wordCount = body.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                buildString {
                    appendLine("Website Analysis: $title")
                    appendLine("URL: $url · Extracted ~$wordCount readable words")
                    appendLine()
                    append(body.ifBlank { "No readable text found (site may require JavaScript rendering)." })
                }.trim()
            }
        } catch (e: Exception) {
            "Website analysis failed: ${e.localizedMessage ?: "network error"}"
        }
    }

    suspend fun verifyInformation(claim: String): String = withContext(Dispatchers.IO) {
        val research = deepResearch(claim)
        buildString {
            appendLine("Information Verification Check")
            appendLine("Claim: \"$claim\"")
            appendLine()
            appendLine(research)
            appendLine()
            append("Verification Note: Cross-referenced against free open knowledge endpoints. For breaking claims, check primary citations or Cloud AI.")
        }.trim()
    }

    suspend fun fetchLiveNews(topic: String = "technology"): List<NewsHeadline> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(topic.trim().ifBlank { "technology" }, "UTF-8")
        val rssUrl = "https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:en"
        try {
            val req = Request.Builder().url(rssUrl).header("User-Agent", "JARVIS-Redesigned/5.0").build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                parseRssItems(resp.body?.string().orEmpty(), limit = 8)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseRssItems(xml: String, limit: Int): List<NewsHeadline> {
        val items = mutableListOf<NewsHeadline>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xml))
            var insideItem = false
            var title = ""
            var link = ""
            var source = "News"
            var currentTag = ""
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && items.size < limit) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty()
                        if (currentTag == "item") { insideItem = true; title = ""; link = ""; source = "News" }
                    }
                    XmlPullParser.TEXT -> if (insideItem) {
                        val text = parser.text.orEmpty().trim()
                        when (currentTag) {
                            "title" -> if (text.isNotEmpty()) title += text
                            "link" -> if (text.isNotEmpty()) link += text
                            "source" -> if (text.isNotEmpty()) source = text
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && insideItem) {
                            if (title.isNotBlank()) items.add(NewsHeadline(title, source, link))
                            insideItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        return items
    }

    private fun fetchWikipediaSummary(topic: String): String? = runCatching {
        val slug = URLEncoder.encode(topic.replace(" ", "_"), "UTF-8")
        val req = Request.Builder().url("https://en.wikipedia.org/api/rest_v1/page/summary/$slug").header("User-Agent", "JARVIS-Redesigned/5.0").build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            JSONObject(resp.body?.string().orEmpty()).optString("extract").trim().takeIf { it.isNotBlank() }?.take(900)
        }
    }.getOrNull()

    private fun fetchDuckDuckGoSummary(topic: String): String? = runCatching {
        val q = URLEncoder.encode(topic, "UTF-8")
        val req = Request.Builder().url("https://api.duckduckgo.com/?q=$q&format=json&no_html=1&skip_disambig=1").header("User-Agent", "JARVIS-Redesigned/5.0").build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val json = JSONObject(resp.body?.string().orEmpty())
            val abs = json.optString("AbstractText").trim()
            if (abs.isNotBlank()) return@runCatching abs.take(700)
            json.optJSONArray("RelatedTopics")?.optJSONObject(0)?.optString("Text").orEmpty().trim().takeIf { it.isNotBlank() }?.take(500)
        }
    }.getOrNull()
}
