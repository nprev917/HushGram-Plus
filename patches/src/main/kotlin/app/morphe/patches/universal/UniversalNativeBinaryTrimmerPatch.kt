/*
 * Forked from https://codeberg.org/kveld9/kveld-morphe-patches (commit 24401dc), GPL-3.0.
 * Copied unchanged for HushGram-Plus except for this header, the category and the note that it isn't selected by default.
 */
package app.morphe.patches.universal

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patches.shared.LocaleUtils
import java.io.File

private val CRASH_AND_TRACKING_LIBS = setOf(
    "libcrashlytics.so",
    "libcrashlytics-trampoline.so",
    "libcrashlytics_trampoline.so",
    "libsentry.so",
    "libsentry-android.so",
    "libsentry_android.so",
    "libbugly.so",
    "libfirebase-crashlytics.so",
    "libfirebase_crashlytics.so",
    "libapp-measurement.so",
    "libapp_measurement.so",
    "libplcrashreporter.so",
)

private val DEBUG_AND_PROFILER_LIBS = setOf(
    "libgwp-asan.so",
    "libgwp_asan.so",
    "libprofiler-service.so",
    "libprofiler_service.so",
    "libperfa.so",
    "libperfa_arm.so",
    "libperfa_arm64.so",
    "libsimpleperf.so",
    "libleaktracer.so",
)

private val BANDWIDTH_SHARING_LIBS = setOf("libhopmn.so")

private val EMPTY_STUB_BYTES = byteArrayOf()

private fun zeroBinaryFile(file: File): Long {
    val originalSize = file.length()
    if (originalSize <= 0) return 0L
    file.writeBytes(EMPTY_STUB_BYTES)
    return originalSize
}

@Suppress("unused")
val universalNativeBinaryTrimmerPatch = rawResourcePatch(
    name = "Zero Tracking Libraries",
    description = "Zeroes tracking, crash-reporting, and profiler native libraries in place. It isn't selected by default.",
    default = false,
) {
    category("Privacy")
    // Universal patch: applies to any target APK in Morphe Manager / CLI (no compatibleWith)
    val trimCrashReporters by booleanOption(
        key = "trimCrashReporters",
        default = true,
        title = "Crash reporters",
        description = "Zeroes native crash reporting libraries in place.",
        required = false,
    )

    val trimDebugProfilers by booleanOption(
        key = "trimDebugProfilers",
        default = true,
        title = "Debuggers",
        description = "Zeroes debug memory and profiling libraries in place.",
        required = false,
    )

    val trimBandwidthSharing by booleanOption(
        key = "trimBandwidthSharing",
        default = true,
        title = "Bandwidth-sharing SDKs",
        description = "Zeroes the Honeygain bandwidth monetization native library in place.",
        required = false,
    )

    execute {
        val libEntries = listApkEntries("lib/")
            .filter { !it.endsWith('/') }

        if (libEntries.isEmpty()) {
            println("[Zero Tracking Libraries] lib/ directory not found - skipping safely.")
            return@execute
        }

        val targetLibs = mutableSetOf<String>()
        if (trimCrashReporters ?: true) targetLibs.addAll(CRASH_AND_TRACKING_LIBS)
        if (trimDebugProfilers ?: true) targetLibs.addAll(DEBUG_AND_PROFILER_LIBS)
        if (trimBandwidthSharing ?: true) targetLibs.addAll(BANDWIDTH_SHARING_LIBS)

        if (targetLibs.isEmpty()) {
            println("[Zero Tracking Libraries] All trimming options disabled - skipping.")
            return@execute
        }

        val candidateEntries = libEntries.filter { entry ->
            val name = entry.substringAfterLast('/')
            name.endsWith(".so", ignoreCase = true) && name.lowercase() in targetLibs
        }

        if (candidateEntries.isEmpty()) {
            println("[Zero Tracking Libraries] No candidate tracking or debug native libraries found in lib/ - skipping.")
            return@execute
        }

        var savedBytes = 0L
        val strippedLibs = mutableListOf<String>()

        for (entry in candidateEntries) {
            val file = get(entry)
            val freed = zeroBinaryFile(file)
            if (freed > 0) {
                savedBytes += freed
                strippedLibs.add(entry)
            }
        }

        if (strippedLibs.isEmpty()) {
            println("[Zero Tracking Libraries] Target native libraries were already zeroed.")
            return@execute
        }

        val savedFormatted = LocaleUtils.formatBytes(savedBytes)
        println("[Zero Tracking Libraries] Trimmed ${strippedLibs.size} companion native libraries (${strippedLibs.joinToString(", ")}) -> Saved $savedFormatted")
        println("[Zero Tracking Libraries] Warning: trimmed libs are only safe if nothing loads them eagerly; pair with Universal SDK Blocker (blockCrashReporters) and bandwidth protections (Block Trackers service kill + blockBandwidthSharing cascade) or verify no System.loadLibrary references, otherwise UnsatisfiedLinkError boot crashes follow.")
    }
}
