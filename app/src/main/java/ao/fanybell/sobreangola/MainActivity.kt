package ao.isabelaugusto.sobreangola

import android.annotation.SuppressLint
import android.app.Activity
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
import com.google.android.gms.ads.MobileAds
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var gameView: WebView
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: Pair<String, Boolean>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(23, 23, 23)
        window.navigationBarColor = android.graphics.Color.rgb(23, 23, 23)
        MobileAds.initialize(this) {}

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
        setContentView(FrameLayout(this).apply {
            addView(gameView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        })
        gameView.loadUrl("file:///android_asset/index.html")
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
        @JavascriptInterface
        fun speak(message: String) {
            runOnUiThread { performSpeech(message, false) }
        }

        @JavascriptInterface
        fun speakQuestion(message: String) {
            runOnUiThread { performSpeech(message, true) }
        }

        @JavascriptInterface
        fun playEffect(correct: Boolean) {
            runOnUiThread { playNativeEffect(correct) }
        }

        @JavascriptInterface
        fun stopSpeech() {
            runOnUiThread { textToSpeech?.stop() }
        }
    }

    inner class ExitBridge {
        @JavascriptInterface
        fun closeApp() {
            runOnUiThread { finish() }
        }
    }

    inner class AdsBridge {
        @JavascriptInterface fun showRewarded() { }
        @JavascriptInterface fun showInterstitial() { }
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::gameView.isInitialized && gameView.canGoBack()) gameView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::gameView.isInitialized) gameView.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}
