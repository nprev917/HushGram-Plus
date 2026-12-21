/*
 * Forked from https://github.com/rahul9999xda/morphe-patches (commit 1c978d7), GPL-3.0.
 *
 * The six Telegram 13.4.6 fingerprints Unlock Premium uses, lines 710 to 727 of
 * patches/src/main/kotlin/app/template/patches/telegram/TelegramFingerprints.kt, unchanged
 * except for the package.
 */
package app.morphe.patches.telegram.premium

import app.morphe.patcher.Fingerprint

val Telegram1346TranslationsManualAndroidFingerprint = Fingerprint(
    definingClass = "Lx87;", name = "N2", returnType = "Z", parameters = emptyList(),
)
val Telegram1346TranslationsManualWebFingerprint = Fingerprint(
    definingClass = "Ld97;", name = "N2", returnType = "Z", parameters = emptyList(),
)
val Telegram1346TranslationsAutoAndroidFingerprint = Fingerprint(
    definingClass = "Lx87;", name = "M2", returnType = "Z", parameters = emptyList(),
)
val Telegram1346TranslationsAutoWebFingerprint = Fingerprint(
    definingClass = "Ld97;", name = "M2", returnType = "Z", parameters = emptyList(),
)
val Telegram1346DevicePerformanceClassAndroidFingerprint = Fingerprint(
    definingClass = "Lgaa;", name = "o", returnType = "I", parameters = emptyList(),
)
val Telegram1346DevicePerformanceClassWebFingerprint = Fingerprint(
    definingClass = "Lgba;", name = "o", returnType = "I", parameters = emptyList(),
)
