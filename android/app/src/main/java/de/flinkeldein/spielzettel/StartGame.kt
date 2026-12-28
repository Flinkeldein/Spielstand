package de.flinkeldein.spielzettel

import android.content.Context
import androidx.core.content.edit
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse
import com.android.installreferrer.api.InstallReferrerStateListener
import java.net.URLDecoder

/**
 * Findet heraus, über welchen Store-Link die App installiert wurde.
 *
 * Ein Link wie `…/details?id=de.flinkeldein.spielzettel&listing=romme&referrer=spiel%3Dromme`
 * liefert „romme“. Wer die App über die Play-Suche findet, bringt keinen Wert mit; dann fragt
 * die Web-App beim ersten Start selbst nach dem Spiel.
 */
object StartGame {

    private const val PREFS = "start"
    private const val KEY_CHECKED = "referrer_checked"

    /** Ruft [onResult] genau einmal auf, mit der Spiel-ID oder null. Fragt Google Play nur nach der Installation. */
    fun load(context: Context, onResult: (String?) -> Unit) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_CHECKED, false)) return onResult(null)

        val client = InstallReferrerClient.newBuilder(context.applicationContext).build()
        var finished = false
        fun finish(game: String?) {
            if (finished) return
            finished = true
            runCatching { client.endConnection() }
            onResult(game)
        }

        // startConnection wirft auf manchen Geräten ohne Play Store eine SecurityException.
        runCatching {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    val game = if (responseCode == InstallReferrerResponse.OK) {
                        runCatching { client.installReferrer.installReferrer }.getOrNull()?.let(::parse)
                    } else null
                    // Nur bei vorübergehenden Störungen beim nächsten Start noch einmal fragen
                    if (responseCode != InstallReferrerResponse.SERVICE_UNAVAILABLE) {
                        prefs.edit { putBoolean(KEY_CHECKED, true) }
                    }
                    finish(game)
                }

                override fun onInstallReferrerServiceDisconnected() = finish(null)
            })
        }.onFailure { finish(null) }
    }

    /** Liest `spiel=…` aus dem Referrer. Ob es das Spiel gibt, prüft die Web-App. */
    internal fun parse(referrer: String): String? =
        referrer.split('&')
            .firstOrNull { it.startsWith("spiel=") }
            ?.substringAfter('=')
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?.lowercase()
            ?.takeIf { it.matches(Regex("[a-z0-9_-]{1,40}")) }
}
