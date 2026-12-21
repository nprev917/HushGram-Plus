/*
 * Forked from https://codeberg.org/kveld9/kveld-morphe-patches (commit 24401dc), GPL-3.0.
 * Copied unchanged for HushGram-Plus except for this header, the category and the note that it isn't selected by default.
 */
package app.morphe.patches.universal

import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import app.morphe.patches.shared.LocaleUtils
import java.io.File

private const val PRESERVED_PREVIEW_LIMIT = 10

private val RESOURCE_NAME_REGEX = Regex(
    "<(?:string|plurals|string-array|integer-array|array|color|dimen|style|bool|integer|fraction|attr|item)\\b[^>]*\\bname=\"([^\"]+)\"",
)

private class LocaleSlimmerStats(
    var removedDirs: Int = 0,
    var savedBytes: Long = 0L,
    val preservedDirs: MutableList<String> = mutableListOf(),
)

private fun isStayingDirectory(dir: File, keepSet: Set<String>): Boolean {
    val languages = LocaleUtils.extractResourceLanguages(dir.name)
    // Base resources with no language qualifiers are always kept as fallback
    return languages.isEmpty() || languages.any { it in keepSet }
}

private fun collectResourceNames(dirs: Iterable<File>): Set<String> {
    val names = HashSet<String>()
    dirs.forEach { dir -> collectDirectoryResourceNames(dir, names) }
    return names
}

private fun fileResourceName(file: File): String =
    if (file.name.endsWith(".9.png", ignoreCase = true)) {
        file.name.dropLast(6)
    } else {
        file.name.substringBeforeLast('.', file.name)
    }

private fun collectDirectoryResourceNames(dir: File, out: MutableSet<String>) {
    val includeFileNames = !dir.name.startsWith("values")
    dir.walkTopDown()
        .filter { it.isFile }
        .forEach { file ->
            if (includeFileNames) {
                fileResourceName(file).takeIf(String::isNotEmpty)?.let(out::add)
            }
            if (file.extension.equals("xml", ignoreCase = true)) {
                extractXmlResourceNames(file, out)
            }
        }
}

private fun extractXmlResourceNames(file: File, out: MutableSet<String>) {
    val content = file.readText(Charsets.UTF_8)
    RESOURCE_NAME_REGEX.findAll(content).forEach { match ->
        out.add(match.groupValues[1])
    }
}

private fun pruneCandidateDirectory(
    dir: File,
    stayingNames: Set<String>,
    stats: LocaleSlimmerStats,
) {
    val names = collectResourceNames(listOf(dir))
    if (names.any { it !in stayingNames }) {
        stats.preservedDirs.add(dir.name)
        return
    }

    val dirSize = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    if (dir.deleteRecursively()) {
        stats.removedDirs++
        stats.savedBytes += dirSize
    }
}

private fun prunePackageLocales(
    resDir: File,
    keepSet: Set<String>,
    stats: LocaleSlimmerStats,
) {
    val dirs = resDir.listFiles { file -> file.isDirectory } ?: return
    val (staying, candidates) = dirs.partition { isStayingDirectory(it, keepSet) }
    if (candidates.isNotEmpty()) {
        val stayingNames = collectResourceNames(staying)
        candidates.forEach { pruneCandidateDirectory(it, stayingNames, stats) }
    }
    cleanEmptyValuesDirectories(resDir)
}

private fun logPreservedDirs(preservedDirs: List<String>) {
    if (preservedDirs.isEmpty()) return
    val preview = preservedDirs.take(PRESERVED_PREVIEW_LIMIT).joinToString(", ")
    val extra = if (preservedDirs.size > PRESERVED_PREVIEW_LIMIT) {
        ", ... (+${preservedDirs.size - PRESERVED_PREVIEW_LIMIT} more)"
    } else {
        ""
    }
    println(
        "[Remove Extra Languages (Universal)] Preserved ${preservedDirs.size} locale dir(s) with resources missing from every kept directory: $preview$extra.",
    )
}

private fun cleanEmptyValuesDirectories(resDir: File) {
    resDir.walkBottomUp()
        .filter { it.isDirectory && it != resDir && it.name.startsWith("values") && it.listFiles()?.isEmpty() == true }
        .forEach { it.delete() }
}

@Suppress("unused")
val localeResourceSlimmerPatch = resourcePatch(
    name = "Remove Extra Languages (Universal)",
    description = "Deletes translation folders for languages you do not keep. It isn't selected by default.",
    default = false,
) {
    category("Fixes")
    // Universal patch: applies to any target APK in Morphe Manager / CLI
    val targetLocales by stringOption(
        key = "locales",
        title = "Languages to keep",
        description = "Comma-separated language codes to preserve (e.g. 'en, es, pt, fr, de'). English fallback is always retained.",
        default = "en",
        required = false,
    )

    execute {
        val mainRes = get("res")
        val packages = LocaleUtils.resolveResourcePackages(mainRes, packageMetadata.packageName)
        if (packages.isEmpty()) {
            println("[Remove Extra Languages (Universal)] res/ directory not found - skipping safely.")
            return@execute
        }

        val keepSet = LocaleUtils.parseTargetLocales(targetLocales, defaultLocales = setOf("en", "en-us"))
        val stats = LocaleSlimmerStats()

        for (pkg in packages) {
            decode("res/values*", packageName = pkg.name)
            prunePackageLocales(pkg.resDir, keepSet, stats)
        }

        logPreservedDirs(stats.preservedDirs)

        val packageSuffix = if (packages.size > 1) " across ${packages.size} resource packages" else ""
        val keptSummary = keepSet.sorted().joinToString(", ")

        if (stats.removedDirs == 0) {
            println("[Remove Extra Languages (Universal)] No non-target localization directories found to strip$packageSuffix (kept: $keptSummary).")
            return@execute
        }

        val savedFormatted = LocaleUtils.formatBytes(stats.savedBytes)
        println("[Remove Extra Languages (Universal)] Stripped ${stats.removedDirs} localization dirs$packageSuffix (kept: $keptSummary) -> Saved $savedFormatted")
    }
}
