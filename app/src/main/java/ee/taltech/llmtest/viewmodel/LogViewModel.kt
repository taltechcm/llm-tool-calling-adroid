package ee.taltech.llmtest.viewmodel

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import ee.taltech.llmtest.data.models.ApiLogEntry
import ee.taltech.llmtest.data.repository.ApiLogRepository

/**
 * ViewModel for managing log viewer UI state
 * Tracks which sections are expanded for each log entry
 */
class LogViewModel : ViewModel() {
    
    /**
     * Get the list of all log entries
     */
    val logs: List<ApiLogEntry>
        get() = ApiLogRepository.logs
    
    /**
     * Track which sections are expanded for each log entry
     * Key: logId, Value: Set of expanded section names
     */
    private val _expandedSections = mutableStateMapOf<String, Set<String>>()
    
    /**
     * Check if a specific section is expanded for a log entry
     */
    fun isExpanded(logId: String, section: String): Boolean {
        return _expandedSections[logId]?.contains(section) == true
    }
    
    /**
     * Toggle the expansion state of a section
     */
    fun toggleSection(logId: String, section: String) {
        val current = _expandedSections[logId] ?: emptySet()
        _expandedSections[logId] = if (current.contains(section)) {
            current - section
        } else {
            current + section
        }
    }
    
    /**
     * Expand a specific section
     */
    fun expandSection(logId: String, section: String) {
        val current = _expandedSections[logId] ?: emptySet()
        _expandedSections[logId] = current + section
    }
    
    /**
     * Collapse a specific section
     */
    fun collapseSection(logId: String, section: String) {
        val current = _expandedSections[logId] ?: emptySet()
        _expandedSections[logId] = current - section
    }
    
    /**
     * Expand all sections for a log entry
     */
    fun expandAll(logId: String) {
        _expandedSections[logId] = ALL_SECTIONS
    }
    
    /**
     * Collapse all sections for a log entry
     */
    fun collapseAll(logId: String) {
        _expandedSections[logId] = emptySet()
    }
    
    /**
     * Clear all logs
     */
    fun clearLogs() {
        ApiLogRepository.clearLogs()
        _expandedSections.clear()
    }
    
    /**
     * Get the number of logs
     */
    fun getLogCount(): Int = ApiLogRepository.getLogCount()
    
    companion object {
        // Section identifiers
        const val SECTION_MESSAGES = "messages"
        const val SECTION_TOOLS = "tools"
        const val SECTION_TOOL_CALLS = "tool_calls"
        const val SECTION_RESPONSE = "response"
        const val SECTION_METADATA = "metadata"
        const val SECTION_RAW_REQUEST = "raw_request"
        const val SECTION_RAW_RESPONSE = "raw_response"
        
        val ALL_SECTIONS = setOf(
            SECTION_MESSAGES,
            SECTION_TOOLS,
            SECTION_TOOL_CALLS,
            SECTION_RESPONSE,
            SECTION_METADATA,
            SECTION_RAW_REQUEST,
            SECTION_RAW_RESPONSE
        )
    }
}