package com.persianrunner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

public final class Hud {

    private static final char[] PERSIAN_DIGITS = {
            '۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'
    };

    private final String titleApp;
    private final String btnStartText;
    private final String btnRetryText;
    private final String btnResumeText;
    private final String labelScore;
    private final String labelBest;
    private final String titleGameOver;
    private final String titlePaused;
    private final String labelNewBest;
    private final String hintControls;
    private final String hintTapRestart;

    private final Paint panelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlayPaint = new Paint();
    private final Paint buttonFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonSecondaryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coinIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF hudScoreRect = new RectF();
    private final RectF hudCoinRect = new RectF();
    private final RectF pauseBtnRect = new RectF();
    private final RectF cardRect = new RectF();
    private final RectF primaryBtnRect = new RectF();
    private final RectF secondaryBtnRect = new RectF();

    // Reusable StringBuilders - zero String allocation in onDraw
    private final StringBuilder scoreBuilder = new StringBuilder(32);
    private final StringBuilder bestBuilder = new StringBuilder(32);
    private final StringBuilder coinBuilder = new StringBuilder(16);
    private int cachedScore = -1;
    private int cachedBest = -1;
    private int cachedCoins = -1;

    private float width;
    private float height;
    private float cornerRadius;

    public Hud(Context context) {
        titleApp = context.getString(R.string.app_name);
        btnStartText = context.getString(R.string.btn_start);
        btnRetryText = context.getString(R.string.btn_retry);
        btnResumeText = context.getString(R.string.btn_resume);
        labelScore = context.getString(R.string.label_score);
        labelBest = context.getString(R.string.label_best);
        titleGameOver = context.getString(R.string.title_game_over);
        titlePaused = context.getString(R.string.title_paused);
        labelNewBest = context.getString(R.string.label_new_best);
        hintControls = context.getString(R.string.hint_controls);
        hintTapRestart = context.getString(R.string.hint_tap_restart);

        panelPaint.setStyle(Paint.Style.FILL);
        panelPaint.setColor(0xCC0E1E3A);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(BackgroundRenderer.COLOR_GOLD);

        overlayPaint.setStyle(Paint.Style.FILL);
        overlayPaint.setColor(0xAA0A1428);

        buttonFillPaint.setStyle(Paint.Style.FILL);
        buttonFillPaint.setColor(BackgroundRenderer.COLOR_TURQUOISE);

        buttonSecondaryPaint.setStyle(Paint.Style.FILL);
        buttonSecondaryPaint.setColor(BackgroundRenderer.COLOR_BRICK);

        titlePaint.setColor(BackgroundRenderer.COLOR_GOLD);
        titlePaint.setTypeface(Typeface.DEFAULT_BOLD);
        titlePaint.setTextAlign(Paint.Align.CENTER);

        textPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.RIGHT);

        smallTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        smallTextPaint.setTextAlign(Paint.Align.CENTER);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        accentTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        accentTextPaint.setTextAlign(Paint.Align.CENTER);

        coinIconPaint.setStyle(Paint.Style.FILL);
        coinIconPaint.setColor(BackgroundRenderer.COLOR_GOLD);
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        cornerRadius = Math.min(w, h) * 0.03f;

        borderPaint.setStrokeWidth(Math.max(2f, w * 0.0055f));
        titlePaint.setTextSize(w * 0.095f);
        textPaint.setTextSize(w * 0.044f);
        smallTextPaint.setTextSize(w * 0.035f);
        accentTextPaint.setTextSize(w * 0.052f);

        float margin = w * 0.04f;
        float top = h * 0.035f;
        float hudH = h * 0.095f;

        // Top-right RTL score & best card
        hudScoreRect.set(w * 0.50f, top, w - margin, top + hudH);

        // Top-left pause button + Daric coin pill
        float pauseSize = h * 0.060f;
        pauseBtnRect.set(margin, top, margin + pauseSize, top + pauseSize);
        hudCoinRect.set(margin + pauseSize + w * 0.025f, top, w * 0.46f, top + pauseSize);

        // Center modal card for Menu / Pause / Game Over
        float cardW = w * 0.82f;
        float cardH = h * 0.44f;
        float left = (w - cardW) * 0.5f;
        float cardTop = (h - cardH) * 0.48f;
        cardRect.set(left, cardTop, left + cardW, cardTop + cardH);

        float btnW = cardW * 0.62f;
        float btnH = h * 0.072f;
        float btnLeft = (w - btnW) * 0.5f;
        primaryBtnRect.set(btnLeft, cardRect.bottom - btnH * 2.35f, btnLeft + btnW, cardRect.bottom - btnH * 1.35f);
        secondaryBtnRect.set(btnLeft, cardRect.bottom - btnH * 1.15f, btnLeft + btnW, cardRect.bottom - btnH * 0.15f);
    }

    public boolean hitPauseButton(float x, float y) {
        return pauseBtnRect.contains(x, y);
    }

    public boolean hitPrimaryButton(float x, float y) {
        return primaryBtnRect.contains(x, y);
    }

    public boolean hitSecondaryButton(float x, float y) {
        return secondaryBtnRect.contains(x, y);
    }

    public void draw(Canvas canvas, GameState state) {
        refreshCachedStrings(state);

        if (state.mode == GameState.Mode.PLAYING || state.mode == GameState.Mode.PAUSED) {
            drawActiveHud(canvas);
        }

        if (state.mode == GameState.Mode.MENU) {
            drawMenuOverlay(canvas, state);
        } else if (state.mode == GameState.Mode.PAUSED) {
            drawPausedOverlay(canvas);
        } else if (state.mode == GameState.Mode.GAME_OVER) {
            drawGameOverOverlay(canvas, state);
        }
    }

    private void drawActiveHud(Canvas canvas) {
        // RTL Score & Best box (top-right)
        canvas.drawRoundRect(hudScoreRect, cornerRadius, cornerRadius, panelPaint);
        canvas.drawRoundRect(hudScoreRect, cornerRadius, cornerRadius, borderPaint);

        float textRight = hudScoreRect.right - width * 0.03f;
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(scoreBuilder, 0, scoreBuilder.length(),
                textRight, hudScoreRect.top + hudScoreRect.height() * 0.44f, textPaint);

        textPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(bestBuilder, 0, bestBuilder.length(),
                textRight, hudScoreRect.top + hudScoreRect.height() * 0.84f, textPaint);

        // Pause button (top-left)
        canvas.drawRoundRect(pauseBtnRect, cornerRadius * 0.7f, cornerRadius * 0.7f, panelPaint);
        canvas.drawRoundRect(pauseBtnRect, cornerRadius * 0.7f, cornerRadius * 0.7f, borderPaint);
        float barW = pauseBtnRect.width() * 0.14f;
        float barH = pauseBtnRect.height() * 0.42f;
        float pCy = pauseBtnRect.centerY();
        float pCx = pauseBtnRect.centerX();
        canvas.drawRect(pCx - barW * 1.5f, pCy - barH * 0.5f, pCx - barW * 0.5f, pCy + barH * 0.5f, coinIconPaint);
        canvas.drawRect(pCx + barW * 0.5f, pCy - barH * 0.5f, pCx + barW * 1.5f, pCy + barH * 0.5f, coinIconPaint);

        // Daric coin counter pill
        canvas.drawRoundRect(hudCoinRect, cornerRadius * 0.7f, cornerRadius * 0.7f, panelPaint);
        canvas.drawRoundRect(hudCoinRect, cornerRadius * 0.7f, cornerRadius * 0.7f, borderPaint);
        float coinR = hudCoinRect.height() * 0.24f;
        canvas.drawCircle(hudCoinRect.left + coinR * 1.7f, hudCoinRect.centerY(), coinR, coinIconPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(coinBuilder, 0, coinBuilder.length(),
                hudCoinRect.right - width * 0.025f,
                hudCoinRect.centerY() + textPaint.getTextSize() * 0.34f,
                textPaint);
    }

    private void drawMenuOverlay(Canvas canvas, GameState state) {
        canvas.drawRect(0f, 0f, width, height, overlayPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, panelPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, borderPaint);

        float cx = cardRect.centerX();
        canvas.drawText(titleApp, cx, cardRect.top + cardRect.height() * 0.24f, titlePaint);
        canvas.drawText(hintControls, cx, cardRect.top + cardRect.height() * 0.39f, smallTextPaint);

        if (state.bestScore > 0) {
            accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
            canvas.drawText(bestBuilder, 0, bestBuilder.length(),
                    cx, cardRect.top + cardRect.height() * 0.52f, accentTextPaint);
        }

        // Start button ("شروع")
        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, buttonFillPaint);
        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, borderPaint);
        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(btnStartText, cx,
                primaryBtnRect.centerY() + accentTextPaint.getTextSize() * 0.34f,
                accentTextPaint);
    }

    private void drawPausedOverlay(Canvas canvas) {
        canvas.drawRect(0f, 0f, width, height, overlayPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, panelPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, borderPaint);

        float cx = cardRect.centerX();
        canvas.drawText(titlePaused, cx, cardRect.top + cardRect.height() * 0.30f, titlePaint);

        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, buttonFillPaint);
        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, borderPaint);
        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(btnResumeText, cx,
                primaryBtnRect.centerY() + accentTextPaint.getTextSize() * 0.34f,
                accentTextPaint);
    }

    private void drawGameOverOverlay(Canvas canvas, GameState state) {
        canvas.drawRect(0f, 0f, width, height, overlayPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, panelPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, borderPaint);

        float cx = cardRect.centerX();
        canvas.drawText(titleGameOver, cx, cardRect.top + cardRect.height() * 0.19f, titlePaint);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(scoreBuilder, 0, scoreBuilder.length(),
                cx, cardRect.top + cardRect.height() * 0.33f, accentTextPaint);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(bestBuilder, 0, bestBuilder.length(),
                cx, cardRect.top + cardRect.height() * 0.44f, accentTextPaint);

        if (state.isNewBest) {
            smallTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
            canvas.drawText(labelNewBest, cx, cardRect.top + cardRect.height() * 0.53f, smallTextPaint);
            smallTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        }

        // Primary button: "دوباره"
        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, buttonFillPaint);
        canvas.drawRoundRect(primaryBtnRect, cornerRadius, cornerRadius, borderPaint);
        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(btnRetryText, cx,
                primaryBtnRect.centerY() + accentTextPaint.getTextSize() * 0.34f,
                accentTextPaint);

        // Secondary button: "شروع"
        canvas.drawRoundRect(secondaryBtnRect, cornerRadius, cornerRadius, buttonSecondaryPaint);
        canvas.drawRoundRect(secondaryBtnRect, cornerRadius, cornerRadius, borderPaint);
        canvas.drawText(btnStartText, cx,
                secondaryBtnRect.centerY() + accentTextPaint.getTextSize() * 0.34f,
                accentTextPaint);

        canvas.drawText(hintTapRestart, cx, cardRect.bottom + height * 0.045f, smallTextPaint);
    }

    private void refreshCachedStrings(GameState state) {
        if (state.score != cachedScore) {
            cachedScore = state.score;
            scoreBuilder.setLength(0);
            scoreBuilder.append(labelScore).append(": ");
            appendPersianInt(scoreBuilder, cachedScore);
        }
        if (state.bestScore != cachedBest) {
            cachedBest = state.bestScore;
            bestBuilder.setLength(0);
            bestBuilder.append(labelBest).append(": ");
            appendPersianInt(bestBuilder, cachedBest);
        }
        if (state.coins != cachedCoins) {
            cachedCoins = state.coins;
            coinBuilder.setLength(0);
            appendPersianInt(coinBuilder, cachedCoins);
        }
    }

    private static void appendPersianInt(StringBuilder sb, int value) {
        if (value <= 0) {
            sb.append(PERSIAN_DIGITS[0]);
            return;
        }
        int start = sb.length();
        int n = value;
        while (n > 0) {
            sb.append(PERSIAN_DIGITS[n % 10]);
            n /= 10;
        }
        // Reverse digits in place (zero allocations)
        int end = sb.length() - 1;
        while (start < end) {
            char tmp = sb.charAt(start);
            sb.setCharAt(start, sb.charAt(end));
            sb.setCharAt(end, tmp);
            start++;
            end--;
        }
    }
}
