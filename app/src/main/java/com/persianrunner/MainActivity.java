package com.persianrunner;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.os.PowerManager;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "persian_runner_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final String KEY_TOTAL_COINS = "total_coins";
    private static final String KEY_QUALITY = "quality_preset_v5";

    private WebView webView;
    private SharedPreferences prefs;
    private PowerManager powerManager;
    private MediaPlayer introPlayer;
    private boolean introAudioFinished = false;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);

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
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);

        webView.addJavascriptInterface(new AndroidBridge(), "PersianRunnerBridge");
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                if (cm.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                    Log.e("PersianRunnerJS", cm.message() + " @" + cm.sourceId() + ":" + cm.lineNumber());
                } else {
                    Log.d("PersianRunnerJS", cm.message());
                }
                return true;
            }
        });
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
            playInstrumentalIntro();
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    private void playInstrumentalIntro() {
        runOnUiThread(() -> {
            if (introPlayer != null) {
                try {
                    if (introPlayer.isPlaying()) return;
                    introPlayer.release();
                } catch (Throwable ignored) {}
                introPlayer = null;
            }
            introAudioFinished = false;
            try {
                introPlayer = MediaPlayer.create(this, R.raw.intro_voice);
                if (introPlayer == null) {
                    notifyIntroComplete();
                    return;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    introPlayer.setAudioAttributes(
                            new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                    );
                }
                introPlayer.setVolume(0.75f, 0.75f);
                introPlayer.setOnCompletionListener(mp -> {
                    releaseIntroPlayer();
                    notifyIntroComplete();
                });
                introPlayer.setOnErrorListener((mp, what, extra) -> {
                    releaseIntroPlayer();
                    notifyIntroComplete();
                    return true;
                });
                introPlayer.start();
            } catch (Throwable ignored) {
                releaseIntroPlayer();
                notifyIntroComplete();
            }
        });
    }

    private void releaseIntroPlayer() {
        if (introPlayer != null) {
            try {
                if (introPlayer.isPlaying()) introPlayer.stop();
                introPlayer.release();
            } catch (Throwable ignored) {}
            introPlayer = null;
        }
    }

    private void notifyIntroComplete() {
        introAudioFinished = true;
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript("if (window.onIntroVoiceComplete) window.onIntroVoiceComplete();", null);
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
        if (introPlayer != null) {
            try {
                if (introPlayer.isPlaying()) introPlayer.pause();
            } catch (Throwable ignored) {}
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
        if (introPlayer != null && !introAudioFinished) {
            try { introPlayer.start(); } catch (Throwable ignored) {}
        }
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
        releaseIntroPlayer();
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
            return prefs.getString(KEY_QUALITY, "smooth");
        }

        @JavascriptInterface
        public void saveQualityPreset(String preset) {
            if (preset != null && !preset.isEmpty()) {
                prefs.edit().putString(KEY_QUALITY, preset).apply();
            }
        }

        @JavascriptInterface
        public void playIntroVoice() {
            playInstrumentalIntro();
        }

        @JavascriptInterface
        public void stopIntroVoice() {
            runOnUiThread(() -> {
                releaseIntroPlayer();
                introAudioFinished = true;
            });
        }

        @JavascriptInterface
        public boolean isIntroVoiceFinished() {
            return introAudioFinished;
        }

        @JavascriptInterface
        public float getThermalHeadroom() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && powerManager != null) {
                try {
                    return powerManager.getThermalHeadroom(0);
                } catch (Throwable ignored) {}
            }
            return -1.0f;
        }
    }
}
