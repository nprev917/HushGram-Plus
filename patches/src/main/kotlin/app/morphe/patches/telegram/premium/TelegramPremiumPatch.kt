/*
 * Forked from https://github.com/rahul9999xda/morphe-patches (commit 1c978d7), GPL-3.0.
 *
 * Changed for HushGram-Plus: moved to app.morphe.patches.telegram.premium, declared with
 * bytecodePatch so HushTelegram's patch-name checks see it, given the "Settings" category, and
 * pointed at HushTelegram's own Telegram 13.4.6 compatibilities (Google Play and telegram.org,
 * not Plus Messenger). The dependency on rahul9999xda's signature spoofing chain is removed;
 * HushTelegram's own integrity patches are separate. The hand-written constant returns are
 * written with returnEarly, which checks the return type and the frame, as HushTelegram's tests require.
 */
package app.morphe.patches.telegram.premium

import app.morphe.patcher.Fingerprint
import app.morphe.util.returnEarly
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.shared.compat.AppCompatibilities

import app.morphe.patches.telegram.premium.Telegram1346TranslationsManualAndroidFingerprint
import app.morphe.patches.telegram.premium.Telegram1346TranslationsManualWebFingerprint
import app.morphe.patches.telegram.premium.Telegram1346TranslationsAutoAndroidFingerprint
import app.morphe.patches.telegram.premium.Telegram1346TranslationsAutoWebFingerprint
import app.morphe.patches.telegram.premium.Telegram1346DevicePerformanceClassAndroidFingerprint
import app.morphe.patches.telegram.premium.Telegram1346DevicePerformanceClassWebFingerprint

private val telegram1346PremiumUserAndroidFingerprint = Fingerprint(
    definingClass = "Lx87;", name = "F2", returnType = "Z",
    parameters = listOf("Lorg/telegram/tgnet/TLRPC\$User;"),
)
private val telegram1346PremiumUserWebFingerprint = Fingerprint(
    definingClass = "Ld97;", name = "F2", returnType = "Z",
    parameters = listOf("Lorg/telegram/tgnet/TLRPC\$User;"),
)
private val telegram1346UserConfigPremiumAndroidFingerprint = Fingerprint(
    definingClass = "La6c;", name = "p", returnType = "Z", parameters = emptyList(),
)
private val telegram1346UserConfigPremiumWebFingerprint = Fingerprint(
    definingClass = "Le7c;", name = "p", returnType = "Z", parameters = emptyList(),
)
private val telegram1346UserConfigHasPremiumOnAccountsAndroidFingerprint = Fingerprint(
    definingClass = "La6c;", name = "n", returnType = "Z", parameters = emptyList(),
)
private val telegram1346UserConfigHasPremiumOnAccountsWebFingerprint = Fingerprint(
    definingClass = "Le7c;", name = "n", returnType = "Z", parameters = emptyList(),
)

@Suppress("unused")
val telegramPremiumPatch = bytecodePatch(
    name = "Unlock Premium",
    description = "Unlocks Telegram 13.4.6 local Premium entitlement gates and available Premium conveniences.",
) {
    category("Settings")
    compatibleWith(*AppCompatibilities.telegramOnly())

    execute {
        // Select only fingerprints belonging to Telegram Android/Web targets.
        val premiumUserMethod = requireNotNull(
            telegram1346PremiumUserAndroidFingerprint.methodOrNull
                ?: telegram1346PremiumUserWebFingerprint.methodOrNull,
        ) { "Missing Telegram 13.4.6 MessagesController.isPremiumUser(User)Z gate" }

        premiumUserMethod.returnEarly(true)

        // Telegram 13.4.6 also gates Premium UI and feature availability through
        // UserConfig.isPremium(). The 2.8.2 migration retained its exact Android/Web
        // fingerprints but accidentally stopped applying the hook, leaving the paywall
        // path enabled even while MessagesController.isPremiumUser(User) was forced true.
        val androidUserConfigPremium = telegram1346UserConfigPremiumAndroidFingerprint.methodOrNull
        val webUserConfigPremium = telegram1346UserConfigPremiumWebFingerprint.methodOrNull
        require((androidUserConfigPremium != null).xor(webUserConfigPremium != null)) {
            "Expected exactly one Telegram 13.4.6 UserConfig.isPremium()Z target; " +
                "Android=${androidUserConfigPremium != null}, Web=${webUserConfigPremium != null}"
        }
        val userConfigPremiumMethod = androidUserConfigPremium ?: webUserConfigPremium!!
        val expectedUserConfigOwner = if (androidUserConfigPremium != null) "La6c;" else "Le7c;"
        require(userConfigPremiumMethod.definingClass == expectedUserConfigOwner &&
            userConfigPremiumMethod.name == "p" &&
            userConfigPremiumMethod.parameterTypes.isEmpty() &&
            userConfigPremiumMethod.returnType == "Z") {
            "Telegram 13.4.6 UserConfig.isPremium()Z fingerprint resolved to an unexpected method"
        }
        userConfigPremiumMethod.returnEarly(true)

        // R8 13.4.6 moved UserConfig.hasPremiumOnAccounts() into an obfuscated
        // static helper. It aggregates isPremium() across accounts and is a
        // separate client-side gate from the per-account p() method above.
        val userConfigHasPremiumOnAccounts = requireNotNull(
            telegram1346UserConfigHasPremiumOnAccountsAndroidFingerprint.methodOrNull
                ?: telegram1346UserConfigHasPremiumOnAccountsWebFingerprint.methodOrNull,
        ) { "Missing Telegram 13.4.6 UserConfig.hasPremiumOnAccounts()Z fingerprint" }
        userConfigHasPremiumOnAccounts.returnEarly(true)

        // Translation toggles are present in the Telegram and Telegram Web targets.
        val translationsManual = requireNotNull(
            Telegram1346TranslationsManualAndroidFingerprint.methodOrNull
                ?: Telegram1346TranslationsManualWebFingerprint.methodOrNull,
        ) { "Missing Telegram 13.4.6 manual translation entitlement gate" }
        translationsManual?.returnEarly(true)

        val translationsAuto = requireNotNull(
            Telegram1346TranslationsAutoAndroidFingerprint.methodOrNull
                ?: Telegram1346TranslationsAutoWebFingerprint.methodOrNull,
        ) { "Missing Telegram 13.4.6 automatic translation entitlement gate" }
        translationsAuto?.returnEarly(true)

        val devicePerformanceClass = requireNotNull(
            Telegram1346DevicePerformanceClassAndroidFingerprint.methodOrNull
                ?: Telegram1346DevicePerformanceClassWebFingerprint.methodOrNull,
        ) { "Missing Telegram 13.4.6 device performance class accessor" }
        devicePerformanceClass?.returnEarly(2)
    }
}
