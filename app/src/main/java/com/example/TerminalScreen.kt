package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TerminalScreen(
    logs: List<EngineLog>,
    viewModel: GeminiVerifyViewModel,
    onAddLog: (LogSeverity, String) -> Unit,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf<LogSeverity?>(null) }
    var commandInput by rememberSaveable { mutableStateOf("") }
    val summaryState by viewModel.logSummaryState.collectAsStateWithLifecycle()

    val filteredLogs = remember(logs, selectedFilter) {
        if (selectedFilter == null) logs else logs.filter { it.severity == selectedFilter }
    }

    fun executeCommand(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty()) return
        onAddLog(LogSeverity.INFO, "$ $cmd")

        val parts = cmd.split(Regex("\\s+"))
        when (parts[0].lowercase()) {
            "getprop" -> {
                if (parts.size >= 2) {
                    val key = parts[1]
                    val value = AndroidSystemProps.getProp(key, "<no disponible>")
                    onAddLog(LogSeverity.INFO, "[$key]: [$value]")
                } else {
                    val map = AndroidSystemProps.getPropLineMap()
                    val formatted = map.entries.joinToString("\n") { (k, v) -> "[$k]: [$v]" }
                    onAddLog(LogSeverity.INFO, "getprop (Android real):\n$formatted")
                }
            }
            "verify" -> {
                onAddLog(
                    LogSeverity.INFO,
                    "Enviando broadcast ordenado ${VerifyNodeReceiver.ACTION_VERIFY_NODE}..."
                )
                VerifyNodeReceiver.sendOrderedVerifyBroadcast(context.applicationContext) { props ->
                    onAddLog(
                        LogSeverity.INFO,
                        "OK [${VerifyNodeReceiver.LOG_TAG}] resultCode=${props.resultCode}\n" +
                            "ro.product.model=${props.model}\n" +
                            "ro.build.version.release=${props.androidRelease}\n" +
                            "ro.product.cpu.abi=${props.cpuAbi}\n" +
                            "data=${props.rawJson}"
                    )
                }
            }
            "clear" -> onClearLogs()
            "help" -> {
                onAddLog(
                    LogSeverity.INFO,
                    "Comandos disponibles:\n" +
                        "- getprop [prop] : Lee propiedades reales de Android\n" +
                        "- verify         : Ejecuta broadcast ordenado ${VerifyNodeReceiver.ACTION_VERIFY_NODE}\n" +
                        "- clear          : Limpia el búfer de logs\n" +
                        "- help           : Muestra esta ayuda"
                )
            }
            else -> {
                onAddLog(
                    LogSeverity.WARNING,
                    "Comando no reconocido: '${parts[0]}'. Usa: getprop, verify, help o clear."
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Spacer(modifier = Modifier.height(68.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Terminal & Logs",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF00E5FF),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { viewModel.summarizeLogs(logs) },
                    enabled = summaryState !is AiUiState.Loading && summaryState !is AiUiState.Streaming,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB)),
                    modifier = Modifier.testTag("terminal_summarize_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (summaryState is AiUiState.Loading || summaryState is AiUiState.Streaming) {
                            "Analizando..."
                        } else {
                            "Resumir"
                        },
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = onClearLogs,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F2937)),
                    modifier = Modifier.testTag("terminal_clear_button")
                ) {
                    Text("Limpiar", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // AI Summary Card
        when (val st = summaryState) {
            is AiUiState.Idle -> Unit
            is AiUiState.Loading -> {
                Spacer(modifier = Modifier.height(8.dp))
                TerminalSummaryBox(
                    title = "Gemini AI · Analizando registros...",
                    body = "Generando resumen en streaming...",
                    isError = false,
                    onClose = { viewModel.clearLogSummary() }
                )
            }
            is AiUiState.Streaming -> {
                Spacer(modifier = Modifier.height(8.dp))
                TerminalSummaryBox(
                    title = "Gemini AI · ${st.modelUsed} (en vivo)",
                    body = st.text,
                    isError = false,
                    onClose = { viewModel.clearLogSummary() }
                )
            }
            is AiUiState.Success -> {
                Spacer(modifier = Modifier.height(8.dp))
                TerminalSummaryBox(
                    title = "Gemini AI · ${st.modelUsed}",
                    body = st.text,
                    isError = false,
                    onClose = { viewModel.clearLogSummary() }
                )
            }
            is AiUiState.Error -> {
                Spacer(modifier = Modifier.height(8.dp))
                TerminalSummaryBox(
                    title = "Gemini AI · Error",
                    body = st.message,
                    isError = true,
                    onClose = { viewModel.clearLogSummary() }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick terminal command chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("getprop", "verify", "help", "clear").forEach { quickCmd ->
                AssistChip(
                    onClick = { executeCommand(quickCmd) },
                    label = {
                        Text(
                            text = quickCmd,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = Color(0xFF00E5FF)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = Color(0xFF161B22)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF30363D)),
                    modifier = Modifier.testTag("terminal_chip_$quickCmd")
                )
            }
        }

        // Severity Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("All", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.INFO,
                onClick = { selectedFilter = LogSeverity.INFO },
                label = { Text("Info", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.WARNING,
                onClick = { selectedFilter = LogSeverity.WARNING },
                label = { Text("Warn", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedFilter == LogSeverity.CRITICAL,
                onClick = { selectedFilter = LogSeverity.CRITICAL },
                label = { Text("Crit", fontSize = 11.sp) }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Scrollable system log list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, Color(0xFF30363D), RoundedCornerShape(8.dp))
                .background(Color(0xFF161B22))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredLogs, key = { it.id }) { log ->
                val severityColor = when (log.severity) {
                    LogSeverity.INFO -> Color(0xFF58A6FF)
                    LogSeverity.WARNING -> Color(0xFFD29922)
                    LogSeverity.CRITICAL -> Color(0xFFFF7B72)
                }

                val severityBg = when (log.severity) {
                    LogSeverity.INFO -> Color(0xFF1F6FEB).copy(alpha = 0.15f)
                    LogSeverity.WARNING -> Color(0xFF9E6A03).copy(alpha = 0.2f)
                    LogSeverity.CRITICAL -> Color(0xFFDA3633).copy(alpha = 0.2f)
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = severityBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, severityColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(severityColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${log.severity.name}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = severityColor
                                )
                                Text(
                                    text = log.timestamp,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF8B949E)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFC9D1D9)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Command input bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_command_input"),
                placeholder = {
                    Text(
                        text = "getprop | verify | help | clear",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Color(0xFF8B949E)
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFC9D1D9)
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF00E5FF),
                    unfocusedBorderColor = Color(0xFF30363D),
                    focusedContainerColor = Color(0xFF161B22),
                    unfocusedContainerColor = Color(0xFF161B22),
                    cursorColor = Color(0xFF00E5FF)
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        executeCommand(commandInput)
                        commandInput = ""
                    }
                ),
                shape = RoundedCornerShape(10.dp)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF1F6FEB)
            ) {
                IconButton(
                    onClick = {
                        executeCommand(commandInput)
                        commandInput = ""
                    },
                    modifier = Modifier.testTag("terminal_command_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Ejecutar comando",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TerminalSummaryBox(
    title: String,
    body: String,
    isError: Boolean,
    onClose: () -> Unit
) {
    val accent = if (isError) Color(0xFFFF7B72) else Color(0xFF00E5FF)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF1F2937),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cerrar resumen",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
