package com.kumara.cvmaker

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class MainActivity : AppCompatActivity() {

    private lateinit var outerContainer: FrameLayout
    private lateinit var statusBarSpacer: View
    private lateinit var navBarSpacer: View
    private lateinit var webView: WebView
    private var printWebView: WebView? = null
    private var rewardedAd: RewardedAd? = null
    private var isLoadingAd: Boolean = false
    private var rewardEarned: Boolean = false
    private var pendingLayoutId: String = ""
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    // Real Google AdMob Rewarded Ad Unit ID
    private val REWARDED_AD_UNIT_ID = "ca-app-pub-1706345090319837/8831060011"

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        fileUploadCallback?.onReceiveValue(uris)
        fileUploadCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        MobileAds.initialize(this) {
            runOnUiThread { loadRewardedAd() }
        }

        outerContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        statusBarSpacer = View(this)
        navBarSpacer = View(this)

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        rootLayout.addView(statusBarSpacer)
        rootLayout.addView(webView)
        rootLayout.addView(navBarSpacer)
        outerContainer.addView(rootLayout)
        setContentView(outerContainer)

        ViewCompat.setOnApplyWindowInsetsListener(outerContainer) { _, windowInsets ->
            val topInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val bottomInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            )
            val imeInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.ime()
            )

            statusBarSpacer.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                topInsets.top
            )

            val bottomHeight = maxOf(bottomInsets.bottom, imeInsets.bottom)
            navBarSpacer.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                bottomHeight
            )

            windowInsets
        }

        applySystemBarTheme(false)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
        }

        webView.overScrollMode = WebView.OVER_SCROLL_NEVER
        webView.isHorizontalScrollBarEnabled = false

        webView.addJavascriptInterface(AdMobBridge(), "AndroidAdMob")
        webView.addJavascriptInterface(PrintBridge(), "AndroidPrint")
        webView.addJavascriptInterface(ThemeBridge(), "AndroidTheme")

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                }
                fileChooserLauncher.launch(intent)
                return true
            }
        }

        webView.loadUrl("file:///android_asset/index.html")
    }

    @Suppress("DEPRECATION")
    private fun applySystemBarTheme(isDark: Boolean) {
        val barColor = if (isDark) Color.parseColor("#1C1C1E") else Color.parseColor("#F9F9FB")
        statusBarSpacer.setBackgroundColor(barColor)
        navBarSpacer.setBackgroundColor(barColor)
        window.statusBarColor = barColor
        window.navigationBarColor = barColor

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    private fun loadRewardedAd() {
        if (isLoadingAd || rewardedAd != null) return
        isLoadingAd = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(this, REWARDED_AD_UNIT_ID, adRequest, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
                isLoadingAd = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                rewardedAd = null
                isLoadingAd = false
            }
        })
    }

    private fun buildA4PrintAttributes(): PrintAttributes {
        return PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
    }

    override fun onDestroy() {
        printWebView?.destroy()
        printWebView = null
        webView.destroy()
        super.onDestroy()
    }

    inner class AdMobBridge {
        @JavascriptInterface
        fun showRewardedAd(layoutId: String) {
            pendingLayoutId = layoutId.replace(Regex("[^a-zA-Z0-9_-]"), "")
            rewardEarned = false
            runOnUiThread {
                val ad = rewardedAd
                if (ad != null) {
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            rewardedAd = null
                            loadRewardedAd()
                            if (rewardEarned) {
                                rewardEarned = false
                                webView.evaluateJavascript("window.onAdRewardEarned('$pendingLayoutId')", null)
                            }
                        }

                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            rewardedAd = null
                            rewardEarned = false
                            Toast.makeText(this@MainActivity, "Could not show ad. Please try again.", Toast.LENGTH_SHORT).show()
                            loadRewardedAd()
                        }
                    }
                    ad.show(this@MainActivity) {
                        rewardEarned = true
                    }
                } else {
                    Toast.makeText(this@MainActivity, "Ad loading... Please tap again in a moment.", Toast.LENGTH_SHORT).show()
                    loadRewardedAd()
                }
            }
        }
    }

    inner class PrintBridge {
        @JavascriptInterface
        fun printCvHtml(htmlContent: String) {
            runOnUiThread {
                try {
                    printWebView?.let { old ->
                        outerContainer.removeView(old)
                        old.destroy()
                    }

                    val pdfWebView = WebView(this@MainActivity).apply {
                        visibility = View.INVISIBLE
                        setBackgroundColor(Color.WHITE)
                        settings.apply {
                            javaScriptEnabled = false
                            allowFileAccess = true
                            allowContentAccess = true
                            useWideViewPort = false
                            loadWithOverviewMode = false
                        }
                    }

                    printWebView = pdfWebView
                    outerContainer.addView(
                        pdfWebView,
                        0,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )

                    pdfWebView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (view == null || view !== printWebView) return
                            view.postDelayed({
                                if (this@MainActivity.isFinishing || this@MainActivity.isDestroyed || view !== printWebView) {
                                    return@postDelayed
                                }
                                val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                                val printAdapter = view.createPrintDocumentAdapter("CV_Maker_Lanka")
                                printManager.print("CV_Document", printAdapter, buildA4PrintAttributes())
                            }, 350)
                        }
                    }

                    pdfWebView.loadDataWithBaseURL(
                        "file:///android_asset/",
                        htmlContent,
                        "text/html",
                        "UTF-8",
                        null
                    )
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "PDF Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        @JavascriptInterface
        fun printPage() {
            runOnUiThread {
                val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("CV_Maker_Lanka")
                printManager.print("CV_Document", printAdapter, buildA4PrintAttributes())
            }
        }
    }

    inner class ThemeBridge {
        @JavascriptInterface
        fun setDarkMode(isDark: Boolean) {
            runOnUiThread {
                applySystemBarTheme(isDark)
            }
        }
    }
}
