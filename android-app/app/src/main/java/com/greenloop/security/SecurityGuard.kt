package com.greenloop.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Debug
import com.greenloop.BuildConfig
import java.io.File

data class TamperReport(
    val isDebuggerAttached: Boolean,
    val isDebuggableFlagSet: Boolean,
    val isRooted: Boolean,
    val isHookDetected: Boolean
) {
    val isCompromisedInRelease: Boolean
        get() = !BuildConfig.DEBUG && (isDebuggerAttached || isDebuggableFlagSet || isRooted || isHookDetected)
}

object SecurityGuard {
    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")
    private val IDENTIFIER_REGEX = Regex("^[a-z][a-z0-9_]{1,63}$")

    private val ALLOWED_TABLES = setOf(
        "products",
        "product_care_guides",
        "user_products",
        "latest_events",
        "profiles",
        "follows",
        "blocks",
        "reward_ledger",
        "reward_offers",
        "posts",
        "post_likes",
        "reports",
        "notifications",
        "leaderboard_snapshots"
    )

    private val ROOT_PATHS = arrayOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/system/app/Superuser.apk",
        "/system/bin/.ext/.su"
    )

    fun isValidUuid(value: String): Boolean = UUID_REGEX.matches(value.trim())

    fun requireUuid(value: String, label: String = "id"): String {
        val clean = value.trim()
        require(UUID_REGEX.matches(clean)) { "Invalid $label format" }
        return clean
    }

    fun requireSafeTable(table: String): String {
        val clean = table.trim()
        require(ALLOWED_TABLES.contains(clean)) { "Disallowed table reference: $clean" }
        return clean
    }

    fun requireSafeRpc(name: String): String {
        val clean = name.trim()
        require(IDENTIFIER_REGEX.matches(clean)) { "Invalid RPC name" }
        return clean
    }

    fun sanitizeText(value: String, maxLen: Int): String {
        return value
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]"), "")
            .trim()
            .take(maxLen)
    }

    fun inspectDevice(context: Context): TamperReport {
        val debugger = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val debuggableFlag = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val rooted = ROOT_PATHS.any { runCatching { File(it).exists() }.getOrDefault(false) }
        val hooked = detectHookArtifacts()
        return TamperReport(
            isDebuggerAttached = debugger,
            isDebuggableFlagSet = debuggableFlag,
            isRooted = rooted,
            isHookDetected = hooked
        )
    }

    fun isRuntimeTrusted(context: Context): Boolean = !inspectDevice(context).isCompromisedInRelease

    private fun detectHookArtifacts(): Boolean {
        val stackHook = Thread.currentThread().stackTrace.any { el ->
            val cls = el.className.lowercase()
            cls.contains("xposed") || cls.contains("frida") || cls.contains("substrate")
        }
        if (stackHook) return true

        return runCatching {
            val maps = File("/proc/self/maps")
            if (!maps.exists()) return@runCatching false
            maps.bufferedReader().useLines { lines ->
                lines.any { line ->
                    val low = line.lowercase()
                    low.contains("frida-agent") || low.contains("frida-gadget") || low.contains("xposedbridge")
                }
            }
        }.getOrDefault(false)
    }
}
