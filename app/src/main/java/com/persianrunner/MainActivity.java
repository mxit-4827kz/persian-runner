package com.persianrunner;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {

    private static final String PREFS_NAME = "persian_runner_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final String KEY_TOTAL_COINS = "total_coins";
    private static final String KEY_QUALITY = "quality_preset";
    private static final String INTRO_PHRASE = "ساخته شده توسط امیرحسین آفریده";

    private WebView webView;
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean pendingIntroSpeak = false;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        try {
            tts = new TextToSpeech(this, this);
        } catch (Throwable ignored) {
            tts = null;
        }

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(Color.parseColor("#0B1930"));
        window.setNavigationBarColor(Color.parseColor("#0B1930"));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(params);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B1930"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0B1930"));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);

        webView.addJavascriptInterface(new AndroidBridge(), "PersianRunnerBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                applyImmersiveMode();
            }
        });

        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);
        applyImmersiveMode();

        if (savedInstanceState == null) {
            webView.loadUrl("file:///android_asset/index.html");
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            try {
                int res = tts.setLanguage(new Locale("fa", "IR"));
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    res = tts.setLanguage(new Locale("fa"));
                }
                tts.setSpeechRate(0.92f);
                tts.setPitch(0.96f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}

                    @Override
                    public void onDone(String utteranceId) {
                        notifyIntroDone();
                    }

                    @Override
                    public void onError(String utteranceId) {
                        notifyIntroDone();
                    }
                });
                ttsReady = (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED);
                if (pendingIntroSpeak && ttsReady) {
                    pendingIntroSpeak = false;
                    doSpeakIntro();
                } else if (pendingIntroSpeak) {
                    pendingIntroSpeak = false;
                }
            } catch (Throwable ignored) {
                ttsReady = false;
            }
        }
    }

    private void doSpeakIntro() {
        if (!ttsReady || tts == null) return;
        try {
            Bundle params = new Bundle();
            params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "afarideh_intro");
            tts.speak(INTRO_PHRASE, TextToSpeech.QUEUE_FLUSH, params, "afarideh_intro");
        } catch (Throwable ignored) {
            notifyIntroDone();
        }
    }

    private void notifyIntroDone() {
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript("if (window.onIntroSpeechDone) window.onIntroSpeechDone();", null);
            }
        });
    }

    private void applyImmersiveMode() {
        Window window = getWindow();
        if (window == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );
            }
        } else {
            View decorView = window.getDecorView();
            int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN;
            decorView.setSystemUiVisibility(flags);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tts != null) {
            try { tts.stop(); } catch (Throwable ignored) {}
        }
        if (webView != null) {
            webView.evaluateJavascript("if (window.onAndroidPause) window.onAndroidPause();", null);
            webView.onPause();
            webView.pauseTimers();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();
        if (webView != null) {
            webView.resumeTimers();
            webView.onResume();
            webView.evaluateJavascript("if (window.onAndroidResume) window.onAndroidResume();", null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Throwable ignored) {}
            tts = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript(
                    "window.onAndroidBack ? window.onAndroidBack() : false;",
                    value -> {
                        if (!"true".equals(value)) {
                            finish();
                        }
                    }
            );
        } else {
            super.onBackPressed();
        }
    }

    public class AndroidBridge {
        @JavascriptInterface
        public int getBestScore() {
            return prefs.getInt(KEY_BEST_SCORE, 0);
        }

        @JavascriptInterface
        public void saveBestScore(int score) {
            int current = prefs.getInt(KEY_BEST_SCORE, 0);
            if (score > current) {
                prefs.edit().putInt(KEY_BEST_SCORE, score).apply();
            }
        }

        @JavascriptInterface
        public int getTotalCoins() {
            return prefs.getInt(KEY_TOTAL_COINS, 0);
        }

        @JavascriptInterface
        public void addCoins(int coins) {
            if (coins > 0) {
                int current = prefs.getInt(KEY_TOTAL_COINS, 0);
                prefs.edit().putInt(KEY_TOTAL_COINS, current + coins).apply();
            }
        }

        @JavascriptInterface
        public String getQualityPreset() {
            return prefs.getString(KEY_QUALITY, "high");
        }

        @JavascriptInterface
        public void saveQualityPreset(String preset) {
            if (preset != null && !preset.isEmpty()) {
                prefs.edit().putString(KEY_QUALITY, preset).apply();
            }
        }

        @JavascriptInterface
        public void speakIntro() {
            runOnUiThread(() -> {
                if (ttsReady) {
                    doSpeakIntro();
                } else {
                    pendingIntroSpeak = true;
                }
            });
        }

        @JavascriptInterface
        public void stopSpeech() {
            runOnUiThread(() -> {
                if (tts != null) {
                    try { tts.stop(); } catch (Throwable ignored) {}
                }
            });
        }
    }
}
