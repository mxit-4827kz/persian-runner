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
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        opts.inMutable = false;

        bgSky = decodeSafe(res, R.drawable.bg_sky, opts);
        bgFar = decodeSafe(res, R.drawable.bg_far, opts);
        bgMid = decodeSafe(res, R.drawable.bg_mid, opts);
        bgNear = decodeSafe(res, R.drawable.bg_near, opts);
        bgFg = decodeSafe(res, R.drawable.bg_fg, opts);
        bgStart = decodeSafe(res, R.drawable.bg_start, opts);
        bgOver = decodeSafe(res, R.drawable.bg_over, opts);
        playerSheet = decodeSafe(res, R.drawable.player_sheet, opts);
        obstaclesSheet = decodeSafe(res, R.drawable.obstacles_sheet, opts);
        coinSheet = decodeSafe(res, R.drawable.coin_sheet, opts);
        uiButtons = decodeSafe(res, R.drawable.ui_buttons, opts);
        loaded = true;
    }

    private static Bitmap decodeSafe(Resources res, int resId, BitmapFactory.Options opts) {
        return BitmapFactory.decodeResource(res, resId, opts);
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
