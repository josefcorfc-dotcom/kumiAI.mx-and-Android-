package com.example

import android.content.Context
import android.os.Build
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject

data class ElfSymbolInfo(
    val name: String,
    val addressHex: String,
    val typeLabel: String,
    val bindLabel: String,
    val sizeBytes: Long
)

data class NativeLibraryReport(
    val name: String,
    val apkName: String,
    val abi: String,
    val isBundled: Boolean,
    val statusLabel: String,
    val elfClassLabel: String,
    val machineLabel: String,
    val summaryDescription: String,
    val sourceLocation: String,
    val sizeBytes: Long,
    val totalExportedSymbols: Int,
    val exportedSymbols: List<ElfSymbolInfo>,
    val sha256Full: String,
    val sha256Short: String,
    val soname: String,
    val dependencies: List<String>,
    val pageAlignmentLabel: String,
    val scanTimeMs: Double,
    val androidVersionLabel: String,
    val deviceModel: String
) {
    val sizeFormatted: String
        get() = when {
            !isBundled -> "—"
            sizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", sizeBytes / (1024.0 * 1024.0))
            sizeBytes >= 1024L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
            else -> "$sizeBytes B"
        }

    val scanTimeFormatted: String
        get() = String.format(Locale.US, "%.2f ms", scanTimeMs)

    fun toTraceJson(): String {
        val obj = JSONObject().apply {
            put("library", name)
            put("apk", apkName)
            put("deviceModel", deviceModel)
            put("android", androidVersionLabel)
            put("abi", abi)
            put("bundled", isBundled)
            put("status", statusLabel)
            put("elfClass", elfClassLabel)
            put("machine", machineLabel)
            put("sourceLocation", sourceLocation)
            put("sizeBytes", sizeBytes)
            put("sha256", sha256Full)
            put("soname", soname)
            put("alignment", pageAlignmentLabel)
            put("dependencies", JSONArray(dependencies))
            put("totalExportedSymbols", totalExportedSymbols)
            put("scanTimeMs", String.format(Locale.US, "%.3f", scanTimeMs))
            put(
                "exportedSymbols",
                JSONArray().apply {
                    exportedSymbols.take(50).forEach { sym ->
                        put(
                            JSONObject().apply {
                                put("name", sym.name)
                                put("address", sym.addressHex)
                                put("type", sym.typeLabel)
                                put("bind", sym.bindLabel)
                                put("size", sym.sizeBytes)
                            }
                        )
                    }
                }
            )
        }
        return obj.toString(2)
    }
}

object NativeLibraryInspector {
    const val PILOT_LIBRARY_NAME = "libkumi_jni.so"
    const val PILOT_APK_REF = "kumi-oppo-jni-prueba.apk"

    private const val PT_LOAD = 1
    private const val PT_DYNAMIC = 2

    private const val DT_NULL = 0L
    private const val DT_NEEDED = 1L
    private const val DT_STRTAB = 5L
    private const val DT_SYMTAB = 6L
    private const val DT_STRSZ = 10L
    private const val DT_SONAME = 14L

    private const val SHT_DYNSYM = 11
    private const val SHT_STRTAB = 3

    fun discoverAndInspectAll(context: Context): List<NativeLibraryReport> {
        val deviceProps = AndroidSystemProps.readSnapshot()
        val deviceModel = deviceProps.model.ifBlank { Build.MODEL ?: "Android" }
        val androidLabel = "Android ${deviceProps.androidRelease} (API ${Build.VERSION.SDK_INT})"
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: deviceProps.cpuAbi.ifBlank { "unknown" }
        val apkName = File(context.applicationInfo.sourceDir).name
        val nativeDir = context.applicationInfo.nativeLibraryDir?.let { File(it) }

        val discovered = linkedMapOf<String, NativeLibraryReport>()

        // 1. Inspect extracted native libraries on disk in nativeLibraryDir.
        if (nativeDir != null && nativeDir.exists() && nativeDir.isDirectory) {
            nativeDir.listFiles { file -> file.isFile && file.name.endsWith(".so") }
                ?.sortedBy { it.name }
                ?.forEach { soFile ->
                    val bytes = runCatching { soFile.readBytes() }.getOrNull()
                    if (bytes != null) {
                        discovered[soFile.name] = parseElfBytes(
                            name = soFile.name,
                            bytes = bytes,
                            apkName = apkName,
                            abi = primaryAbi,
                            sourceLocation = soFile.absolutePath,
                            androidLabel = androidLabel,
                            deviceModel = deviceModel
                        )
                    }
                }
        }

        // 2. Fallback: inspect libraries stored uncompressed/compressed inside the APK zip itself.
        runCatching {
            ZipFile(context.applicationInfo.sourceDir).use { zip ->
                val entries = zip.entries()
                val preferredPrefix = "lib/$primaryAbi/"
                val candidateEntries = mutableListOf<java.util.zip.ZipEntry>()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.name.startsWith("lib/") && entry.name.endsWith(".so")) {
                        candidateEntries.add(entry)
                    }
                }
                val filtered = candidateEntries
                    .filter { it.name.startsWith(preferredPrefix) }
                    .ifEmpty { candidateEntries }
                    .sortedBy { it.name }

                for (entry in filtered) {
                    val libName = entry.name.substringAfterLast('/')
                    if (!discovered.containsKey(libName)) {
                        val abiFromPath = entry.name.split('/').getOrNull(1) ?: primaryAbi
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        discovered[libName] = parseElfBytes(
                            name = libName,
                            bytes = bytes,
                            apkName = apkName,
                            abi = abiFromPath,
                            sourceLocation = "apk:/${entry.name}",
                            androidLabel = androidLabel,
                            deviceModel = deviceModel
                        )
                    }
                }
            }
        }

        // 3. Ensure libkumi_jni.so is visible honestly if not yet bundled in this APK.
        if (!discovered.containsKey(PILOT_LIBRARY_NAME)) {
            val startNs = System.nanoTime()
            val spec = PilotArtifactSpec()
            val scanMs = (System.nanoTime() - startNs) / 1_000_000.0
            val notBundledReport = NativeLibraryReport(
                name = spec.soname,
                apkName = spec.apkVariant,
                abi = primaryAbi,
                isBundled = false,
                statusLabel = "SPEC ONLY",
                elfClassLabel = "Pilot Artifact Spec · Not Bundled",
                machineLabel = "arm64-v8a · NDK 21.3.6528147",
                summaryDescription = "${spec.soname} is not packaged in $apkName on this device ($androidLabel). Declared pilot metadata and 14 SPEC_ONLY descriptors are shown separately from live ELF .dynsym checks.",
                sourceLocation = "Expected: lib/$primaryAbi/${spec.soname}",
                sizeBytes = 0L,
                totalExportedSymbols = 0,
                exportedSymbols = emptyList(),
                sha256Full = spec.declaredSpecSha256,
                sha256Short = spec.referenceDigest,
                soname = spec.soname,
                dependencies = spec.dependencies.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                pageAlignmentLabel = spec.alignment,
                scanTimeMs = scanMs,
                androidVersionLabel = androidLabel,
                deviceModel = deviceModel
            )
            // Surface Pilot Spec first, followed by real bundled .so libraries for live ELF checks.
            return listOf(notBundledReport) + discovered.values.toList()
        }

        // Put libkumi_jni.so first if it IS actually bundled in this APK.
        val pilot = discovered.remove(PILOT_LIBRARY_NAME)
        return buildList {
            if (pilot != null) add(pilot)
            addAll(discovered.values)
        }
    }

    fun reinspectLibrary(context: Context, libraryName: String): NativeLibraryReport {
        val reports = discoverAndInspectAll(context)
        return reports.firstOrNull { it.name == libraryName } ?: reports.first()
    }

    private fun parseElfBytes(
        name: String,
        bytes: ByteArray,
        apkName: String,
        abi: String,
        sourceLocation: String,
        androidLabel: String,
        deviceModel: String
    ): NativeLibraryReport {
        val startNs = System.nanoTime()
        val sha256Full = computeSha256(bytes)
        val sha256Short = if (sha256Full.length > 16) {
            "${sha256Full.take(8)}...${sha256Full.takeLast(6)}"
        } else {
            sha256Full
        }

        val isElf = bytes.size >= 52 &&
            bytes[0] == 0x7F.toByte() &&
            bytes[1] == 'E'.code.toByte() &&
            bytes[2] == 'L'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

        if (!isElf) {
            val scanMs = (System.nanoTime() - startNs) / 1_000_000.0
            return NativeLibraryReport(
                name = name,
                apkName = apkName,
                abi = abi,
                isBundled = true,
                statusLabel = "INVALID ELF",
                elfClassLabel = "Non-ELF Binary",
                machineLabel = "Unknown",
                summaryDescription = "File found at $sourceLocation, but it does not start with a valid ELF magic header.",
                sourceLocation = sourceLocation,
                sizeBytes = bytes.size.toLong(),
                totalExportedSymbols = 0,
                exportedSymbols = emptyList(),
                sha256Full = sha256Full,
                sha256Short = sha256Short,
                soname = name,
                dependencies = emptyList(),
                pageAlignmentLabel = "Unknown",
                scanTimeMs = scanMs,
                androidVersionLabel = androidLabel,
                deviceModel = deviceModel
            )
        }

        val elfClass = bytes[4].toInt() and 0xFF // 1 = ELF32, 2 = ELF64
        val dataEnc = bytes[5].toInt() and 0xFF  // 1 = LE, 2 = BE
        val order = if (dataEnc == 2) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val buf = ByteBuffer.wrap(bytes).order(order)

        val eMachine = buf.getShort(18).toInt() and 0xFFFF
        val machineLabel = when (eMachine) {
            183 -> "AArch64"
            40 -> "ARM32"
            62 -> "x86_64"
            3 -> "x86"
            else -> "EM_$eMachine"
        }
        val elfClassLabel = when (elfClass) {
            2 -> "ELF64 $machineLabel Binary"
            1 -> "ELF32 $machineLabel Binary"
            else -> "ELF Binary"
        }

        var maxLoadAlign = 0L
        var dynOff = 0L
        var dynSize = 0L
        var shOff = 0L
        var shEntSize = 0
        var shNum = 0

        if (elfClass == 2 && bytes.size >= 64) {
            val phOff = buf.getLong(32)
            shOff = buf.getLong(40)
            val phEntSize = buf.getShort(54).toInt() and 0xFFFF
            val phNum = buf.getShort(56).toInt() and 0xFFFF
            shEntSize = buf.getShort(58).toInt() and 0xFFFF
            shNum = buf.getShort(60).toInt() and 0xFFFF

            for (i in 0 until phNum) {
                val off = (phOff + i.toLong() * phEntSize).toInt()
                if (off < 0 || off + 56 > bytes.size) continue
                val pType = buf.getInt(off)
                val pOffset = buf.getLong(off + 8)
                val pFileSz = buf.getLong(off + 32)
                val pAlign = buf.getLong(off + 48)
                if (pType == PT_LOAD && pAlign > maxLoadAlign) {
                    maxLoadAlign = pAlign
                } else if (pType == PT_DYNAMIC) {
                    dynOff = pOffset
                    dynSize = pFileSz
                }
            }
        } else if (elfClass == 1 && bytes.size >= 52) {
            val phOff = buf.getInt(28).toLong() and 0xFFFFFFFFL
            shOff = buf.getInt(32).toLong() and 0xFFFFFFFFL
            val phEntSize = buf.getShort(42).toInt() and 0xFFFF
            val phNum = buf.getShort(44).toInt() and 0xFFFF
            shEntSize = buf.getShort(46).toInt() and 0xFFFF
            shNum = buf.getShort(48).toInt() and 0xFFFF

            for (i in 0 until phNum) {
                val off = (phOff + i.toLong() * phEntSize).toInt()
                if (off < 0 || off + 32 > bytes.size) continue
                val pType = buf.getInt(off)
                val pOffset = buf.getInt(off + 4).toLong() and 0xFFFFFFFFL
                val pFileSz = buf.getInt(off + 16).toLong() and 0xFFFFFFFFL
                val pAlign = buf.getInt(off + 28).toLong() and 0xFFFFFFFFL
                if (pType == PT_LOAD && pAlign > maxLoadAlign) {
                    maxLoadAlign = pAlign
                } else if (pType == PT_DYNAMIC) {
                    dynOff = pOffset
                    dynSize = pFileSz
                }
            }
        }

        // Parse section headers for .dynsym and its linked .dynstr
        var dynSymOff = 0L
        var dynSymSize = 0L
        var dynSymEntSize = 0L
        var dynStrOff = 0L
        var dynStrSize = 0L

        if (shOff > 0 && shEntSize > 0 && shNum > 0) {
            for (i in 0 until shNum) {
                val off = (shOff + i.toLong() * shEntSize).toInt()
                if (off < 0 || off + (if (elfClass == 2) 64 else 40) > bytes.size) continue
                val shType = buf.getInt(off + 4)
                if (shType == SHT_DYNSYM) {
                    if (elfClass == 2) {
                        dynSymOff = buf.getLong(off + 24)
                        dynSymSize = buf.getLong(off + 32)
                        val linkIdx = buf.getInt(off + 40)
                        dynSymEntSize = buf.getLong(off + 56)
                        val strShOff = (shOff + linkIdx.toLong() * shEntSize).toInt()
                        if (strShOff >= 0 && strShOff + 64 <= bytes.size && buf.getInt(strShOff + 4) == SHT_STRTAB) {
                            dynStrOff = buf.getLong(strShOff + 24)
                            dynStrSize = buf.getLong(strShOff + 32)
                        }
                    } else {
                        dynSymOff = buf.getInt(off + 16).toLong() and 0xFFFFFFFFL
                        dynSymSize = buf.getInt(off + 20).toLong() and 0xFFFFFFFFL
                        val linkIdx = buf.getInt(off + 24)
                        dynSymEntSize = buf.getInt(off + 36).toLong() and 0xFFFFFFFFL
                        val strShOff = (shOff + linkIdx.toLong() * shEntSize).toInt()
                        if (strShOff >= 0 && strShOff + 40 <= bytes.size && buf.getInt(strShOff + 4) == SHT_STRTAB) {
                            dynStrOff = buf.getInt(strShOff + 16).toLong() and 0xFFFFFFFFL
                            dynStrSize = buf.getInt(strShOff + 20).toLong() and 0xFFFFFFFFL
                        }
                    }
                    break
                }
            }
        }

        // Parse DT_NEEDED and DT_SONAME from PT_DYNAMIC
        val dependencies = mutableListOf<String>()
        var soname = name
        if (dynOff > 0 && dynSize > 0 && dynStrOff > 0 && dynStrSize > 0) {
            val entrySize = if (elfClass == 2) 16 else 8
            var pos = dynOff.toInt()
            val end = (dynOff + dynSize).coerceAtMost(bytes.size.toLong()).toInt()
            while (pos + entrySize <= end) {
                val tag = if (elfClass == 2) buf.getLong(pos) else buf.getInt(pos).toLong()
                val value = if (elfClass == 2) buf.getLong(pos + 8) else buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
                if (tag == DT_NULL) break
                if (tag == DT_NEEDED) {
                    val dep = readCString(bytes, dynStrOff.toInt(), dynStrSize.toInt(), value.toInt())
                    if (dep.isNotEmpty() && !dependencies.contains(dep)) dependencies.add(dep)
                } else if (tag == DT_SONAME) {
                    val sn = readCString(bytes, dynStrOff.toInt(), dynStrSize.toInt(), value.toInt())
                    if (sn.isNotEmpty()) soname = sn
                }
                pos += entrySize
            }
        }

        // Parse exported dynamic symbols from .dynsym
        val exported = mutableListOf<ElfSymbolInfo>()
        if (dynSymOff > 0 && dynSymSize > 0 && dynSymEntSize > 0 && dynStrOff > 0 && dynStrSize > 0) {
            val count = (dynSymSize / dynSymEntSize).toInt()
            for (i in 1 until count) {
                val off = (dynSymOff + i.toLong() * dynSymEntSize).toInt()
                if (off < 0 || off + dynSymEntSize > bytes.size) break
                val stName: Int
                val stInfo: Int
                val stShndx: Int
                val stValue: Long
                val stSize: Long

                if (elfClass == 2) {
                    stName = buf.getInt(off)
                    stInfo = buf.get(off + 4).toInt() and 0xFF
                    stShndx = buf.getShort(off + 6).toInt() and 0xFFFF
                    stValue = buf.getLong(off + 8)
                    stSize = buf.getLong(off + 16)
                } else {
                    stName = buf.getInt(off)
                    stValue = buf.getInt(off + 4).toLong() and 0xFFFFFFFFL
                    stSize = buf.getInt(off + 8).toLong() and 0xFFFFFFFFL
                    stInfo = buf.get(off + 12).toInt() and 0xFF
                    stShndx = buf.getShort(off + 14).toInt() and 0xFFFF
                }

                val bind = stInfo shr 4     // 1 = STB_GLOBAL, 2 = STB_WEAK
                val type = stInfo and 0x0F  // 2 = STT_FUNC, 1 = STT_OBJECT
                if (stShndx == 0 || (bind != 1 && bind != 2)) continue

                val symName = readCString(bytes, dynStrOff.toInt(), dynStrSize.toInt(), stName)
                if (symName.isEmpty()) continue

                val typeLabel = when (type) {
                    2 -> "FUNC"
                    1 -> "OBJECT"
                    else -> "SYM"
                }
                val bindLabel = if (bind == 2) "WEAK" else "GLOBAL"
                exported.add(
                    ElfSymbolInfo(
                        name = symName,
                        addressHex = String.format(Locale.US, "0x%x", stValue),
                        typeLabel = typeLabel,
                        bindLabel = bindLabel,
                        sizeBytes = stSize
                    )
                )
            }
        }

        // Sort JNI symbols first so relevant entry points surface immediately.
        val sortedExported = exported.sortedWith(
            compareByDescending<ElfSymbolInfo> {
                it.name.startsWith("JNI_") || it.name.startsWith("Java_")
            }.thenBy { it.name }
        )

        val alignLabel = when {
            maxLoadAlign >= 1024L -> "${maxLoadAlign / 1024L} KB page-aligned"
            maxLoadAlign > 0L -> "$maxLoadAlign B aligned"
            else -> "Not specified"
        }

        val scanMs = (System.nanoTime() - startNs) / 1_000_000.0
        val description = "Parsed directly from $androidLabel package space ($apkName). " +
            "${sortedExported.size} exported dynamic symbols resolved from .dynsym."

        return NativeLibraryReport(
            name = name,
            apkName = apkName,
            abi = abi,
            isBundled = true,
            statusLabel = "BOUND",
            elfClassLabel = elfClassLabel,
            machineLabel = machineLabel,
            summaryDescription = description,
            sourceLocation = sourceLocation,
            sizeBytes = bytes.size.toLong(),
            totalExportedSymbols = sortedExported.size,
            exportedSymbols = sortedExported,
            sha256Full = sha256Full,
            sha256Short = sha256Short,
            soname = soname,
            dependencies = dependencies,
            pageAlignmentLabel = alignLabel,
            scanTimeMs = scanMs,
            androidVersionLabel = androidLabel,
            deviceModel = deviceModel
        )
    }

    private fun readCString(bytes: ByteArray, tableStart: Int, tableSize: Int, offset: Int): String {
        if (offset < 0 || offset >= tableSize) return ""
        val start = tableStart + offset
        val limit = (tableStart + tableSize).coerceAtMost(bytes.size)
        if (start >= limit) return ""
        var end = start
        while (end < limit && bytes[end] != 0.toByte()) {
            end++
        }
        return String(bytes, start, end - start, Charsets.UTF_8)
    }

    private fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }
}
