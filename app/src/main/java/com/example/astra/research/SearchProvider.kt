package com.example.astra.research

import com.example.astra.security.PromptGuard
import com.example.astra.security.SecureVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

data class WebSource(
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String,
    val accessible: Boolean = true,
    val errorNote: String = ""
)

class SearchProvider(private val vault: SecureVault) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun hasBraveKey(): Boolean = vault.hasSecret(SecureVault.SLOT_BRAVE_SEARCH)
    fun hasGoogleSearchKey(): Boolean =
        vault.hasSecret(SecureVault.SLOT_GOOGLE_SEARCH) && vault.hasSecret(SecureVault.SLOT_GOOGLE_CX)

    suspend fun searchBrave(query: String, count: Int = 6): Result<List<WebSource>> = withContext(Dispatchers.IO) {
        val key = vault.getSecret(SecureVault.SLOT_BRAVE_SEARCH)
            ?: return@withContext Result.failure(IllegalStateException("Brave Search API key not configured."))
        val url = "https://api.search.brave.com/res/v1/web/search".toHttpUrlOrNull()!!
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("count", count.coerceIn(1, 10).toString())
            .build()
        try {
            val req = Request.Builder()
                .url(url)
                .addHeader("X-Subscription-Token", key)
                .addHeader("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Brave Search HTTP ${resp.code}: ${body.take(180)}"))
                }
                val results = JSONObject(body).optJSONObject("web")?.optJSONArray("results")
                val list = mutableListOf<WebSource>()
                if (results != null) {
                    for (i in 0 until results.length()) {
                        val obj = results.getJSONObject(i)
                        val link = obj.optString("url")
                        list.add(
                            WebSource(
                                title = obj.optString("title", link),
                                url = link,
                                domain = extractDomain(link),
                                snippet = stripHtml(obj.optString("description", ""))
                            )
                        )
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchGoogleCse(query: String, count: Int = 6): Result<List<WebSource>> = withContext(Dispatchers.IO) {
        val key = vault.getSecret(SecureVault.SLOT_GOOGLE_SEARCH)
        val cx = vault.getSecret(SecureVault.SLOT_GOOGLE_CX)
        if (key.isNullOrBlank() || cx.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Google Programmable Search key and CX ID are required."))
        }
        val url = "https://www.googleapis.com/customsearch/v1".toHttpUrlOrNull()!!
            .newBuilder()
            .addQueryParameter("key", key)
            .addQueryParameter("cx", cx)
            .addQueryParameter("q", query)
            .addQueryParameter("num", count.coerceIn(1, 10).toString())
            .build()
        try {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Google Search HTTP ${resp.code}: ${body.take(180)}"))
                }
                val items = JSONObject(body).optJSONArray("items")
                val list = mutableListOf<WebSource>()
                if (items != null) {
                    for (i in 0 until items.length()) {
                        val obj = items.getJSONObject(i)
                        val link = obj.optString("link")
                        list.add(
                            WebSource(
                                title = obj.optString("title", link),
                                url = link,
                                domain = extractDomain(link),
                                snippet = obj.optString("snippet", "")
                            )
                        )
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPublicWebpage(rawUrl: String): WebSource = withContext(Dispatchers.IO) {
        val validated = PromptGuard.validatePublicHttpUrl(rawUrl)
        if (validated.isFailure) {
            return@withContext WebSource(
                title = rawUrl,
                url = rawUrl,
                domain = extractDomain(rawUrl),
                snippet = "",
                accessible = false,
                errorNote = validated.exceptionOrNull()?.message ?: "Invalid URL"
            )
        }
        val safeUrl = validated.getOrThrow()
        try {
            val req = Request.Builder()
                .url(safeUrl)
                .addHeader("User-Agent", "ASTRA-Research/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext WebSource(
                        title = safeUrl,
                        url = safeUrl,
                        domain = extractDomain(safeUrl),
                        snippet = "",
                        accessible = false,
                        errorNote = "HTTP ${resp.code} — page could not be accessed."
                    )
                }
                val html = resp.body?.string().orEmpty().take(120_000)
                val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(html)?.groupValues?.get(1)?.let { stripHtml(it).trim() }.orEmpty()
                    .ifBlank { extractDomain(safeUrl) }
                val text = extractReadableText(html).take(6000)
                WebSource(
                    title = title,
                    url = safeUrl,
                    domain = extractDomain(safeUrl),
                    snippet = text,
                    accessible = text.isNotBlank(),
                    errorNote = if (text.isBlank()) "No readable text found." else ""
                )
            }
        } catch (e: Exception) {
            WebSource(
                title = safeUrl,
                url = safeUrl,
                domain = extractDomain(safeUrl),
                snippet = "",
                accessible = false,
                errorNote = e.localizedMessage ?: "Network error"
            )
        }
    }

    private fun extractDomain(url: String): String = try {
        URI(url).host?.removePrefix("www.").orEmpty().ifBlank { url }
    } catch (_: Exception) {
        url.take(40)
    }

    private fun extractReadableText(html: String): String {
        val noScripts = html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<noscript[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
        return stripHtml(noScripts)
    }

    private fun stripHtml(input: String): String =
        input
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
