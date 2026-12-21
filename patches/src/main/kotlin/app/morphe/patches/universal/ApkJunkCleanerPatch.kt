/*
 * Forked from https://codeberg.org/kveld9/kveld-morphe-patches (commit 24401dc), GPL-3.0.
 * Copied unchanged for HushGram-Plus except for this header, the category and the note that it isn't selected by default.
 */
package app.morphe.patches.universal

import app.morphe.patcher.patch.rawResourcePatch
import app.morphe.patches.shared.LocaleUtils

private val PROTECTED_EXTENSIONS = setOf(
    "dex", "arsc", "xml", "so", "rsa", "sf", "dsa", "ec"
)

private val PROTECTED_EXACT_PATHS = setOf(
    "AndroidManifest.xml",
    "resources.arsc",
)

private val PROTECTED_ROOT_DIRS = setOf(
    "assets", "res", "lib", "smali",
    "kotlin", // Runtime descriptors for kotlin-reflect, not build junk
)

private val EXACT_JUNK_NAMES = setOf(
    "debugprobeskt.bin",
    "stamp-cert-sha256",
    "version-control-info.textproto",
    "kotlin-tooling-metadata.json",
    "androidsupportmultidexversion.txt",
    "changes",
    "dependencies"
)

private val JUNK_SUFFIXES = listOf(".version", "_version", ".properties", ".proto")
private val META_INF_JUNK_PREFIXES = listOf("license", "notice", "readme")

private fun isProtectedFile(entryPath: String, fileName: String): Boolean {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    if (ext in PROTECTED_EXTENSIONS) return true
    if (entryPath in PROTECTED_EXACT_PATHS) return true
    if (entryPath.startsWith("META-INF/services/")) return true
    if (entryPath.equals("META-INF/MANIFEST.MF", ignoreCase = true)) return true

    val topDir = entryPath.substringBefore('/').lowercase()
    return topDir in PROTECTED_ROOT_DIRS
}

private fun isInCleanableScope(entryPath: String): Boolean =
    '/' !in entryPath || entryPath.startsWith("META-INF/")

private fun isJunkFile(entryPath: String, fileName: String): Boolean {
    if (!isInCleanableScope(entryPath)) return false

    val lowerName = fileName.lowercase()
    if (lowerName in EXACT_JUNK_NAMES) return true
    if (JUNK_SUFFIXES.any { lowerName.endsWith(it) }) return true
    if (!entryPath.startsWith("META-INF/")) return false

    return META_INF_JUNK_PREFIXES.any { lowerName.startsWith(it) }
}

private fun isCleanableJunkEntry(entry: String): Boolean {
    if (entry.endsWith('/')) return false
    val fileName = entry.substringAfterLast('/')
    return !isProtectedFile(entry, fileName) && isJunkFile(entry, fileName)
}

@Suppress("unused")
val apkJunkCleanerPatch = rawResourcePatch(
    name = "Clean App Packaging",
    description = "Removes build metadata, duplicate licenses, and root junk. It isn't selected by default.",
    default = false,
) {
    category("Fixes")
    // Universal patch: applies to any target APK in Morphe Manager / CLI
    execute {
        val entries = listApkEntries("")
        if (entries.isEmpty()) {
            error("[Clean App Packaging] No APK entries found; target APK is missing or empty.")
        }

        var junkFilesCount = 0
        var savedBytes = 0L

        entries.asSequence()
            .filter(::isCleanableJunkEntry)
            .forEach { entry ->
                val file = get(entry)
                val fileSize = file.length()
                delete(entry)
                junkFilesCount++
                savedBytes += fileSize
            }

        if (junkFilesCount == 0) {
            println("[Clean App Packaging] APK root and META-INF are already clean (0 junk files found).")
            return@execute
        }

        val savedFormatted = LocaleUtils.formatBytes(savedBytes)
        println("[Clean App Packaging] Purged $junkFilesCount non-functional build/metadata files -> Saved $savedFormatted")
    }
}
