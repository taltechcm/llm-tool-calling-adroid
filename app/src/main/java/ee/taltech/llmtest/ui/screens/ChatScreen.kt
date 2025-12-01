package ee.taltech.llmtest.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ee.taltech.llmtest.data.repository.ApiLogRepository
import ee.taltech.llmtest.viewmodel.ChatViewModel

/**
 * Main chat screen with input/output and controls
 */
@Composable
fun ChatScreen(
    onNavigateToLogs: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = viewModel()
) {
    val logCount by ApiLogRepository.logCount.collectAsState()
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header with title and controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LLM Response:",
                style = MaterialTheme.typography.titleMedium
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Logs button with badge
                BadgedBox(
                    badge = {
                        if (logCount > 0) {
                            Badge {
                                Text(logCount.toString())
                            }
                        }
                    }
                ) {
                    IconButton(onClick = onNavigateToLogs) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "View API Logs"
                        )
                    }
                }
                
                // Tools toggle chip
                FilterChip(
                    selected = viewModel.toolsEnabled,
                    onClick = { viewModel.toggleTools() },
                    label = { Text(if (viewModel.toolsEnabled) "Tools ON" else "Tools OFF") }
                )
                
                // Clear button
                OutlinedButton(
                    onClick = { viewModel.clearConversation() },
                    enabled = !viewModel.isLoading
                ) {
                    Text("Clear")
                }
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Output area - scrollable
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                if (viewModel.isLoading) {
                    // Show loading indicator with tool status
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Show tool status if available, otherwise generic message
                        val statusText = viewModel.toolStatus ?: "Waiting for response..."
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = if (viewModel.toolStatus != null) FontStyle.Italic else FontStyle.Normal
                        )
                        
                        // Show tool indicator when executing tools
                        if (viewModel.toolStatus != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "🔧 Using tool...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    // Show response text
                    Text(
                        text = viewModel.outputText.ifEmpty {
                            if (viewModel.toolsEnabled) {
                                "Response will appear here...\n\n💡 Tip: Try asking me to summarize a webpage!\nExample: \"Summarize https://example.com\""
                            } else {
                                "Response will appear here..."
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        color = if (viewModel.outputText.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Input area with button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = viewModel.inputText,
                onValueChange = { viewModel.onInputChange(it) },
                modifier = Modifier.weight(1f),
                label = { Text("Enter your message") },
                placeholder = {
                    Text(
                        if (viewModel.toolsEnabled)
                            "Type a message or paste a URL to summarize..."
                        else
                            "Type something..."
                    )
                },
                maxLines = 4,
                enabled = !viewModel.isLoading
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Button(
                onClick = { viewModel.sendMessage() },
                enabled = viewModel.inputText.isNotBlank() && !viewModel.isLoading
            ) {
                if (viewModel.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Send")
                }
            }
        }
    }
}