package de.flinkeldein.spielzettel

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.webkit.WebViewAssetLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

/**
 * Einziger Bildschirm: oben das Werbebanner, darunter die fest eingebauten Spielzettel im WebView.
 * Ablauf: Einwilligung → Werbung; der Zettel lädt parallel und funktioniert auch ohne Internet.
 */
class MainActivity : ComponentActivity() {

    private val consentManager by lazy { ConsentManager(this) }
    private lateinit var adContainer: FrameLayout
    private lateinit var webView: WebView
    private var adView: AdView? = null
    private var pageRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Kein enableEdgeToEdge(): löst in der Play Console Warnungen aus (siehe Bilder-Sudoku).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        buildLayout()
        onBackPressedDispatcher.addCallback(this) {
            webView.evaluateJavascript("window.spielzettelBack?.() ?? false") { handled ->
                if (handled != "true") moveTaskToBack(true)
            }
        }

        // Wer schon zugestimmt hat, sieht die Werbung sofort; der Abgleich läuft trotzdem.
        showBannerIfAllowed()
        consentManager.loadAndShowIfRequired {
            showBannerIfAllowed()
            webView.evaluateJavascript("window.spielzettelRefreshHome?.()", null)
        }

        val savedUrl = savedInstanceState?.getString(STATE_URL)
        if (savedUrl != null) {
            openPage(savedUrl)
        } else {
            StartGame.load(this) { game ->
                openPage(if (game == null) START_URL else "$START_URL?spiel=${Uri.encode(game)}")
            }
            // Antwortet Google Play nicht, startet die App trotzdem.
            webView.postDelayed({ openPage(START_URL) }, REFERRER_TIMEOUT_MS)
        }
    }

    // ─── Aufbau ─────────────────────────────────────────────────────────────

    private fun buildLayout() {
        adContainer = FrameLayout(this).apply {
            isVisible = false
            setBackgroundColor(getColor(R.color.background))
            // Abstand zum Zurück-Pfeil darunter, damit niemand aus Versehen auf die Werbung tippt
            val gap = dp(8)
            setPadding(0, gap, 0, gap)
        }
        webView = createWebView()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.accent))
            addView(adContainer, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(webView, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        setBackgroundColor(getColor(R.color.background))
        // Im WebView läuft nur mitgelieferter Code, fremde Adressen öffnen im Browser.
        addJavascriptInterface(WebBridge(), "SpielzettelApp")

        val assets = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assets.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == WebViewAssetLoader.DEFAULT_DOMAIN) return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                return true
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .setOnDismissListener { result.confirm() }
                    .show()
                return true
            }

            override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                    .setNegativeButton(android.R.string.cancel, null)
                    // Nach confirm() bleibt cancel() ohne Wirkung
                    .setOnDismissListener { result.cancel() }
                    .show()
                return true
            }
        }
    }

    private fun openPage(url: String) {
        if (pageRequested || isDestroyed) return
        pageRequested = true
        webView.loadUrl(url)
    }

    /** Methoden, die die Web-App aufruft (js/app.js). Aufrufe kommen nicht auf dem Haupt-Thread an. */
    private inner class WebBridge {
        @JavascriptInterface
        fun privacyOptionsRequired(): Boolean = consentManager.privacyOptionsRequired

        @JavascriptInterface
        fun showPrivacyOptions() = runOnUiThread { consentManager.showPrivacyOptions() }
    }

    // ─── Werbung ────────────────────────────────────────────────────────────

    private fun showBannerIfAllowed() {
        if (adView != null || isDestroyed || !consentManager.canRequestAds) return
        val banner = AdView(this).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = BuildConfig.ADMOB_BANNER_ID
        }
        adView = banner
        // Platz sofort fest reservieren, damit beim Laden der Werbung nichts verrutscht
        adContainer.addView(banner, FrameLayout.LayoutParams(WRAP_CONTENT, dp(AdSize.BANNER.height), Gravity.CENTER))
        adContainer.isVisible = true
        MobileAds.initialize(this) { if (!isDestroyed) banner.loadAd(AdRequest.Builder().build()) }
    }

    // ─── Lebenszyklus ───────────────────────────────────────────────────────

    override fun onResume() {
        super.onResume()
        adView?.resume()
    }

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.url?.let { outState.putString(STATE_URL, it) }
    }

    override fun onDestroy() {
        adView?.destroy()
        webView.destroy()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        // Die Punkte liegen im localStorage dieser Adresse. Ändert sie sich, sind alle Spiele weg.
        const val START_URL = "https://${WebViewAssetLoader.DEFAULT_DOMAIN}/assets/web/index.html"
        const val STATE_URL = "url"
        const val REFERRER_TIMEOUT_MS = 3_000L
    }
}
