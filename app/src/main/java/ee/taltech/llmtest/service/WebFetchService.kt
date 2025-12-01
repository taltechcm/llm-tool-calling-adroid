package ee.taltech.llmtest.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

/**
 * Service for fetching and parsing web content from URLs
 */
class WebFetchService {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    
    companion object {
        private const val MAX_CONTENT_LENGTH = 8000 // Characters to avoid overwhelming LLM context
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
    
    /**
     * Fetch and extract readable text content from a URL
     * 
     * @param url The URL to fetch content from
     * @return Result containing the extracted text or an error
     */
    suspend fun fetchContent(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Validate URL
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return@withContext Result.failure(
                    Exception("Invalid URL: must start with http:// or https://")
                )
            }
            
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.5")
                .get()
                .build()
            
            val response = client.newCall(request).execute()
            
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    Exception("HTTP error ${response.code}: ${response.message}")
                )
            }
            
            val html = response.body?.string()
            
            if (html.isNullOrBlank()) {
                return@withContext Result.failure(Exception("Empty response from server"))
            }
            
            // Parse HTML and extract text using Jsoup
            val extractedText = extractTextFromHtml(html, url)
            
            Result.success(extractedText)
            
        } catch (e: Exception) {
            Result.failure(Exception("Failed to fetch content: ${e.message}"))
        }
    }
    
    /**
     * Extract readable text from HTML content
     */
    private fun extractTextFromHtml(html: String, url: String): String {
        val doc = Jsoup.parse(html)
        doc.setBaseUri(url)
        
        // Remove non-content elements
        doc.select("script, style, nav, footer, header, aside, iframe, noscript, form, button, input, select, textarea").remove()
        doc.select("[hidden], [style*=display:none], [style*=visibility:hidden]").remove()
        doc.select(".advertisement, .ad, .ads, .sidebar, .menu, .navigation, .nav, .footer, .header").remove()
        
        // Get the title
        val title = doc.title().takeIf { it.isNotBlank() } ?: "Untitled"
        
        // Try to find the main content
        val mainContent = doc.selectFirst("article, main, [role=main], .content, .post, .article, #content, #main")
        
        val bodyText = if (mainContent != null) {
            mainContent.text()
        } else {
            // Fall back to body text
            doc.body()?.text() ?: ""
        }
        
        // Clean up the text
        val cleanedText = bodyText
            .replace(Regex("\\s+"), " ")
            .trim()
        
        // Build the result with title
        val result = buildString {
            appendLine("Title: $title")
            appendLine()
            appendLine("Content:")
            append(cleanedText)
        }
        
        // Truncate if too long
        return if (result.length > MAX_CONTENT_LENGTH) {
            result.take(MAX_CONTENT_LENGTH) + "\n\n...[Content truncated due to length]"
        } else {
            result
        }
    }
}