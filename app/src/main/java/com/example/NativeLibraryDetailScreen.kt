package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoFontFamily
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.KumiDarkOnPrimary
import com.example.ui.theme.KumiDarkOnSurface
import com.example.ui.theme.KumiDarkOnSurfaceVariant
import com.example.ui.theme.KumiDarkOutlineVariant
import com.example.ui.theme.KumiDarkPrimary
import com.example.ui.theme.KumiDarkPrimaryContainer
import com.example.ui.theme.KumiDarkSecondaryContainer
import com.example.ui.theme.KumiDarkSurface
import com.example.ui.theme.KumiDarkSurfaceContainer
import com.example.ui.theme.KumiDarkSurfaceLow
import com.example.ui.theme.KumiDarkSurfaceLowest
import com.example.ui.theme.KumiLightOnPrimary
import com.example.ui.theme.KumiLightOnSurface
import com.example.ui.theme.KumiLightOnSurfaceVariant
import com.example.ui.theme.KumiLightOutlineVariant
import com.example.ui.theme.KumiLightPrimary
import com.example.ui.theme.KumiLightPrimaryContainer
import com.example.ui.theme.KumiLightSecondaryContainer
import com.example.ui.theme.KumiLightSurface
import com.example.ui.theme.KumiLightSurfaceContainer
import com.example.ui.theme.KumiLightSurfaceLow
import com.example.ui.theme.KumiLightSurfaceLowest
import com.example.ui.theme.KumiOnSuccessContainer
import com.example.ui.theme.KumiOnWarningContainer
import com.example.ui.theme.KumiSuccess
import com.example.ui.theme.KumiSuccessContainer
import com.example.ui.theme.KumiWarning
import com.example.ui.theme.KumiWarningContainer
import com.example.ui.theme.RedditSansFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class NativeDetailPalette(
    val surface: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val activeDot: Color
)

@Composable
private fun rememberDetailPalette(): NativeDetailPalette {
    val dark = isSystemInDarkTheme()
    return remember(dark) {
        if (dark) {
            NativeDetailPalette(
                surface = KumiDarkSurface,
                surfaceLowest = KumiDarkSurfaceLowest,
                surfaceLow = KumiDarkSurfaceLow,
                surfaceContainer = KumiDarkSurfaceContainer,
                onSurface = KumiDarkOnSurface,
                onSurfaceVariant = KumiDarkOnSurfaceVariant,
                outlineVariant = KumiDarkOutlineVariant,
                primary = KumiDarkPrimary,
                onPrimary = KumiDarkOnPrimary,
                primaryContainer = KumiDarkPrimaryContainer,
                activeDot = KumiDarkSecondaryContainer
            )
        } else {
            NativeDetailPalette(
                surface = KumiLightSurface,
                surfaceLowest = KumiLightSurfaceLowest,
                surfaceLow = KumiLightSurfaceLow,
                surfaceContainer = KumiLightSurfaceContainer,
                onSurface = KumiLightOnSurface,
                onSurfaceVariant = KumiLightOnSurfaceVariant,
                outlineVariant = KumiLightOutlineVariant,
                primary = KumiLightPrimary,
                onPrimary = KumiLightOnPrimary,
                primaryContainer = KumiLightPrimaryContainer,
                activeDot = KumiLightSecondaryContainer
            )
        }
    }
}

@Composable
fun NativeLibraryDetailScreen(
    onBack: () -> Unit,
    onLogEvent: (LogSeverity, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = rememberDetailPalette()

    val pilotSpec = remember { PilotArtifactSpec() }
    var hostProbe by remember { mutableStateOf(LiveHostProbe.capture(pilotSpec.targetFingerprint)) }
    var lastCheckLabel by remember { mutableStateOf("Not yet run (—)") }
    var libraries by remember { mutableStateOf<List<NativeLibraryReport>>(emptyList()) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isVerifying by remember { mutableStateOf(false) }
    var showAllSymbols by remember { mutableStateOf(false) }
    var showAllSpecDescriptors by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            NativeLibraryInspector.discoverAndInspectAll(context)
        }
        libraries = loaded
        selectedName = loaded.firstOrNull()?.name
        isLoading = false
    }

    val currentReport = libraries.firstOrNull { it.name == selectedName } ?: libraries.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Top Contextual Header
            Surface(
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.surfaceLowest,
                            border = BorderStroke(1.dp, palette.outlineVariant)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("native_lib_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Pilot Diagnostics",
                                    tint = palette.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val dotColor = when {
                                    currentReport == null -> palette.activeDot
                                    currentReport.isBundled -> palette.activeDot
                                    else -> KumiWarning
                                }
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = "LIBRARY · ${currentReport?.deviceModel ?: "ANDROID"}",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = palette.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = currentReport?.name ?: NativeLibraryInspector.PILOT_LIBRARY_NAME,
                                fontFamily = ArchivoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Surface(
                                shape = CircleShape,
                                color = palette.surfaceLow,
                                border = BorderStroke(1.dp, palette.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Android,
                                        contentDescription = null,
                                        tint = palette.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = currentReport?.apkName ?: NativeLibraryInspector.PILOT_APK_REF,
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 12.sp,
                                        color = palette.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Selector chips for real bundled .so libraries + pilot target
                    if (libraries.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            libraries.forEach { lib ->
                                val isSelected = lib.name == currentReport?.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedName = lib.name
                                        showAllSymbols = false
                                        feedbackMessage = null
                                    },
                                    label = {
                                        Text(
                                            text = lib.name,
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.primary,
                                        selectedLabelColor = palette.onPrimary,
                                        containerColor = palette.surfaceLowest,
                                        labelColor = palette.onSurface
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = palette.outlineVariant,
                                        selectedBorderColor = palette.primary
                                    ),
                                    modifier = Modifier.testTag("native_lib_chip_${lib.name}")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                }
            }

            // Main scrollable content
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = palette.primary)
                        Text(
                            text = "Inspecting packaged ELF libraries...",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 12.sp,
                            color = palette.onSurfaceVariant
                        )
                    }
                }
            } else if (currentReport != null) {
                val report = currentReport
                val visibleSymbols = if (showAllSymbols) {
                    report.exportedSymbols
                } else {
                    report.exportedSymbols.take(6)
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("native_lib_detail_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Notice separating declared spec metadata from live ELF parsing
                    item {
                        TraceNoticeBanner(palette = palette)
                    }

                    // Primary Artifact Card
                    item {
                        ArtifactSummaryCard(report = report, palette = palette)
                    }

                    // Live Host Probe Card (real Android runtime Build.* / SystemProperties)
                    item {
                        LiveHostProbeCard(probe = hostProbe, palette = palette)
                    }

                    // When inspecting unpackaged libkumi_jni.so, surface Pilot Spec & 14 SPEC_ONLY descriptors
                    if (!report.isBundled && report.name == NativeLibraryInspector.PILOT_LIBRARY_NAME) {
                        item {
                            PilotSpecMetadataSection(
                                spec = pilotSpec,
                                lastCheckLabel = lastCheckLabel,
                                palette = palette,
                                onCopySha = { label, sha ->
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText(label, sha))
                                    feedbackMessage = "Copied $label to clipboard"
                                }
                            )
                        }

                        item {
                            SpecSymbolDescriptorsSection(
                                descriptors = pilotSpec.symbolDescriptors,
                                expanded = showAllSpecDescriptors,
                                onToggleExpanded = { showAllSpecDescriptors = !showAllSpecDescriptors },
                                palette = palette
                            )
                        }
                    } else {
                        // Live ELF Exported Symbols (.dynsym)
                        item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Exported Symbols",
                                    fontFamily = ArchivoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 20.sp,
                                    lineHeight = 26.sp,
                                    color = palette.onSurface
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = palette.surfaceContainer
                                ) {
                                    Text(
                                        text = "${visibleSymbols.size} / ${report.totalExportedSymbols}",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = palette.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceLowest,
                                border = BorderStroke(1.dp, palette.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (report.exportedSymbols.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (report.isBundled) {
                                                "No dynamic symbols found in .dynsym"
                                            } else {
                                                "Binary not bundled in this APK"
                                            },
                                            fontFamily = RedditSansFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = palette.onSurface
                                        )
                                        Text(
                                            text = if (report.isBundled) {
                                                "This shared library may be stripped or export symbols via another table."
                                            } else {
                                                "Select one of the bundled .so chips above to inspect real ELF headers, SHA-256 digests, and dynamic symbols."
                                            },
                                            fontFamily = RedditSansFontFamily,
                                            fontSize = 13.sp,
                                            color = palette.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        visibleSymbols.forEachIndexed { index, sym ->
                                            if (index > 0) {
                                                HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                                            }
                                            SymbolRow(symbol = sym, palette = palette)
                                        }
                                        if (report.exportedSymbols.size > 6) {
                                            HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                                            TextButton(
                                                onClick = { showAllSymbols = !showAllSymbols },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("native_lib_toggle_symbols_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (showAllSymbols) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = null,
                                                    tint = palette.onSurface,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (showAllSymbols) {
                                                        "Show fewer symbols"
                                                    } else {
                                                        "Show all ${report.totalExportedSymbols} symbols"
                                                    },
                                                    fontFamily = IbmPlexMonoFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = palette.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ELF & Linker Metadata Section
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "ELF & Linker Metadata",
                                fontFamily = ArchivoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 20.sp,
                                lineHeight = 26.sp,
                                color = palette.onSurface
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceLowest,
                                border = BorderStroke(1.dp, palette.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    MetadataRow(
                                        label = "SHA-256",
                                        value = report.sha256Short,
                                        palette = palette,
                                        trailingCopy = report.isBundled,
                                        onClick = if (report.isBundled) {
                                            {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("SHA-256", report.sha256Full))
                                                feedbackMessage = "Copied full SHA-256 digest to clipboard"
                                            }
                                        } else null
                                    )
                                    HorizontalDivider(color = palette.outlineVariant)
                                    MetadataRow(label = "SONAME", value = report.soname, palette = palette)
                                    HorizontalDivider(color = palette.outlineVariant)
                                    MetadataRow(
                                        label = "Dependencies",
                                        value = if (report.dependencies.isEmpty()) "None declared" else report.dependencies.joinToString(", "),
                                        palette = palette
                                    )
                                    HorizontalDivider(color = palette.outlineVariant)
                                    MetadataRow(label = "Alignment", value = report.pageAlignmentLabel, palette = palette)
                                    HorizontalDivider(color = palette.outlineVariant)
                                    MetadataRow(label = "ABI", value = report.abi, palette = palette)
                                    HorizontalDivider(color = palette.outlineVariant)
                                    MetadataRow(
                                        label = "Source",
                                        value = report.sourceLocation,
                                        palette = palette
                                    )
                                }
                            }
                        }
                    }
                    } // end else (live bundled ELF sections)

                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }

            // Sticky Bottom Action Bar
            Surface(
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val target = currentReport ?: return@Button
                                    isVerifying = true
                                    scope.launch {
                                        val refreshed = withContext(Dispatchers.IO) {
                                            NativeLibraryInspector.reinspectLibrary(context, target.name)
                                        }
                                        val refreshedProbe = LiveHostProbe.capture(pilotSpec.targetFingerprint)
                                        hostProbe = refreshedProbe
                                        lastCheckLabel = "${refreshedProbe.probedAt} (${refreshed.scanTimeFormatted})"
                                        libraries = libraries.map {
                                            if (it.name == refreshed.name) refreshed else it
                                        }
                                        isVerifying = false
                                        val msg = if (refreshed.isBundled) {
                                            "${refreshed.totalExportedSymbols} live symbols verified in ${refreshed.scanTimeFormatted}"
                                        } else {
                                            "Host probe refreshed · ${refreshed.name} is SPEC_ONLY (not bundled)"
                                        }
                                        feedbackMessage = msg
                                        onLogEvent(
                                            if (refreshed.isBundled) LogSeverity.INFO else LogSeverity.WARNING,
                                            "[KUMI TRACE] ${refreshed.name}: $msg"
                                        )
                                    }
                                },
                                enabled = !isVerifying && currentReport != null,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("native_lib_verify_button")
                            ) {
                                if (isVerifying) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Verifying...",
                                        fontFamily = RedditSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Verify Symbols",
                                        fontFamily = RedditSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val target = currentReport ?: return@OutlinedButton
                                    val traceText = KumiDiagnosticTraceFormatter.formatTrace(
                                        spec = pilotSpec,
                                        probe = hostProbe,
                                        report = target,
                                        lastCheckLabel = lastCheckLabel
                                    )
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "KUMI DIAGNOSTIC TRACE — ${target.name}")
                                        putExtra(Intent.EXTRA_TEXT, traceText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Export Kumi Diagnostic Trace")
                                    )
                                    feedbackMessage = "Ready to export ${target.name} diagnostic trace"
                                    onLogEvent(
                                        LogSeverity.INFO,
                                        "[KUMI TRACE] Exported trace for ${target.name} (host: ${hostProbe.manufacturerModel})"
                                    )
                                },
                                enabled = currentReport != null,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, palette.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.surfaceLowest,
                                    contentColor = palette.onSurface
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("native_lib_export_button")
                            ) {
                                Text(
                                    text = "Export Trace",
                                    fontFamily = RedditSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        AnimatedVisibility(visible = feedbackMessage != null) {
                            Text(
                                text = feedbackMessage ?: "",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 12.sp,
                                color = palette.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactSummaryCard(
    report: NativeLibraryReport,
    palette: NativeDetailPalette
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceLowest,
        border = BorderStroke(1.dp, palette.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("native_lib_artifact_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = report.elfClassLabel,
                        fontFamily = ArchivoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = palette.onSurface
                    )
                    Text(
                        text = "${report.abi} · ${report.androidVersionLabel}",
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 12.sp,
                        color = palette.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                val isOk = report.isBundled && report.statusLabel == "BOUND"
                val badgeBg = if (isOk) KumiSuccessContainer else KumiWarningContainer
                val badgeFg = if (isOk) KumiOnSuccessContainer else KumiOnWarningContainer
                val badgeDot = if (isOk) KumiSuccess else KumiWarning

                Surface(
                    shape = CircleShape,
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(badgeDot)
                        )
                        Text(
                            text = report.statusLabel,
                            fontFamily = IbmPlexMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = badgeFg
                        )
                    }
                }
            }

            Text(
                text = report.summaryDescription,
                fontFamily = RedditSansFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.onSurfaceVariant
            )

            HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricCell(
                    label = "SIZE",
                    value = report.sizeFormatted,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "SYMBOLS",
                    value = if (report.isBundled) "${report.totalExportedSymbols}" else "0",
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "SCAN TIME",
                    value = report.scanTimeFormatted,
                    palette = palette,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    palette: NativeDetailPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = IbmPlexMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = palette.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = IbmPlexMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SymbolRow(
    symbol: ElfSymbolInfo,
    palette: NativeDetailPalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(KumiSuccess)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = symbol.name,
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${symbol.addressHex} · ${symbol.typeLabel} · ${symbol.bindLabel}",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 12.sp,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = CircleShape,
            color = KumiSuccessContainer
        ) {
            Text(
                text = "OK",
                fontFamily = IbmPlexMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = KumiOnSuccessContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun MetadataRow(
    label: String,
    value: String,
    palette: NativeDetailPalette,
    trailingCopy: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base ->
                if (onClick != null) {
                    base
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onClick)
                } else {
                    base
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = RedditSansFontFamily,
            fontSize = 14.sp,
            color = palette.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                fontFamily = IbmPlexMonoFontFamily,
                fontSize = 12.sp,
                color = palette.onSurface,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingCopy) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy SHA-256",
                    tint = palette.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
