package com.example

import android.os.Build
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SpecSymbolDescriptor(
    val name: String,
    val addressHex: String,
    val signatureOrRole: String,
    val originTag: String = "SPEC_ONLY"
)

data class PilotArtifactSpec(
    val soname: String = "libkumi_jni.so",
    val apkVariant: String = "kumi-oppo-jni-prueba.apk",
    val targetDevice: String = "OPPO A40 (CPH2669) · ColorOS 14 (API 34)",
    val abiAndNdk: String = "arm64-v8a · NDK 21.3.6528147",
    val alignment: String = "16 KB page-aligned",
    val dependencies: String = "libc++_shared.so, liblog.so",
    val reportedSize: String = "248 KB",
    val referenceDigest: String = "9f86d081...4e2b",
    val declaredSpecSha256: String = "93bd0a55336e5a7235a351d938ea77bb163660e961fe14f7becd6402876e6741",
    val targetFingerprint: String = "OPPO/CPH2669/OP5B16L1:14/UP1A.231005.007/U.R4T2.2668b88-1363a-40ba9:user/release-keys",
    val symbolDescriptors: List<SpecSymbolDescriptor> = DEFAULT_SYMBOL_DESCRIPTORS
) {
    fun computeLocalSpecSha256(): String {
        val canonical = buildString {
            append(soname).append('|')
            append(apkVariant).append('|')
            append(targetDevice).append('|')
            append(abiAndNdk).append('|')
            append(alignment).append('|')
            append(dependencies).append('|')
            append(reportedSize).append('|')
            append(referenceDigest).append('|')
            symbolDescriptors.forEach {
                append(it.name).append('@').append(it.addressHex).append(':').append(it.signatureOrRole).append(';')
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    companion object {
        val DEFAULT_SYMBOL_DESCRIPTORS = listOf(
            SpecSymbolDescriptor("JNI_OnLoad", "0x7a4f10", "Entry point"),
            SpecSymbolDescriptor("NativeBridge_init", "0x7a5120", "(Context)Z"),
            SpecSymbolDescriptor("NativeBridge_probeAbi", "0x7a5388", "()String"),
            SpecSymbolDescriptor("NativeBridge_hashBuffer", "0x7a56c0", "([B)[B"),
            SpecSymbolDescriptor("NativeBridge_getVersion", "0x7a5810", "()String"),
            SpecSymbolDescriptor("NativeBridge_hammingCount", "0x7a59a4", "([B[B)I"),
            SpecSymbolDescriptor("NativeBridge_betaScore", "0x7a5b20", "(II)D"),
            SpecSymbolDescriptor("NativeBridge_checkThreshold", "0x7a5c88", "(IDD)I"),
            SpecSymbolDescriptor("NativeBridge_cantorBounds", "0x7a5e00", "(I)[D"),
            SpecSymbolDescriptor("NativeBridge_pageAlignCheck", "0x7a5f98", "()Z"),
            SpecSymbolDescriptor("NativeBridge_symbolCount", "0x7a610c", "()I"),
            SpecSymbolDescriptor("NativeBridge_verifyTable", "0x7a6240", "()Z"),
            SpecSymbolDescriptor("NativeBridge_resetBuffers", "0x7a63e0", "()V"),
            SpecSymbolDescriptor("JNI_OnUnload", "0x7a6510", "Exit hook")
        )
    }
}

data class LiveHostProbe(
    val manufacturerModel: String,
    val deviceCode: String,
    val androidReleaseApi: String,
    val supportedAbis: String,
    val buildDisplay: String,
    val liveFingerprint: String,
    val targetFingerprint: String,
    val fingerprintExactMatch: Boolean,
    val matchesTargetCph2669: Boolean,
    val probedAt: String
) {
    companion object {
        fun capture(targetFingerprint: String = PilotArtifactSpec().targetFingerprint): LiveHostProbe {
            val snap = AndroidSystemProps.readSnapshot()
            val manufacturer = snap.manufacturer.ifBlank { Build.MANUFACTURER.orEmpty().ifBlank { "unknown" } }
            val model = snap.model.ifBlank { Build.MODEL.orEmpty().ifBlank { "unknown" } }
            val deviceCode = AndroidSystemProps.getProp("ro.product.device", Build.DEVICE.orEmpty().ifBlank { "unknown" })
            val release = snap.androidRelease.ifBlank { Build.VERSION.RELEASE.orEmpty().ifBlank { "unknown" } }
            val api = Build.VERSION.SDK_INT
            val supportedAbis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { snap.cpuAbi }
            val display = AndroidSystemProps.getProp("ro.build.display.id", Build.DISPLAY.orEmpty().ifBlank { "unknown" })
            val liveFp = AndroidSystemProps.getProp("ro.build.fingerprint", Build.FINGERPRINT.orEmpty().ifBlank { "unknown" })
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

            val exactMatch = liveFp == targetFingerprint
            val matchesCph2669 = model.contains("CPH2669", ignoreCase = true) ||
                deviceCode.equals("OP5B16L1", ignoreCase = true)

            return LiveHostProbe(
                manufacturerModel = "$manufacturer $model".trim(),
                deviceCode = deviceCode,
                androidReleaseApi = "$release (API $api)",
                supportedAbis = supportedAbis,
                buildDisplay = display,
                liveFingerprint = liveFp,
                targetFingerprint = targetFingerprint,
                fingerprintExactMatch = exactMatch,
                matchesTargetCph2669 = matchesCph2669,
                probedAt = timestamp
            )
        }
    }
}

object KumiDiagnosticTraceFormatter {
    const val NOTICE = "Notice: Declared pilot specification metadata is distinct from dynamic ELF .dynsym parsing.\n" +
        "No external native binaries are loaded or executed; no personal data or secrets included."

    fun formatTrace(
        spec: PilotArtifactSpec,
        probe: LiveHostProbe,
        report: NativeLibraryReport,
        lastCheckLabel: String
    ): String = buildString {
        appendLine("KUMI DIAGNOSTIC TRACE (SPEC + LIVE ELF CHECK + RUNTIME PROBE)")
        appendLine("=============================================================")
        appendLine(NOTICE)
        appendLine()
        appendLine("[PILOT ARTIFACT SPEC]")
        appendLine("SONAME: ${spec.soname}")
        appendLine("APK Variant: ${spec.apkVariant}")
        appendLine("Target Device: ${spec.targetDevice}")
        appendLine("ABI / NDK: ${spec.abiAndNdk}")
        appendLine("Alignment: ${spec.alignment}")
        appendLine("Dependencies: ${spec.dependencies}")
        appendLine("Reported Size: ${spec.reportedSize}")
        appendLine("Reference Digest: ${spec.referenceDigest}")
        appendLine("Declared Spec SHA-256: ${spec.declaredSpecSha256}")
        appendLine("Local Spec SHA-256: ${spec.computeLocalSpecSha256()}")
        appendLine("Last Check: $lastCheckLabel")
        appendLine()
        appendLine("[LIVE HOST PROBE]")
        appendLine("Manufacturer / Model: ${probe.manufacturerModel}")
        appendLine("Device Code: ${probe.deviceCode}")
        appendLine("Android Release / API: ${probe.androidReleaseApi}")
        appendLine("Supported ABIs: ${probe.supportedAbis}")
        appendLine("Build Display: ${probe.buildDisplay}")
        appendLine("Build Fingerprint (live): ${probe.liveFingerprint}")
        appendLine("Build Fingerprint (target): ${probe.targetFingerprint}")
        appendLine("Fingerprint Exact Match: ${probe.fingerprintExactMatch}")
        appendLine("Matches Target CPH2669: ${probe.matchesTargetCph2669}")
        appendLine()
        appendLine("[LIVE ELF CHECK: ${report.name}]")
        appendLine("Bundled In APK: ${report.isBundled}")
        appendLine("Status: ${report.statusLabel}")
        appendLine("ELF Class: ${report.elfClassLabel}")
        appendLine("ABI: ${report.abi}")
        appendLine("Alignment: ${report.pageAlignmentLabel}")
        appendLine("Size: ${report.sizeFormatted}")
        appendLine("SHA-256: ${report.sha256Full}")
        appendLine("Dynamic Symbols (.dynsym): ${report.totalExportedSymbols}")
        appendLine("Scan Time: ${report.scanTimeFormatted}")
        if (report.isBundled && report.exportedSymbols.isNotEmpty()) {
            report.exportedSymbols.take(20).forEach { sym ->
                appendLine("- ${sym.name} @ ${sym.addressHex} | ${sym.typeLabel} ${sym.bindLabel} | LIVE_ELF")
            }
        }
        appendLine()
        appendLine("[EXPORTED SYMBOL DESCRIPTORS (${spec.symbolDescriptors.size})]")
        spec.symbolDescriptors.forEach { sym ->
            appendLine("- ${sym.name} @ ${sym.addressHex} | ${sym.signatureOrRole} | ${sym.originTag}")
        }
    }
}
