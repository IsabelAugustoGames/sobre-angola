package ao.isabelaugusto.sobreangola

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.view.Gravity
import android.view.View
import android.widget.Button
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var gameView: WebView
    private lateinit var bannerAdView: AdView
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: Pair<String, Boolean>? = null
    private lateinit var consentInformation: ConsentInformation
    private lateinit var privacyOptionsButton: Button
    private var adsInitialized = false

    companion object {
        // IDs oficiais de teste usados nas compilações de desenvolvimento.
        private const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
        private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"
        private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

        // Unidades reais da conta AdMob que será mantida.
        private const val LIVE_BANNER_ID = "ca-app-pub-4443354601991810/1457863262"
        private const val LIVE_REWARDED_ID = "ca-app-pub-4443354601991810/7073364057"
        private const val LIVE_INTERSTITIAL_ID = "ca-app-pub-4443354601991810/7456507432"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(23, 23, 23)
        window.navigationBarColor = android.graphics.Color.rgb(23, 23, 23)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.rgb(23, 23, 23))
        }

        bannerAdView = AdView(this).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = if (BuildConfig.DEBUG) TEST_BANNER_ID else LIVE_BANNER_ID
        }
        val bannerContainer = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(23, 23, 23))
            addView(bannerAdView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ))
        }
        root.addView(bannerContainer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(50)
        ))

        privacyOptionsButton = Button(this).apply {
            text = "Privacidade"
            visibility = View.VISIBLE
            setOnClickListener {
                val options = mutableListOf("Política de Privacidade")
                val canOpenAdPreferences =
                    ::consentInformation.isInitialized &&
                    consentInformation.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                if (canOpenAdPreferences) options.add("Preferências de anúncios")

                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Privacidade")
                    .setItems(options.toTypedArray()) { _, which ->
                        if (which == 0) {
                            startActivity(Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://isabelaugustogames.github.io/sobre-angola/")
                            ))
                        } else if (which == 1 && canOpenAdPreferences) {
                            UserMessagingPlatform.showPrivacyOptionsForm(this@MainActivity) {
                                initializeAdsIfAllowed()
                            }
                        }
                    }
                    .setNegativeButton("Fechar", null)
                    .show()
            }
        }
        root.addView(privacyOptionsButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(42)
        ))

        gameView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(AdsBridge(), "AndroidAds")
            addJavascriptInterface(VoiceBridge(), "AndroidVoice")
            addJavascriptInterface(ExitBridge(), "AndroidExit")
        }
        root.addView(gameView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
        gameView.loadUrl("file:///android_asset/index.html")

        startConsentFlow()

        textToSpeech = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = textToSpeech
                if (engine != null) {
                    val languages = listOf(Locale("pt", "PT"), Locale("pt", "BR"), Locale("pt"))
                    var languageSelected = false
                    for (language in languages) {
                        if (engine.isLanguageAvailable(language) >= TextToSpeech.LANG_AVAILABLE) {
                            engine.language = language
                            languageSelected = true
                            break
                        }
                    }
                    if (!languageSelected) engine.language = Locale.getDefault()
                    engine.setSpeechRate(0.92f)
                    ttsReady = true
                    val pending = pendingSpeech
                    pendingSpeech = null
                    if (pending != null) performSpeech(pending.first, pending.second)
                }
            } else {
                ttsReady = false
                notifyQuestionSpeechFinished()
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun startConsentFlow() {
        consentInformation = UserMessagingPlatform.getConsentInformation(this)
        val parameters = ConsentRequestParameters.Builder().build()

        consentInformation.requestConsentInfoUpdate(
            this,
            parameters,
            {
                updatePrivacyOptionsButton()
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) {
                    initializeAdsIfAllowed()
                }
            },
            {
                updatePrivacyOptionsButton()
                initializeAdsIfAllowed()
            }
        )
    }

    private fun updatePrivacyOptionsButton() {
        if (!::privacyOptionsButton.isInitialized || !::consentInformation.isInitialized) return
        privacyOptionsButton.visibility =
            if (consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) View.VISIBLE
            else View.GONE
    }

    private fun initializeAdsIfAllowed() {
        if (!::consentInformation.isInitialized || !consentInformation.canRequestAds()) return
        if (adsInitialized) return
        adsInitialized = true

        MobileAds.initialize(this) {
            runOnUiThread {
                bannerAdView.loadAd(AdRequest.Builder().build())
                loadRewardedAd()
                loadInterstitialAd()
            }
        }
    }

    private fun sendAdResult(callbackId: String, success: Boolean) {
        val safeId = callbackId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
        runOnUiThread {
            if (::gameView.isInitialized) {
                gameView.evaluateJavascript(
                    "window.__sobreAngolaAdResult && window.__sobreAngolaAdResult('$safeId', $success);",
                    null
                )
            }
        }
    }

    private fun loadRewardedAd() {
        RewardedAd.load(this, if (BuildConfig.DEBUG) TEST_REWARDED_ID else LIVE_REWARDED_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { rewardedAd = null }
            })
    }

    private fun loadInterstitialAd() {
        InterstitialAd.load(this, if (BuildConfig.DEBUG) TEST_INTERSTITIAL_ID else LIVE_INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitialAd = null }
            })
    }

    private fun performSpeech(message: String, isQuestion: Boolean) {
        val engine = textToSpeech
        if (!ttsReady || engine == null) {
            pendingSpeech = Pair(message, isQuestion)
            return
        }
        val utteranceId = if (isQuestion) "question-${System.currentTimeMillis()}" else "message-${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id?.startsWith("question-") == true) notifyQuestionSpeechFinished()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id?.startsWith("question-") == true) notifyQuestionSpeechFinished()
            }
            override fun onError(id: String?, errorCode: Int) {
                if (id?.startsWith("question-") == true) notifyQuestionSpeechFinished()
            }
        })
        engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    private fun notifyQuestionSpeechFinished() {
        if (::gameView.isInitialized) {
            runOnUiThread {
                gameView.evaluateJavascript(
                    "if(window.onNativeQuestionSpeechDone){window.onNativeQuestionSpeechDone();}",
                    null
                )
            }
        }
    }

    private fun playNativeEffect(correct: Boolean) {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
        val toneType = if (correct) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK
        tone.startTone(toneType, 180)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 250)
    }

    inner class VoiceBridge {
        @JavascriptInterface fun speak(message: String) { runOnUiThread { performSpeech(message, false) } }
        @JavascriptInterface fun speakQuestion(message: String) { runOnUiThread { performSpeech(message, true) } }
        @JavascriptInterface fun playEffect(correct: Boolean) { runOnUiThread { playNativeEffect(correct) } }
        @JavascriptInterface fun stopSpeech() { runOnUiThread { textToSpeech?.stop() } }
    }

    inner class ExitBridge {
        @JavascriptInterface fun closeApp() { runOnUiThread { finish() } }
    }

    inner class AdsBridge {
        @JavascriptInterface
        fun showRewarded(callbackId: String) {
            runOnUiThread {
                val ad = rewardedAd
                if (ad == null) {
                    sendAdResult(callbackId, false)
                    loadRewardedAd()
                    return@runOnUiThread
                }
                var earned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        rewardedAd = null
                        sendAdResult(callbackId, earned)
                        loadRewardedAd()
                    }
                    override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                        rewardedAd = null
                        sendAdResult(callbackId, false)
                        loadRewardedAd()
                    }
                }
                ad.show(this@MainActivity) { earned = true }
            }
        }

        @JavascriptInterface
        fun showInterstitial(callbackId: String) {
            runOnUiThread {
                val ad = interstitialAd
                if (ad == null) {
                    sendAdResult(callbackId, false)
                    loadInterstitialAd()
                    return@runOnUiThread
                }
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        interstitialAd = null
                        sendAdResult(callbackId, true)
                        loadInterstitialAd()
                    }
                    override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                        interstitialAd = null
                        sendAdResult(callbackId, false)
                        loadInterstitialAd()
                    }
                }
                ad.show(this@MainActivity)
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::gameView.isInitialized && gameView.canGoBack()) gameView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::bannerAdView.isInitialized) bannerAdView.destroy()
        if (::gameView.isInitialized) gameView.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
