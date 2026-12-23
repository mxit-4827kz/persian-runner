package com.persianrunner;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

public final class GameAssets {

    private Bitmap bgSky;
    private Bitmap bgFar;
    private Bitmap bgMid;
    private Bitmap bgNear;
    private Bitmap bgFg;
    private Bitmap bgStart;
    private Bitmap bgOver;
    private Bitmap playerSheet;
    private Bitmap obstaclesSheet;
    private Bitmap coinSheet;
    private Bitmap uiButtons;
    private boolean loaded;

    public void load(Context context) {
        if (loaded) {
            return;
        }
        Resources res = context.getResources();

        // RGB_565 for opaque full-screen images (halves RAM & GPU bandwidth)
        BitmapFactory.Options opaqueOpts = new BitmapFactory.Options();
        opaqueOpts.inScaled = false;
        opaqueOpts.inPreferredConfig = Bitmap.Config.RGB_565;
        opaqueOpts.inMutable = false;

        // ARGB_8888 for transparent parallax layers and sprite sheets
        BitmapFactory.Options alphaOpts = new BitmapFactory.Options();
        alphaOpts.inScaled = false;
        alphaOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        alphaOpts.inMutable = false;

        bgSky = BitmapFactory.decodeResource(res, R.drawable.bg_sky, opaqueOpts);
        bgNear = BitmapFactory.decodeResource(res, R.drawable.bg_near, opaqueOpts);
        bgStart = BitmapFactory.decodeResource(res, R.drawable.bg_start, opaqueOpts);
        bgOver = BitmapFactory.decodeResource(res, R.drawable.bg_over, opaqueOpts);

        bgFar = BitmapFactory.decodeResource(res, R.drawable.bg_far, alphaOpts);
        bgMid = BitmapFactory.decodeResource(res, R.drawable.bg_mid, alphaOpts);
        bgFg = BitmapFactory.decodeResource(res, R.drawable.bg_fg, alphaOpts);
        playerSheet = BitmapFactory.decodeResource(res, R.drawable.player_sheet, alphaOpts);
        obstaclesSheet = BitmapFactory.decodeResource(res, R.drawable.obstacles_sheet, alphaOpts);
        coinSheet = BitmapFactory.decodeResource(res, R.drawable.coin_sheet, alphaOpts);
        uiButtons = BitmapFactory.decodeResource(res, R.drawable.ui_buttons, alphaOpts);
        loaded = true;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public Bitmap getBgSky() {
        return bgSky;
    }

    public Bitmap getBgFar() {
        return bgFar;
    }

    public Bitmap getBgMid() {
        return bgMid;
    }

    public Bitmap getBgNear() {
        return bgNear;
    }

    public Bitmap getBgFg() {
        return bgFg;
    }

    public Bitmap getBgStart() {
        return bgStart;
    }

    public Bitmap getBgOver() {
        return bgOver;
    }

    public Bitmap getPlayerSheet() {
        return playerSheet;
    }

    public Bitmap getObstaclesSheet() {
        return obstaclesSheet;
    }

    public Bitmap getCoinSheet() {
        return coinSheet;
    }

    public Bitmap getUiButtons() {
        return uiButtons;
    }

    public void recycle() {
        bgSky = recycleBitmap(bgSky);
        bgFar = recycleBitmap(bgFar);
        bgMid = recycleBitmap(bgMid);
        bgNear = recycleBitmap(bgNear);
        bgFg = recycleBitmap(bgFg);
        bgStart = recycleBitmap(bgStart);
        bgOver = recycleBitmap(bgOver);
        playerSheet = recycleBitmap(playerSheet);
        obstaclesSheet = recycleBitmap(obstaclesSheet);
        coinSheet = recycleBitmap(coinSheet);
        uiButtons = recycleBitmap(uiButtons);
        loaded = false;
    }

    private static Bitmap recycleBitmap(Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
        return null;
    }
}
