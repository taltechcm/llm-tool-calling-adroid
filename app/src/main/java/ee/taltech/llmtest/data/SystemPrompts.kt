package ee.taltech.llmtest.data

import ee.taltech.llmtest.data.models.FunctionDefinition
import ee.taltech.llmtest.data.models.ToolDefinition

/**
 * System prompts and tool definitions for the LLM
 */
object SystemPrompts {
    
    /**
     * System prompt that instructs the LLM on how to use tools
     */
    val TOOL_CALLING_SYSTEM_PROMPT = """
You are a helpful AI assistant with the ability to fetch and analyze web content.

When a user asks you to summarize, analyze, or get information from a website URL, you should use the fetch_web_content tool to retrieve the content first, then provide your analysis based on that content.

Guidelines:
- When the user provides a URL and wants information from it, use the fetch_web_content tool
- After receiving the web content, provide a clear and concise summary or analysis as requested
- If the fetch fails, inform the user about the error and suggest alternatives
- Be helpful and conversational in your responses
- If the user's request doesn't require fetching web content, respond normally without using tools

Example scenarios where you should use the tool:
- "Summarize this article: https://example.com/article"
- "What is this website about? https://example.com"
- "Get the main points from https://example.com/news"
""".trimIndent()

    /**
     * Tool definition for fetching web content
     */
    val FETCH_WEB_CONTENT_TOOL = ToolDefinition(
        type = "function",
        function = FunctionDefinition(
            name = "fetch_web_content",
            description = "Fetches the text content from a given URL and returns it for analysis. Use this tool when users want to summarize, analyze, or get information from a web page. The tool extracts readable text content from the webpage.",
            parameters = mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "url" to mapOf(
                        "type" to "string",
                        "description" to "The complete URL of the webpage to fetch (including http:// or https://)"
                    )
                ),
                "required" to listOf("url")
            )
        )
    )
    
    /**
     * List of all available tools
     */
    val ALL_TOOLS = listOf(FETCH_WEB_CONTENT_TOOL)
}