package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArchivoFontFamily
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.KumiOnSuccessContainer
import com.example.ui.theme.KumiOnWarningContainer
import com.example.ui.theme.KumiSuccess
import com.example.ui.theme.KumiSuccessContainer
import com.example.ui.theme.KumiWarning
import com.example.ui.theme.KumiWarningContainer
import com.example.ui.theme.RedditSansFontFamily

@Composable
internal fun TraceNoticeBanner(palette: NativeDetailPalette) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = KumiWarningContainer,
        border = BorderStroke(1.dp, KumiWarning.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kumi_trace_notice_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = KumiOnWarningContainer,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Text(
                text = KumiDiagnosticTraceFormatter.NOTICE,
                fontFamily = RedditSansFontFamily,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = KumiOnWarningContainer
            )
        }
    }
}

@Composable
internal fun LiveHostProbeCard(
    probe: LiveHostProbe,
    palette: NativeDetailPalette
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Host Probe",
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                color = palette.onSurface
            )
            val badgeBg = if (probe.matchesTargetCph2669) KumiSuccessContainer else KumiWarningContainer
            val badgeFg = if (probe.matchesTargetCph2669) KumiOnSuccessContainer else KumiOnWarningContainer
            Surface(shape = CircleShape, color = badgeBg) {
                Text(
                    text = if (probe.matchesTargetCph2669) "TARGET MATCH" else "HOST DIFFERENCE",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceLowest,
            border = BorderStroke(1.dp, palette.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_host_probe_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TraceKeyValueRow("Manufacturer / Model", probe.manufacturerModel, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Device Code", probe.deviceCode, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Android Release / API", probe.androidReleaseApi, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Supported ABIs", probe.supportedAbis, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Build Display", probe.buildDisplay, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Fingerprint (live)", probe.liveFingerprint, palette, maxLines = 3)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Fingerprint (target)", probe.targetFingerprint, palette, maxLines = 3)
                HorizontalDivider(color = palette.outlineVariant)
                TraceBoolRow(
                    label = "Fingerprint Exact Match",
                    value = probe.fingerprintExactMatch,
                    palette = palette
                )
                HorizontalDivider(color = palette.outlineVariant)
                TraceBoolRow(
                    label = "Matches Target CPH2669",
                    value = probe.matchesTargetCph2669,
                    palette = palette
                )
            }
        }
    }
}

@Composable
internal fun PilotSpecMetadataSection(
    spec: PilotArtifactSpec,
    lastCheckLabel: String,
    palette: NativeDetailPalette,
    onCopySha: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Pilot Artifact Spec",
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
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pilot_artifact_spec_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TraceKeyValueRow("SONAME", spec.soname, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("APK Variant", spec.apkVariant, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Target Device", spec.targetDevice, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("ABI / NDK", spec.abiAndNdk, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Alignment", spec.alignment, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Dependencies", spec.dependencies, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Reported Size", spec.reportedSize, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Reference Digest", spec.referenceDigest, palette)
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow(
                    label = "Declared Spec SHA-256",
                    value = "${spec.declaredSpecSha256.take(12)}...${spec.declaredSpecSha256.takeLast(8)}",
                    palette = palette,
                    trailingCopy = true,
                    onClick = { onCopySha("Declared Spec SHA-256", spec.declaredSpecSha256) }
                )
                HorizontalDivider(color = palette.outlineVariant)
                TraceKeyValueRow("Last Check", lastCheckLabel, palette)
            }
        }
    }
}

@Composable
internal fun SpecSymbolDescriptorsSection(
    descriptors: List<SpecSymbolDescriptor>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    palette: NativeDetailPalette
) {
    val visible = if (expanded) descriptors else descriptors.take(4)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Symbol Descriptors",
                fontFamily = ArchivoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                color = palette.onSurface
            )
            Surface(
                shape = CircleShape,
                color = KumiWarningContainer
            ) {
                Text(
                    text = "${visible.size} / ${descriptors.size} SPEC",
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = KumiOnWarningContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceLowest,
            border = BorderStroke(1.dp, palette.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("spec_symbol_descriptors_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                visible.forEachIndexed { index, sym ->
                    if (index > 0) {
                        HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                    }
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
                                    .background(KumiWarning)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = sym.name,
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = palette.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${sym.addressHex} · ${sym.signatureOrRole}",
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
                            color = KumiWarningContainer
                        ) {
                            Text(
                                text = sym.originTag,
                                fontFamily = IbmPlexMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                color = KumiOnWarningContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (descriptors.size > 4) {
                    HorizontalDivider(color = palette.outlineVariant, thickness = 1.dp)
                    TextButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("toggle_spec_descriptors_button")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = palette.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (expanded) {
                                "Show fewer descriptors"
                            } else {
                                "Show all ${descriptors.size} SPEC_ONLY descriptors"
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

@Composable
private fun TraceKeyValueRow(
    label: String,
    value: String,
    palette: NativeDetailPalette,
    maxLines: Int = 2,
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
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = RedditSansFontFamily,
            fontSize = 13.sp,
            color = palette.onSurfaceVariant,
            modifier = Modifier.padding(end = 10.dp)
        )
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                fontFamily = IbmPlexMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = palette.onSurface,
                textAlign = TextAlign.End,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingCopy) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = palette.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun TraceBoolRow(
    label: String,
    value: Boolean,
    palette: NativeDetailPalette
) {
    val bg = if (value) KumiSuccessContainer else KumiWarningContainer
    val fg = if (value) KumiOnSuccessContainer else KumiOnWarningContainer
    val dot = if (value) KumiSuccess else KumiWarning

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = RedditSansFontFamily,
            fontSize = 13.sp,
            color = palette.onSurfaceVariant
        )
        Surface(shape = CircleShape, color = bg) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dot)
                )
                Text(
                    text = value.toString(),
                    fontFamily = IbmPlexMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = fg
                )
            }
        }
    }
}
