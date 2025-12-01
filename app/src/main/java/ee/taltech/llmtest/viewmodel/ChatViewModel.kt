package ee.taltech.llmtest.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ee.taltech.llmtest.data.models.ChatMessage
import ee.taltech.llmtest.service.LLMService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel for managing chat UI state and LLM interactions
 * Supports tool calling for extended capabilities like fetching web content
 */
class ChatViewModel : ViewModel() {
    
    private val llmService = LLMService()
    
    /**
     * The conversation history (without system prompt)
     */
    private val _conversationHistory = mutableStateListOf<ChatMessage>()
    
    /**
     * The current user input text
     */
    var inputText by mutableStateOf("")
        private set
    
    /**
     * The LLM response text displayed in the output area
     */
    var outputText by mutableStateOf("")
        private set
    
    /**
     * Whether an API request is in progress
     */
    var isLoading by mutableStateOf(false)
        private set
    
    /**
     * Status message for tool execution (e.g., "Fetching web content...")
     */
    var toolStatus by mutableStateOf<String?>(null)
        private set
    
    /**
     * Error message if the last request failed
     */
    var errorMessage by mutableStateOf<String?>(null)
        private set
    
    /**
     * Whether tool calling is enabled
     */
    var toolsEnabled by mutableStateOf(true)
        private set
    
    /**
     * Update the user input text
     */
    fun onInputChange(newText: String) {
        inputText = newText
    }
    
    /**
     * Toggle tool calling on/off
     */
    fun toggleTools() {
        toolsEnabled = !toolsEnabled
    }
    
    /**
     * Send the current input to the LLM and update the output
     * Uses tool calling if enabled
     */
    fun sendMessage() {
        if (inputText.isBlank() || isLoading) return
        
        val messageToSend = inputText
        inputText = "" // Clear input immediately
        isLoading = true
        errorMessage = null
        toolStatus = null
        
        viewModelScope.launch {
            if (toolsEnabled) {
                sendMessageWithTools(messageToSend)
            } else {
                sendSimpleMessage(messageToSend)
            }
            
            isLoading = false
            toolStatus = null
        }
    }
    
    /**
     * Send message with tool support
     */
    private suspend fun sendMessageWithTools(userMessage: String) {
        // Add the user message to conversation history
        _conversationHistory.add(ChatMessage.user(userMessage))
        
        val result = llmService.sendMessageWithTools(
            messages = _conversationHistory.toList(),
            onToolExecution = { status ->
                // Update tool status on main thread
                viewModelScope.launch {
                    withContext(Dispatchers.Main) {
                        toolStatus = status
                    }
                }
            }
        )
        
        result.fold(
            onSuccess = { toolCallResult ->
                outputText = toolCallResult.response
                
                // Update conversation history with tool interactions
                // Only keep non-system messages
                _conversationHistory.clear()
                _conversationHistory.addAll(
                    toolCallResult.conversationHistory.filter { it.role != "system" }
                )
            },
            onFailure = { exception ->
                errorMessage = exception.message ?: "Unknown error occurred"
                outputText = "Error: ${errorMessage}"
            }
        )
    }
    
    /**
     * Send a simple message without tools
     */
    private suspend fun sendSimpleMessage(userMessage: String) {
        val result = llmService.sendMessage(userMessage)
        
        result.fold(
            onSuccess = { response ->
                outputText = response
            },
            onFailure = { exception ->
                errorMessage = exception.message ?: "Unknown error occurred"
                outputText = "Error: ${errorMessage}"
            }
        )
    }
    
    /**
     * Clear the conversation history and start fresh
     */
    fun clearConversation() {
        _conversationHistory.clear()
        outputText = ""
        errorMessage = null
        toolStatus = null
    }
    
    /**
     * Clear the error message
     */
    fun clearError() {
        errorMessage = null
    }
}