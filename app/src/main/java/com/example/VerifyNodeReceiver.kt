package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NodeDeviceProperties(
    val nodeId: String = VerifyNodeReceiver.DEFAULT_NODE_ID,
    val operatorRfc: String = VerifyNodeReceiver.DEFAULT_OPERATOR_RFC,
    val model: String,
    val androidRelease: String,
    val cpuAbi: String,
    val manufacturer: String,
    val sdkInt: Int,
    val resultCode: Int = Activity.RESULT_OK,
    val timestamp: String,
    val rawJson: String
) {
    fun toPromptSummary(): String = buildString {
        appendLine("Verificación real desde Android (receptor ${VerifyNodeReceiver.ACTION_VERIFY_NODE}):")
        appendLine("- Nodo: $nodeId")
        appendLine("- Operador RFC: $operatorRfc")
        appendLine("- ro.product.model: $model")
        appendLine("- ro.build.version.release: $androidRelease")
        appendLine("- ro.product.cpu.abi: $cpuAbi")
        appendLine("- manufacturer: $manufacturer")
        appendLine("- sdk_int: $sdkInt")
        appendLine("- ordered_broadcast_result_code: $resultCode")
        appendLine("- logcat_tag: ${VerifyNodeReceiver.LOG_TAG}")
        appendLine("- timestamp: $timestamp")
    }
}

object AndroidSystemProps {
    const val PROP_MODEL = "ro.product.model"
    const val PROP_RELEASE = "ro.build.version.release"
    const val PROP_CPU_ABI = "ro.product.cpu.abi"
    const val PROP_MANUFACTURER = "ro.product.manufacturer"

    @SuppressLint("PrivateApi")
    fun getProp(key: String, fallback: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val getMethod = clazz.getMethod("get", String::class.java, String::class.java)
            val value = getMethod.invoke(null, key, "") as? String
            if (!value.isNullOrBlank()) value else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    fun readSnapshot(
        resultCode: Int = Activity.RESULT_OK,
        timestamp: String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
    ): NodeDeviceProperties {
        val model = getProp(PROP_MODEL, Build.MODEL.orEmpty().ifBlank { "unknown" })
        val release = getProp(PROP_RELEASE, Build.VERSION.RELEASE.orEmpty().ifBlank { "unknown" })
        val abiFallback = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }
        val cpuAbi = getProp(PROP_CPU_ABI, abiFallback)
        val manufacturer = getProp(PROP_MANUFACTURER, Build.MANUFACTURER.orEmpty().ifBlank { "unknown" })

        val json = JSONObject().apply {
            put("node", VerifyNodeReceiver.DEFAULT_NODE_ID)
            put("operator", VerifyNodeReceiver.DEFAULT_OPERATOR_RFC)
            put("action", VerifyNodeReceiver.ACTION_VERIFY_NODE)
            put("logcat_tag", VerifyNodeReceiver.LOG_TAG)
            put(PROP_MODEL, model)
            put(PROP_RELEASE, release)
            put(PROP_CPU_ABI, cpuAbi)
            put(PROP_MANUFACTURER, manufacturer)
            put("sdk_int", Build.VERSION.SDK_INT)
            put("result_code", resultCode)
            put("timestamp", timestamp)
        }.toString()

        return NodeDeviceProperties(
            model = model,
            androidRelease = release,
            cpuAbi = cpuAbi,
            manufacturer = manufacturer,
            sdkInt = Build.VERSION.SDK_INT,
            resultCode = resultCode,
            timestamp = timestamp,
            rawJson = json
        )
    }

    fun getPropLineMap(): Map<String, String> {
        val snap = readSnapshot()
        return linkedMapOf(
            PROP_MODEL to snap.model,
            PROP_RELEASE to snap.androidRelease,
            PROP_CPU_ABI to snap.cpuAbi,
            PROP_MANUFACTURER to snap.manufacturer,
            "ro.build.version.sdk" to snap.sdkInt.toString()
        )
    }
}

class VerifyNodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_VERIFY_NODE) return

        val props = AndroidSystemProps.readSnapshot(resultCode = Activity.RESULT_OK)

        Log.i(
            LOG_TAG,
            "VERIFY_NODE | node=${props.nodeId} | " +
                "${AndroidSystemProps.PROP_MODEL}=${props.model} | " +
                "${AndroidSystemProps.PROP_RELEASE}=${props.androidRelease} | " +
                "${AndroidSystemProps.PROP_CPU_ABI}=${props.cpuAbi} | " +
                "sdk=${props.sdkInt} | ts=${props.timestamp}"
        )

        if (isOrderedBroadcast) {
            val extras = Bundle().apply {
                putString("node", props.nodeId)
                putString("operator", props.operatorRfc)
                putString(AndroidSystemProps.PROP_MODEL, props.model)
                putString(AndroidSystemProps.PROP_RELEASE, props.androidRelease)
                putString(AndroidSystemProps.PROP_CPU_ABI, props.cpuAbi)
                putString(AndroidSystemProps.PROP_MANUFACTURER, props.manufacturer)
                putInt("sdk_int", props.sdkInt)
                putString("timestamp", props.timestamp)
                putString("json", props.rawJson)
            }
            setResult(Activity.RESULT_OK, props.rawJson, extras)
        }
    }

    companion object {
        const val ACTION_VERIFY_NODE = "mx.kumi.ai.VERIFY_NODE"
        const val LOG_TAG = "KumiVerifyNode"
        const val DEFAULT_NODE_ID = "MX-SQ-3000_G6"
        const val DEFAULT_OPERATOR_RFC = "CALF8712186T5"

        fun sendOrderedVerifyBroadcast(
            context: Context,
            onResult: (NodeDeviceProperties) -> Unit
        ) {
            val intent = Intent(ACTION_VERIFY_NODE).apply {
                setPackage(context.packageName)
            }
            val resultReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, resIntent: Intent) {
                    val code = resultCode
                    val extras = getResultExtras(true)
                    val data = resultData

                    val model = extras.getString(AndroidSystemProps.PROP_MODEL)
                    val release = extras.getString(AndroidSystemProps.PROP_RELEASE)
                    val cpuAbi = extras.getString(AndroidSystemProps.PROP_CPU_ABI)
                    val manufacturer = extras.getString(AndroidSystemProps.PROP_MANUFACTURER)
                    val sdkInt = extras.getInt("sdk_int", Build.VERSION.SDK_INT)
                    val timestamp = extras.getString("timestamp")

                    val resolved = if (
                        !model.isNullOrBlank() &&
                        !release.isNullOrBlank() &&
                        !cpuAbi.isNullOrBlank() &&
                        !data.isNullOrBlank()
                    ) {
                        NodeDeviceProperties(
                            nodeId = extras.getString("node") ?: DEFAULT_NODE_ID,
                            operatorRfc = extras.getString("operator") ?: DEFAULT_OPERATOR_RFC,
                            model = model,
                            androidRelease = release,
                            cpuAbi = cpuAbi,
                            manufacturer = manufacturer.orEmpty().ifBlank { Build.MANUFACTURER.orEmpty() },
                            sdkInt = sdkInt,
                            resultCode = code,
                            timestamp = timestamp.orEmpty().ifBlank {
                                SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
                            },
                            rawJson = data
                        )
                    } else {
                        AndroidSystemProps.readSnapshot(resultCode = code)
                    }
                    onResult(resolved)
                }
            }

            context.sendOrderedBroadcast(
                intent,
                null,
                resultReceiver,
                Handler(Looper.getMainLooper()),
                Activity.RESULT_CANCELED,
                null,
                null
            )
        }
    }
}
