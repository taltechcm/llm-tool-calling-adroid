package ee.taltech.llmtest.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ee.taltech.llmtest.data.models.ApiLogEntry
import ee.taltech.llmtest.data.models.ChatMessage
import ee.taltech.llmtest.data.models.ToolCall
import ee.taltech.llmtest.data.models.ToolDefinition
import ee.taltech.llmtest.viewmodel.LogViewModel

/**
 * Card component displaying a single API log entry with expandable sections
 */
@Composable
fun LogEntryCard(
    entry: ApiLogEntry,
    viewModel: LogViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isSuccess) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header row with timestamp, status icons, and duration
            LogEntryHeader(entry)
            
            // Model name
            Text(
                text = entry.request.model,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            // User message preview
            Text(
                text = entry.userMessagePreview,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            
            // Messages section
            ExpandableSection(
                title = "Messages",
                isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_MESSAGES),
                onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_MESSAGES) },
                badge = entry.messageCount.toString()
            ) {
                MessagesContent(messages = entry.request.messages)
            }
            
            // Tools section - if tools were provided
            if (entry.toolCount > 0) {
                ExpandableSection(
                    title = "Tools Defined",
                    isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_TOOLS),
                    onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_TOOLS) },
                    badge = entry.toolCount.toString()
                ) {
                    ToolsContent(tools = entry.request.tools!!)
                }
            }
            
            // Tool Calls section - if there are tool calls in response
            entry.toolCalls?.let { toolCalls ->
                if (toolCalls.isNotEmpty()) {
                    ExpandableSection(
                        title = "Tool Calls",
                        isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_TOOL_CALLS),
                        onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_TOOL_CALLS) },
                        badge = toolCalls.size.toString()
                    ) {
                        ToolCallsContent(toolCalls = toolCalls)
                    }
                }
            }
            
            // Response section
            entry.responseContent?.let { content ->
                if (content.isNotEmpty()) {
                    ExpandableSection(
                        title = "Response Content",
                        isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_RESPONSE),
                        onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_RESPONSE) }
                    ) {
                        SelectionContainer {
                            Text(
                                text = content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            
            // Metadata section - token usage, etc.
            ExpandableSection(
                title = "Metadata",
                isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_METADATA),
                onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_METADATA) }
            ) {
                MetadataContent(entry = entry)
            }
            
            // Raw JSON sections
            ExpandableSection(
                title = "Raw Request JSON",
                isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_RAW_REQUEST),
                onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_RAW_REQUEST) }
            ) {
                RawJsonContent(json = entry.requestJson)
            }
            
            entry.responseJson?.let { json ->
                ExpandableSection(
                    title = "Raw Response JSON",
                    isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_RAW_RESPONSE),
                    onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_RAW_RESPONSE) }
                ) {
                    RawJsonContent(json = json)
                }
            }
            
            // Error display
            entry.error?.let { error ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Error: $error",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Header row showing timestamp, status, and duration
 */
@Composable
private fun LogEntryHeader(entry: ApiLogEntry) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Status icon
            Icon(
                imageVector = if (entry.isSuccess) Icons.Default.Check else Icons.Default.Close,
                contentDescription = if (entry.isSuccess) "Success" else "Error",
                modifier = Modifier.size(16.dp),
                tint = if (entry.isSuccess) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = entry.formattedTimestamp,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (entry.hasToolCalls) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = "Tool calls",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = "${entry.durationMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Display messages in the conversation
 */
@Composable
private fun MessagesContent(messages: List<ChatMessage>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        messages.forEach { message ->
            MessageItem(message)
        }
    }
}

/**
 * Single message item
 */
@Composable
private fun MessageItem(message: ChatMessage) {
    Column {
        // Role badge with color
        val (roleColor, roleEmoji) = when (message.role) {
            "system" -> MaterialTheme.colorScheme.tertiary to "⚙️"
            "user" -> MaterialTheme.colorScheme.primary to "👤"
            "assistant" -> MaterialTheme.colorScheme.secondary to "🤖"
            "tool" -> MaterialTheme.colorScheme.outline to "🔧"
            else -> MaterialTheme.colorScheme.onSurface to "❓"
        }
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$roleEmoji ${message.role}",
                style = MaterialTheme.typography.labelMedium,
                color = roleColor,
                fontWeight = FontWeight.Bold
            )
            
            // Show tool call info for assistant with tool calls
            message.toolCalls?.let { toolCalls ->
                if (toolCalls.isNotEmpty()) {
                    Text(
                        text = " (${toolCalls.size} tool calls)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // Show tool call ID for tool responses
            message.toolCallId?.let { callId ->
                Text(
                    text = " [${callId.take(8)}...]",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        
        // Message content
        message.content?.let { content ->
            if (content.isNotEmpty()) {
                SelectionContainer {
                    Text(
                        text = if (content.length > 500) content.take(500) + "..." else content,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 20.dp, top = 4.dp)
                    )
                }
            }
        }
        
        // Tool calls details
        message.toolCalls?.forEach { toolCall ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "📞 ${toolCall.function.name}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = toolCall.function.arguments,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Display tool definitions
 */
@Composable
private fun ToolsContent(tools: List<ToolDefinition>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tools.forEach { tool ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "🛠️ ${tool.function.name}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = tool.function.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Display tool calls from response
 */
@Composable
private fun ToolCallsContent(toolCalls: List<ToolCall>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        toolCalls.forEach { toolCall ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "📞 ${toolCall.function.name}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "ID: ${toolCall.id}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SelectionContainer {
                        Text(
                            text = toolCall.function.arguments,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

/**
 * Display metadata like token usage
 */
@Composable
private fun MetadataContent(entry: ApiLogEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MetadataRow("Request Time", entry.formattedDateTime)
        MetadataRow("Duration", "${entry.durationMs}ms")
        MetadataRow("Model", entry.request.model)
        MetadataRow("Messages", entry.messageCount.toString())
        entry.tokenUsage?.let { usage ->
            MetadataRow("Token Usage", usage)
        }
        entry.response?.id?.let { id ->
            MetadataRow("Response ID", id)
        }
        entry.request.toolChoice?.let { choice ->
            MetadataRow("Tool Choice", choice)
        }
    }
}

/**
 * Single metadata row
 */
@Composable
private fun MetadataRow(label: String, value: String) {
    Row {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Display raw JSON with scrolling and selection
 */
@Composable
private fun RawJsonContent(json: String) {
    SelectionContainer {
        Text(
            text = json,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        )
    }
}