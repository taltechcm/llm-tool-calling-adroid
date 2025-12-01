# API Log Viewer - Architecture Plan

## Overview

Add functionality to view all requests and responses with the LLM provider through a dedicated screen with formatted/pretty view showing expandable sections for messages, tools, and metadata. Logs are stored in-memory and cleared when the app closes.

## Architecture Diagram

```mermaid
flowchart TB
    subgraph UI Layer
        MA[MainActivity]
        CS[ChatScreen]
        LVS[LogViewerScreen]
        LEC[LogEntryCard]
        ES[ExpandableSection]
    end
    
    subgraph ViewModel Layer
        CVM[ChatViewModel]
        LVM[LogViewModel]
    end
    
    subgraph Service Layer
        LLM[LLMService]
    end
    
    subgraph Data Layer
        ALR[ApiLogRepository]
        ALE[ApiLogEntry]
    end
    
    MA --> CS
    MA --> LVS
    CS --> CVM
    LVS --> LVM
    LVS --> LEC
    LEC --> ES
    CVM --> LLM
    LLM --> ALR
    LVM --> ALR
    ALR --> ALE
```

## File Structure

```
app/src/main/java/ee/taltech/llmtest/
├── data/
│   ├── models/
│   │   ├── LLMModels.kt          (existing)
│   │   └── ApiLogModels.kt       (NEW - log entry data model)
│   └── repository/
│       └── ApiLogRepository.kt   (NEW - in-memory log storage)
├── service/
│   └── LLMService.kt             (MODIFY - add logging)
├── viewmodel/
│   ├── ChatViewModel.kt          (existing)
│   └── LogViewModel.kt           (NEW - log viewer state)
├── ui/
│   ├── components/
│   │   ├── ExpandableSection.kt  (NEW - reusable expandable UI)
│   │   └── LogEntryCard.kt       (NEW - formatted log display)
│   ├── screens/
│   │   ├── ChatScreen.kt         (NEW - extracted from MainActivity)
│   │   └── LogViewerScreen.kt    (NEW - log viewer screen)
│   └── navigation/
│       └── AppNavigation.kt      (NEW - navigation setup)
├── MainActivity.kt               (MODIFY - add navigation)
└── ui/theme/                     (existing)
```

## Data Models

### ApiLogEntry

```kotlin
// app/src/main/java/ee/taltech/llmtest/data/models/ApiLogModels.kt

data class ApiLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val request: ChatCompletionRequest,
    val requestJson: String,                    // Raw JSON for debugging
    val response: ChatCompletionResponse? = null,
    val responseJson: String? = null,           // Raw JSON for debugging
    val error: String? = null,
    val durationMs: Long = 0,
    val isExpanded: Boolean = false             // UI state
) {
    // Helper properties for formatted display
    val formattedTimestamp: String
        get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
            .format(Date(timestamp))
    
    val isSuccess: Boolean
        get() = response != null && error == null
    
    val messageCount: Int
        get() = request.messages.size
    
    val hasToolCalls: Boolean
        get() = response?.hasToolCalls() == true
    
    val tokenUsage: String?
        get() = response?.usage?.let { 
            "${it.promptTokens ?: 0} + ${it.completionTokens ?: 0} = ${it.totalTokens ?: 0}" 
        }
}
```

## Repository - In-Memory Storage

```kotlin
// app/src/main/java/ee/taltech/llmtest/data/repository/ApiLogRepository.kt

object ApiLogRepository {
    private val _logs = mutableStateListOf<ApiLogEntry>()
    val logs: List<ApiLogEntry> get() = _logs.toList()
    
    fun addLog(entry: ApiLogEntry) {
        _logs.add(0, entry)  // Add to beginning, most recent first
    }
    
    fun updateLog(id: String, update: (ApiLogEntry) -> ApiLogEntry) {
        val index = _logs.indexOfFirst { it.id == id }
        if (index != -1) {
            _logs[index] = update(_logs[index])
        }
    }
    
    fun clearLogs() {
        _logs.clear()
    }
    
    fun getLogCount(): Int = _logs.size
}
```

## Service Modifications

### LLMService Changes

The `makeApiCall()` function will be modified to:

1. Generate a log entry ID before making the request
2. Log the request with timestamp
3. Capture response/error after the call
4. Update the log entry with response data and duration

```kotlin
// Key changes to LLMService.kt

private suspend fun makeApiCall(request: ChatCompletionRequest): Result<ChatCompletionResponse> =
    withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val logId = UUID.randomUUID().toString()
        val jsonBody = gson.toJson(request)
        
        // Log the request immediately
        ApiLogRepository.addLog(
            ApiLogEntry(
                id = logId,
                timestamp = startTime,
                request = request,
                requestJson = jsonBody
            )
        )
        
        try {
            // ... existing HTTP call logic ...
            
            val durationMs = System.currentTimeMillis() - startTime
            
            // Update log with response
            ApiLogRepository.updateLog(logId) { entry ->
                entry.copy(
                    response = chatResponse,
                    responseJson = responseBody,
                    durationMs = durationMs
                )
            }
            
            Result.success(chatResponse)
            
        } catch (e: Exception) {
            val durationMs = System.currentTimeMillis() - startTime
            
            // Update log with error
            ApiLogRepository.updateLog(logId) { entry ->
                entry.copy(
                    error = e.message ?: "Unknown error",
                    durationMs = durationMs
                )
            }
            
            Result.failure(e)
        }
    }
```

## ViewModel

### LogViewModel

```kotlin
// app/src/main/java/ee/taltech/llmtest/viewmodel/LogViewModel.kt

class LogViewModel : ViewModel() {
    
    val logs: List<ApiLogEntry>
        get() = ApiLogRepository.logs
    
    // Track which sections are expanded per log entry
    private val _expandedSections = mutableStateMapOf<String, Set<String>>()
    
    fun isExpanded(logId: String, section: String): Boolean {
        return _expandedSections[logId]?.contains(section) == true
    }
    
    fun toggleSection(logId: String, section: String) {
        val current = _expandedSections[logId] ?: emptySet()
        _expandedSections[logId] = if (current.contains(section)) {
            current - section
        } else {
            current + section
        }
    }
    
    fun clearLogs() {
        ApiLogRepository.clearLogs()
        _expandedSections.clear()
    }
    
    companion object {
        const val SECTION_MESSAGES = "messages"
        const val SECTION_TOOLS = "tools"
        const val SECTION_RESPONSE = "response"
        const val SECTION_METADATA = "metadata"
        const val SECTION_RAW_REQUEST = "raw_request"
        const val SECTION_RAW_RESPONSE = "raw_response"
    }
}
```

## UI Components

### ExpandableSection Component

```kotlin
// app/src/main/java/ee/taltech/llmtest/ui/components/ExpandableSection.kt

@Composable
fun ExpandableSection(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    badge: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isExpanded) 
                        Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleSmall)
            }
            badge?.let {
                Badge { Text(it) }
            }
        }
        
        AnimatedVisibility(visible = isExpanded) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(start = 24.dp)
            ) {
                content()
            }
        }
    }
}
```

### LogEntryCard Component

```kotlin
// app/src/main/java/ee/taltech/llmtest/ui/components/LogEntryCard.kt

@Composable
fun LogEntryCard(
    entry: ApiLogEntry,
    viewModel: LogViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isSuccess) 
                MaterialTheme.colorScheme.surface 
            else 
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header row with timestamp, status, duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.formattedTimestamp,
                    style = MaterialTheme.typography.labelMedium
                )
                Row {
                    if (entry.hasToolCalls) {
                        Icon(Icons.Default.Build, "Tool calls", Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = "${entry.durationMs}ms",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            
            // Model name
            Text(
                text = entry.request.model,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Divider(modifier = Modifier.padding(vertical = 8.dp))
            
            // Messages section
            ExpandableSection(
                title = "Messages",
                isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_MESSAGES),
                onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_MESSAGES) },
                badge = entry.messageCount.toString()
            ) {
                MessagesList(messages = entry.request.messages)
            }
            
            // Tools section - if tools were provided
            entry.request.tools?.let { tools ->
                ExpandableSection(
                    title = "Tools",
                    isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_TOOLS),
                    onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_TOOLS) },
                    badge = tools.size.toString()
                ) {
                    ToolsList(tools = tools)
                }
            }
            
            // Response section
            entry.response?.let { response ->
                ExpandableSection(
                    title = "Response",
                    isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_RESPONSE),
                    onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_RESPONSE) }
                ) {
                    ResponseContent(response = response)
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
                SelectableText(
                    text = formatJson(entry.requestJson),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace
                    )
                )
            }
            
            entry.responseJson?.let { json ->
                ExpandableSection(
                    title = "Raw Response JSON",
                    isExpanded = viewModel.isExpanded(entry.id, LogViewModel.SECTION_RAW_RESPONSE),
                    onToggle = { viewModel.toggleSection(entry.id, LogViewModel.SECTION_RAW_RESPONSE) }
                ) {
                    SelectableText(
                        text = formatJson(json),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }
            }
            
            // Error display
            entry.error?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.padding(top = 8.dp)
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
```

### LogViewerScreen

```kotlin
// app/src/main/java/ee/taltech/llmtest/ui/screens/LogViewerScreen.kt

@Composable
fun LogViewerScreen(
    onNavigateBack: () -> Unit,
    viewModel: LogViewModel = viewModel()
) {
    val logs = viewModel.logs
    
    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar with back button and clear action
        TopAppBar(
            title = { Text("API Logs") },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            },
            actions = {
                if (logs.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearLogs() }) {
                        Icon(Icons.Default.Delete, "Clear logs")
                    }
                }
            }
        )
        
        if (logs.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No API logs yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Send a message to see logs here",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            // Log list
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(logs, key = { it.id }) { entry ->
                    LogEntryCard(
                        entry = entry,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
```

## Navigation Setup

### AppNavigation

```kotlin
// app/src/main/java/ee/taltech/llmtest/ui/navigation/AppNavigation.kt

sealed class Screen(val route: String) {
    object Chat : Screen("chat")
    object Logs : Screen("logs")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    
    NavHost(
        navController = navController,
        startDestination = Screen.Chat.route
    ) {
        composable(Screen.Chat.route) {
            ChatScreen(
                onNavigateToLogs = {
                    navController.navigate(Screen.Logs.route)
                }
            )
        }
        composable(Screen.Logs.route) {
            LogViewerScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
```

### MainActivity Changes

```kotlin
// Modified MainActivity.kt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LLMTestTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        AppNavigation()
                    }
                }
            }
        }
    }
}
```

### ChatScreen Header Changes

Add a "Logs" button to the header:

```kotlin
// In ChatScreen header row
IconButton(
    onClick = onNavigateToLogs
) {
    Icon(
        Icons.Default.History,
        contentDescription = "View API Logs"
    )
}
```

## Dependencies to Add

Add to `gradle/libs.versions.toml`:

```toml
[versions]
navigationCompose = "2.8.4"

[libraries]
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
```

Add to `app/build.gradle.kts`:

```kotlin
dependencies {
    // ... existing dependencies
    
    // Navigation Compose
    implementation(libs.androidx.navigation.compose)
}
```

## Implementation Order

1. **Add navigation dependency** - Update gradle files
2. **Create data models** - ApiLogModels.kt
3. **Create repository** - ApiLogRepository.kt
4. **Modify LLMService** - Add logging to makeApiCall()
5. **Create LogViewModel** - LogViewModel.kt
6. **Create UI components** - ExpandableSection.kt, LogEntryCard.kt
7. **Create LogViewerScreen** - LogViewerScreen.kt
8. **Set up navigation** - AppNavigation.kt
9. **Modify MainActivity** - Use AppNavigation
10. **Modify ChatScreen** - Extract and add navigation button

## UI Preview

### Log Viewer Screen Layout

```
┌─────────────────────────────────────────┐
│  ←  API Logs                        🗑  │  <- TopAppBar
├─────────────────────────────────────────┤
│ ┌─────────────────────────────────────┐ │
│ │ 14:32:15.123      🔧        245ms   │ │  <- Header
│ │ qwen3-coder:30b-a3b-q8_0            │ │  <- Model
│ │ ─────────────────────────────────── │ │
│ │ ▶ Messages                      [3] │ │  <- Expandable
│ │ ▶ Tools                         [1] │ │  <- Expandable
│ │ ▶ Response                          │ │  <- Expandable
│ │ ▶ Metadata                          │ │  <- Expandable
│ │ ▶ Raw Request JSON                  │ │  <- Expandable
│ │ ▶ Raw Response JSON                 │ │  <- Expandable
│ └─────────────────────────────────────┘ │
│                                         │
│ ┌─────────────────────────────────────┐ │
│ │ 14:31:58.456                  180ms │ │  <- Another entry
│ │ ...                                 │ │
│ └─────────────────────────────────────┘ │
└─────────────────────────────────────────┘
```

### Expanded Messages Section

```
┌─────────────────────────────────────────┐
│ ▼ Messages                        [3]   │
│   ┌─────────────────────────────────┐   │
│   │ 🟢 system                       │   │
│   │ You are a helpful assistant...  │   │
│   │                                 │   │
│   │ 🔵 user                         │   │
│   │ Summarize https://example.com   │   │
│   │                                 │   │
│   │ 🟣 assistant (tool_calls)       │   │
│   │ fetch_web_content(url=...)      │   │
│   └─────────────────────────────────┘   │
└─────────────────────────────────────────┘
```

## Summary

This architecture provides:

- **Clean separation of concerns** - Data, Repository, ViewModel, UI layers
- **In-memory storage** - Simple singleton pattern with Compose state
- **Formatted display** - Expandable sections for each data category
- **Raw JSON access** - For debugging purposes
- **Easy navigation** - Button in header to switch screens
- **Responsive UI** - Using LazyColumn for efficient rendering