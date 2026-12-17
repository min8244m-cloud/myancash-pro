
package com.thuta.library
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.*
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var web: WebView
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        tts = TextToSpeech(this, this)
        web = WebView(this)
        setContentView(web)
        with(web.settings) {
            javaScriptEnabled = true; domStorageEnabled = true; databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false; allowFileAccess = true
            loadWithOverviewMode = true; useWideViewPort = true
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) { request.grant(request.resources) }
            override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<android.net.Uri>>?, params: FileChooserParams?): Boolean {
                fileCallback = cb
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE) }
                startActivityForResult(intent, 42); return true
            }
        }
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(TtsBridge(), "AndroidTTS")
        web.loadUrl("file:///android_asset/index.html")
    }
    private var fileCallback: ValueCallback<Array<android.net.Uri>>? = null
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 42) { fileCallback?.onReceiveValue(if (res == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null); fileCallback = null }
    }
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            val r = tts?.setLanguage(Locale("my", "MM"))
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.language = Locale.getDefault()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { runOnUiThread { web.evaluateJavascript("window.__androidTtsDone&&window.__androidTtsDone()", null) } }
                @Deprecated("deprecated") override fun onError(id: String?) { onDone(id) }
            })
        }
    }
    inner class TtsBridge {
        @JavascriptInterface fun isAvailable(): Boolean = ttsReady
        @JavascriptInterface fun speak(text: String, rate: Float, pitch: Float) {
            tts?.setSpeechRate(rate); tts?.setPitch(pitch)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chunk")
        }
        @JavascriptInterface fun stop() { tts?.stop() }
        @JavascriptInterface fun openTtsSettings() {
            try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
            catch (e: Exception) { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
        }
        @JavascriptInterface fun saveSettings(json: String) {
            getSharedPreferences("thuta", MODE_PRIVATE).edit().putString("settings", json).apply()
        }
        @JavascriptInterface fun loadSettings(): String =
            getSharedPreferences("thuta", MODE_PRIVATE).getString("settings", "{}") ?: "{}"
    }
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}
