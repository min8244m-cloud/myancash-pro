package com.thuta.library;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private WebView web;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private ValueCallback<Uri[]> fileCallback;
    private NaraEngine nara;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
        tts = new TextToSpeech(this, this);
        nara = new NaraEngine(this);
        nara.setListener(new NaraEngine.Listener() {
            @Override public void onProgress(int pct, String state) {
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript(
                    "window.__naraProgress&&window.__naraProgress(" + pct + ",'" + state + "')", null); });
            }
            @Override public void onDone() {
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript(
                    "window.__androidTtsDone&&window.__androidTtsDone()", null); });
            }
            @Override public void onError(String msg) {
                String m = msg == null ? "" : msg.replace("\\", " ").replace("'", " ")
                        .replace("\n", " ").replace("\r", " ");
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript(
                    "window.__naraProgress&&window.__naraProgress(-1,'error:" + m + "')", null); });
            }
        });
        web = new WebView(this);
        setContentView(web);
        applyAppearanceChrome(initialAppearance());
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                request.grant(request.getResources());
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("*/*");
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(intent, 42);
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 42 && fileCallback != null) {
            Uri[] result = (res == RESULT_OK && data != null && data.getData() != null)
                    ? new Uri[]{data.getData()} : null;
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true;
            int r = tts.setLanguage(new Locale("my", "MM"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault());
            }
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) {
                    runOnUiThread(() -> web.evaluateJavascript(
                            "window.__androidTtsDone&&window.__androidTtsDone()", null));
                }
                @Override public void onError(String id) { onDone(id); }
            });
        }
    }

    public class TtsBridge {
        @JavascriptInterface
        public boolean isAvailable() { return ttsReady || nara.isDownloaded(); }

        @JavascriptInterface
        public boolean naraDownloaded() { return nara.isDownloaded(); }

        @JavascriptInterface
        public void downloadVoice() { nara.download(); }

        @JavascriptInterface
        public void deleteVoice() { nara.deleteVoice(); }

        @JavascriptInterface
        public void speak(String text, float rate, float pitch) {
            if (nara.isDownloaded()) { nara.speak(text, rate, pitch); return; }
            if (tts == null) return;
            tts.setSpeechRate(rate);
            tts.setPitch(pitch);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chunk");
        }

        @JavascriptInterface
        public void stop() { nara.stop(); if (tts != null) tts.stop(); }

        @JavascriptInterface
        public void openTtsSettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                }
            });
        }

        @JavascriptInterface
        public void saveSettings(String json) {
            getSharedPreferences("thuta", MODE_PRIVATE).edit()
                    .putString("settings", json).apply();
        }

        @JavascriptInterface
        public void setAppearance(final String mode) {
            runOnUiThread(() -> applyAppearanceChrome(mode));
        }

        @JavascriptInterface
        public String loadSettings() {
            String v = getSharedPreferences("thuta", MODE_PRIVATE)
                    .getString("settings", "{}");
            return v == null ? "{}" : v;
        }
    }

    private String initialAppearance() {
        String json = getSharedPreferences("thuta", MODE_PRIVATE)
                .getString("settings", "{}");
        if (json == null) json = "{}";
        if (json.contains("\"mode\":\"light\"") || json.contains("\"light\":true")) return "light";
        if (json.contains("\"mode\":\"system\"")) {
            int night = getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            return night == Configuration.UI_MODE_NIGHT_YES ? "dark" : "light";
        }
        return "dark";
    }

    private void applyAppearanceChrome(String mode) {
        boolean light = "light".equals(mode);
        int bg = light ? Color.parseColor("#F7F2E7") : Color.parseColor("#090C0B");
        if (web != null) web.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        int flags = getWindow().getDecorView().getSystemUiVisibility();
        if (light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (nara != null) nara.shutdown();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
