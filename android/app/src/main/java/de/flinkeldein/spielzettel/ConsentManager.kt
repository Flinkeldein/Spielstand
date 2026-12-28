package de.flinkeldein.spielzettel

import android.app.Activity
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Einwilligung nach DSGVO über Googles User Messaging Platform (UMP), Ablauf wie in Bilder-Sudoku. */
class ConsentManager(private val activity: Activity) {

    private val consentInformation: ConsentInformation = UserMessagingPlatform.getConsentInformation(activity)

    val canRequestAds: Boolean
        get() = consentInformation.canRequestAds()

    /** True, wenn die App einen Weg anbieten muss, die Einwilligung später zu ändern. */
    val privacyOptionsRequired: Boolean
        get() = consentInformation.privacyOptionsRequirementStatus == PrivacyOptionsRequirementStatus.REQUIRED

    /** Zeigt bei Bedarf den Dialog. [onComplete] kommt auch bei Fehlern, etwa ohne Internet. */
    fun loadAndShowIfRequired(onComplete: () -> Unit) {
        val params = ConsentRequestParameters.Builder().apply {
            if (BuildConfig.DEBUG) {
                // Im Emulator so tun, als wären wir in der EU, damit der Dialog erscheint.
                setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity)
                        .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                        .build()
                )
            }
        }.build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { onComplete() } },
            { onComplete() }
        )
    }

    fun showPrivacyOptions() = UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
}
