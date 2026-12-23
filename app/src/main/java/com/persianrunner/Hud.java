package com.persianrunner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

public final class Hud {

    private static final char[] PERSIAN_DIGITS = {
            '۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹'
    };

    private static final int BTN_W = 256;
    private static final int BTN_H = 128;
    private static final int BTN_COL_START = 0;
    private static final int BTN_COL_RETRY = 1;
    private static final int BTN_COL_EXIT = 2;
    private static final int BTN_COL_RESUME = 3;

    private final String titleApp;
    private final String btnStartText;
    private final String btnRetryText;
    private final String btnResumeText;
    private final String btnExitText = "خروج";
    private final String labelScore;
    private final String labelBest;
    private final String titleGameOver;
    private final String titlePaused;
    private final String labelNewBest;
    private final String hintControls;
    private final String hintTapRestart;

    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint topBarPaint = new Paint();
    private final Paint topBarLinePaint = new Paint();
    private final Paint panelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlayPaint = new Paint();
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scoreTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bestTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pauseIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Reusable rects (zero allocations in draw)
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final RectF topBarRect = new RectF();
    private final RectF pauseBtnRect = new RectF();
    private final RectF cardRect = new RectF();
    private final RectF primaryBtnRect = new RectF();
    private final RectF secondaryBtnRect = new RectF();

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

        topBarPaint.setStyle(Paint.Style.FILL);
        topBarPaint.setColor(0x9E0B1830);

        topBarLinePaint.setStyle(Paint.Style.STROKE);
        topBarLinePaint.setColor(0x99D4AF37);

        panelPaint.setStyle(Paint.Style.FILL);
        panelPaint.setColor(0xC20E1E3A);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(BackgroundRenderer.COLOR_GOLD);

        overlayPaint.setStyle(Paint.Style.FILL);
        overlayPaint.setColor(0x880A1428);

        titlePaint.setColor(BackgroundRenderer.COLOR_GOLD);
        titlePaint.setTypeface(Typeface.DEFAULT_BOLD);
        titlePaint.setTextAlign(Paint.Align.CENTER);

        shadowPaint.setColor(0xAA000000);
        shadowPaint.setTypeface(Typeface.DEFAULT_BOLD);
        shadowPaint.setTextAlign(Paint.Align.CENTER);

        scoreTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        scoreTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        scoreTextPaint.setTextAlign(Paint.Align.RIGHT);

        bestTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        bestTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        bestTextPaint.setTextAlign(Paint.Align.RIGHT);

        smallTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        smallTextPaint.setTextAlign(Paint.Align.CENTER);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        accentTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        accentTextPaint.setTextAlign(Paint.Align.CENTER);

        pauseIconPaint.setStyle(Paint.Style.FILL);
        pauseIconPaint.setColor(BackgroundRenderer.COLOR_CREAM);
    }

    public void onSizeChanged(int w, int h) {
        width = w;
        height = h;
        cornerRadius = Math.min(w, h) * 0.028f;

        topBarLinePaint.setStrokeWidth(Math.max(1.5f, w * 0.003f));
        borderPaint.setStrokeWidth(Math.max(2f, w * 0.005f));

        titlePaint.setTextSize(w * 0.105f);
        shadowPaint.setTextSize(w * 0.105f);
        scoreTextPaint.setTextSize(w * 0.050f);
        bestTextPaint.setTextSize(w * 0.036f);
        smallTextPaint.setTextSize(w * 0.035f);
        accentTextPaint.setTextSize(w * 0.054f);

        // Sleek compact translucent top bar
        float barH = h * 0.074f;
        topBarRect.set(0f, 0f, w, barH);

        // Compact square pause button at far-left of top bar
        float pad = h * 0.012f;
        float pauseSize = barH - pad * 2f;
        pauseBtnRect.set(w * 0.035f, pad, w * 0.035f + pauseSize, pad + pauseSize);

        float cardW = w * 0.84f;
        float cardH = h * 0.45f;
        float left = (w - cardW) * 0.5f;
        float cardTop = (h - cardH) * 0.50f;
        cardRect.set(left, cardTop, left + cardW, cardTop + cardH);

        float btnW = cardW * 0.72f;
        float btnH = btnW * 0.36f;
        float btnLeft = (w - btnW) * 0.5f;
        primaryBtnRect.set(btnLeft, cardRect.bottom - btnH * 2.25f, btnLeft + btnW, cardRect.bottom - btnH * 1.25f);
        secondaryBtnRect.set(btnLeft, cardRect.bottom - btnH * 1.12f, btnLeft + btnW, cardRect.bottom - btnH * 0.12f);
    }

    public boolean hitPauseButton(float x, float y) {
        // Slightly generous touch target around compact pause icon
        return x >= pauseBtnRect.left - 12f && x <= pauseBtnRect.right + 12f
                && y >= pauseBtnRect.top - 12f && y <= pauseBtnRect.bottom + 12f;
    }

    public boolean hitPrimaryButton(float x, float y) {
        return primaryBtnRect.contains(x, y);
    }

    public boolean hitSecondaryButton(float x, float y) {
        return secondaryBtnRect.contains(x, y);
    }

    public void draw(Canvas canvas, GameAssets assets, GameState state) {
        refreshCachedStrings(state);

        if (state.mode == GameState.Mode.PLAYING || state.mode == GameState.Mode.PAUSED) {
            drawCompactTopBar(canvas, assets);
        }

        if (state.mode == GameState.Mode.MENU) {
            drawMenuOverlay(canvas, assets, state);
        } else if (state.mode == GameState.Mode.PAUSED) {
            drawPausedOverlay(canvas, assets);
        } else if (state.mode == GameState.Mode.GAME_OVER) {
            drawGameOverOverlay(canvas, assets, state);
        }
    }

    private void drawCompactTopBar(Canvas canvas, GameAssets assets) {
        // Translucent sleek top strip + thin gold hairline
        canvas.drawRect(topBarRect, topBarPaint);
        canvas.drawLine(0f, topBarRect.bottom, width, topBarRect.bottom, topBarLinePaint);

        // Compact pause button (far-left)
        canvas.drawRoundRect(pauseBtnRect, cornerRadius * 0.5f, cornerRadius * 0.5f, panelPaint);
        canvas.drawRoundRect(pauseBtnRect, cornerRadius * 0.5f, cornerRadius * 0.5f, topBarLinePaint);
        float barW = pauseBtnRect.width() * 0.14f;
        float barH = pauseBtnRect.height() * 0.44f;
        float pCy = pauseBtnRect.centerY();
        float pCx = pauseBtnRect.centerX();
        canvas.drawRect(pCx - barW * 1.5f, pCy - barH * 0.5f, pCx - barW * 0.5f, pCy + barH * 0.5f, pauseIconPaint);
        canvas.drawRect(pCx + barW * 0.5f, pCy - barH * 0.5f, pCx + barW * 1.5f, pCy + barH * 0.5f, pauseIconPaint);

        // Daric coin icon + counter right beside pause button
        float coinSize = topBarRect.height() * 0.48f;
        float coinLeft = pauseBtnRect.right + width * 0.032f;
        float coinCy = topBarRect.centerY();
        Bitmap coinSheet = assets.getCoinSheet();
        if (coinSheet != null && !coinSheet.isRecycled()) {
            srcRect.set(0, 0, 64, 64);
            dstRect.set(coinLeft, coinCy - coinSize * 0.5f, coinLeft + coinSize, coinCy + coinSize * 0.5f);
            canvas.drawBitmap(coinSheet, srcRect, dstRect, bitmapPaint);
        }

        scoreTextPaint.setTextAlign(Paint.Align.LEFT);
        float coinTextX = coinLeft + coinSize + width * 0.018f;
        float coinTextY = coinCy + scoreTextPaint.getTextSize() * 0.34f;
        scoreTextPaint.setColor(0xAA000000);
        canvas.drawText(coinBuilder, 0, coinBuilder.length(), coinTextX + 2f, coinTextY + 2f, scoreTextPaint);
        scoreTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(coinBuilder, 0, coinBuilder.length(), coinTextX, coinTextY, scoreTextPaint);

        // Right-aligned Persian Score & Best
        float rightX = width - width * 0.04f;
        float scoreY = topBarRect.top + topBarRect.height() * 0.48f;
        float bestY = topBarRect.top + topBarRect.height() * 0.86f;

        scoreTextPaint.setTextAlign(Paint.Align.RIGHT);
        scoreTextPaint.setColor(0xAA000000);
        canvas.drawText(scoreBuilder, 0, scoreBuilder.length(), rightX + 2f, scoreY + 2f, scoreTextPaint);
        scoreTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(scoreBuilder, 0, scoreBuilder.length(), rightX, scoreY, scoreTextPaint);

        bestTextPaint.setColor(0xAA000000);
        canvas.drawText(bestBuilder, 0, bestBuilder.length(), rightX + 1.5f, bestY + 1.5f, bestTextPaint);
        bestTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(bestBuilder, 0, bestBuilder.length(), rightX, bestY, bestTextPaint);
    }

    private void drawMenuOverlay(Canvas canvas, GameAssets assets, GameState state) {
        Bitmap bgStart = assets.getBgStart();
        if (bgStart != null && !bgStart.isRecycled()) {
            srcRect.set(0, 0, bgStart.getWidth(), bgStart.getHeight());
            dstRect.set(0f, 0f, width, height);
            canvas.drawBitmap(bgStart, srcRect, dstRect, bitmapPaint);
        } else {
            canvas.drawRect(0f, 0f, width, height, overlayPaint);
        }

        float cx = width * 0.5f;
        float titleY = height * 0.36f;
        canvas.drawText(titleApp, cx + 3f, titleY + 4f, shadowPaint);
        canvas.drawText(titleApp, cx, titleY, titlePaint);
        canvas.drawText(hintControls, cx, titleY + height * 0.055f, smallTextPaint);

        if (state.bestScore > 0) {
            accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
            canvas.drawText(bestBuilder, 0, bestBuilder.length(),
                    cx, titleY + height * 0.11f, accentTextPaint);
        }

        drawRoyalButton(canvas, assets, primaryBtnRect, BTN_COL_START, btnStartText);
    }

    private void drawPausedOverlay(Canvas canvas, GameAssets assets) {
        canvas.drawRect(0f, 0f, width, height, overlayPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, panelPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, borderPaint);

        float cx = cardRect.centerX();
        float tY = cardRect.top + cardRect.height() * 0.28f;
        canvas.drawText(titlePaused, cx + 3f, tY + 3f, shadowPaint);
        canvas.drawText(titlePaused, cx, tY, titlePaint);

        drawRoyalButton(canvas, assets, primaryBtnRect, BTN_COL_RESUME, btnResumeText);
    }

    private void drawGameOverOverlay(Canvas canvas, GameAssets assets, GameState state) {
        Bitmap bgOver = assets.getBgOver();
        if (bgOver != null && !bgOver.isRecycled()) {
            srcRect.set(0, 0, bgOver.getWidth(), bgOver.getHeight());
            dstRect.set(0f, 0f, width, height);
            canvas.drawBitmap(bgOver, srcRect, dstRect, bitmapPaint);
        } else {
            canvas.drawRect(0f, 0f, width, height, overlayPaint);
        }

        canvas.drawRect(0f, 0f, width, height, overlayPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, panelPaint);
        canvas.drawRoundRect(cardRect, cornerRadius * 1.4f, cornerRadius * 1.4f, borderPaint);

        float cx = cardRect.centerX();
        float tY = cardRect.top + cardRect.height() * 0.19f;
        canvas.drawText(titleGameOver, cx + 3f, tY + 3f, shadowPaint);
        canvas.drawText(titleGameOver, cx, tY, titlePaint);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(scoreBuilder, 0, scoreBuilder.length(),
                cx, cardRect.top + cardRect.height() * 0.32f, accentTextPaint);

        accentTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
        canvas.drawText(bestBuilder, 0, bestBuilder.length(),
                cx, cardRect.top + cardRect.height() * 0.42f, accentTextPaint);

        if (state.isNewBest) {
            smallTextPaint.setColor(BackgroundRenderer.COLOR_GOLD);
            canvas.drawText(labelNewBest, cx, cardRect.top + cardRect.height() * 0.50f, smallTextPaint);
            smallTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        }

        drawRoyalButton(canvas, assets, primaryBtnRect, BTN_COL_RETRY, btnRetryText);
        drawRoyalButton(canvas, assets, secondaryBtnRect, BTN_COL_EXIT, btnExitText);

        canvas.drawText(hintTapRestart, cx, cardRect.bottom + height * 0.045f, smallTextPaint);
    }

    private void drawRoyalButton(Canvas canvas, GameAssets assets, RectF rect, int col, String label) {
        Bitmap ui = assets.getUiButtons();
        if (ui != null && !ui.isRecycled()) {
            srcRect.set(col * BTN_W, 0, (col + 1) * BTN_W, BTN_H);
            canvas.drawBitmap(ui, srcRect, rect, bitmapPaint);
        } else {
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, panelPaint);
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint);
        }
        float cx = rect.centerX();
        float cy = rect.centerY() + accentTextPaint.getTextSize() * 0.34f;
        accentTextPaint.setColor(0xAA000000);
        canvas.drawText(label, cx + 2f, cy + 2f, accentTextPaint);
        accentTextPaint.setColor(BackgroundRenderer.COLOR_CREAM);
        canvas.drawText(label, cx, cy, accentTextPaint);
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
