package com.quran.sederhana;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;

public class ThemeHelper {

    public static final int TEMA_TERANG = 0;
    public static final int TEMA_SEPIA = 1;
    public static final int TEMA_GELAP = 2;

    private static Typeface cacheFontMushaf;
    private static boolean sudahCekFont = false;

    public static int getTema(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences("quran_prefs", Context.MODE_PRIVATE);
        return prefs.getInt("tema_app", TEMA_TERANG);
    }

    public static int gantiTemaBerikutnya(Context ctx) {
        int baru = (getTema(ctx) + 1) % 3;
        ctx.getSharedPreferences("quran_prefs", Context.MODE_PRIVATE)
                .edit()
                .putInt("tema_app", baru)
                .apply();
        return baru;
    }

    public static String namaTema(int tema) {
        if (tema == TEMA_SEPIA) return "Sepia";
        if (tema == TEMA_GELAP) return "Gelap";
        return "Terang";
    }

    public static int bgUtama(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#F4ECD8");
        if (tema == TEMA_GELAP) return Color.parseColor("#121212");
        return Color.parseColor("#FAFAFA");
    }

    public static int bgCard(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#FBF5E6");
        if (tema == TEMA_GELAP) return Color.parseColor("#1E1E1E");
        return Color.parseColor("#FFFFFF");
    }

    public static int bgToolbar(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#EADDC4");
        if (tema == TEMA_GELAP) return Color.parseColor("#1B2E22");
        return Color.parseColor("#F1F8E9");
    }

    public static int bgHighlight(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#E3D3B2");
        if (tema == TEMA_GELAP) return Color.parseColor("#1F3A28");
        return Color.parseColor("#E8F5E9");
    }

    public static int bgPlaying(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#F3E2A9");
        if (tema == TEMA_GELAP) return Color.parseColor("#3B3518");
        return Color.parseColor("#FFF9C4");
    }

    public static int teksUtama(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#3E2723");
        if (tema == TEMA_GELAP) return Color.parseColor("#EEEEEE");
        return Color.parseColor("#212121");
    }

    public static int teksSekunder(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#5D4037");
        if (tema == TEMA_GELAP) return Color.parseColor("#B0B0B0");
        return Color.parseColor("#424242");
    }

    public static int teksArab(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#2C1B12");
        if (tema == TEMA_GELAP) return Color.parseColor("#FFFFFF");
        return Color.parseColor("#000000");
    }

    public static int aksenHijau(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#2E6B3E");
        if (tema == TEMA_GELAP) return Color.parseColor("#81C784");
        return Color.parseColor("#1B5E20");
    }

    public static int divider(int tema) {
        if (tema == TEMA_SEPIA) return Color.parseColor("#D7C7A9");
        if (tema == TEMA_GELAP) return Color.parseColor("#2E2E2E");
        return Color.parseColor("#E0E0E0");
    }

    public static Typeface getFontMushaf(Context ctx) {
        if (!sudahCekFont) {
            sudahCekFont = true;
            try {
                cacheFontMushaf = Typeface.createFromAsset(ctx.getAssets(), "fonts/mushaf.ttf");
            } catch (Exception e) {
                cacheFontMushaf = Typeface.DEFAULT;
            }
        }
        return cacheFontMushaf != null ? cacheFontMushaf : Typeface.DEFAULT;
    }
}
