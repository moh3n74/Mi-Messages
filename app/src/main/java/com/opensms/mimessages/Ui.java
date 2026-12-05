package com.opensms.mimessages;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Xiaomi HyperOS / MIUI palette (light + dark) and small view helpers. */
public final class Ui {
    private Ui() {}

    /** 0 = follow system, 1 = light, 2 = dark. */
    public static int themeMode(Context c) { return Util.prefs(c).getInt("theme", 0); }

    public static boolean dark(Context c) {
        int m = themeMode(c);
        if (m == 1) return false;
        if (m == 2) return true;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Call in every Activity.onCreate before building views so dialogs/switches match the chosen mode. */
    public static void applyTheme(Activity a) {
        int t = themeIndex(a);
        a.setTheme(dark(a) ? DARK_STYLES[t] : LIGHT_STYLES[t]);
    }

    // ------------------------------------------------------------------ colour themes (v1.5)
    // Accent colour per theme for light / dark mode. Keep in sync with res/values/styles.xml (T0..T9).
    public static final String[][] THEMES = {
            {"#3482FF", "#3D8BFF"}, // 0 Xiaomi blue (default)
            {"#1E9E50", "#2FC46A"}, // 1 green
            {"#7B4FE0", "#9A7BFF"}, // 2 purple
            {"#E8650A", "#FF9A3A"}, // 3 orange
            {"#E63E7A", "#FF6FA3"}, // 4 pink
            {"#E5392F", "#FF5A4E"}, // 5 red
            {"#0F978F", "#2EC4B6"}, // 6 teal
            {"#4F5BD5", "#7C87FF"}, // 7 indigo
            {"#B88600", "#F2C230"}, // 8 gold
            {"#3C3C43", "#D0D0D0"}, // 9 graphite / mono
    };
    public static final int[] THEME_NAMES = {R.string.color_xiaomi_blue, R.string.color_green, R.string.color_purple,
            R.string.color_orange, R.string.color_pink, R.string.color_red, R.string.color_teal, R.string.color_indigo,
            R.string.color_gold, R.string.color_graphite};
    private static final int[] LIGHT_STYLES = {R.style.AppTheme_Light_T0, R.style.AppTheme_Light_T1, R.style.AppTheme_Light_T2,
            R.style.AppTheme_Light_T3, R.style.AppTheme_Light_T4, R.style.AppTheme_Light_T5, R.style.AppTheme_Light_T6,
            R.style.AppTheme_Light_T7, R.style.AppTheme_Light_T8, R.style.AppTheme_Light_T9};
    private static final int[] DARK_STYLES = {R.style.AppTheme_Dark_T0, R.style.AppTheme_Dark_T1, R.style.AppTheme_Dark_T2,
            R.style.AppTheme_Dark_T3, R.style.AppTheme_Dark_T4, R.style.AppTheme_Dark_T5, R.style.AppTheme_Dark_T6,
            R.style.AppTheme_Dark_T7, R.style.AppTheme_Dark_T8, R.style.AppTheme_Dark_T9};
    /** Old (v1.4) "bubble colour" index -> theme index, so an upgrade keeps the user's colour. */
    private static final int[] LEGACY_ACCENT = {0, 1, 3, 2, 4, 6};

    public static int themeIndex(Context c) {
        android.content.SharedPreferences sp = Util.prefs(c);
        int t;
        if (sp.contains("color_theme")) t = sp.getInt("color_theme", 0);
        else {
            int a = sp.getInt("accent", 0);
            t = a >= 0 && a < LEGACY_ACCENT.length ? LEGACY_ACCENT[a] : 0;
        }
        return t >= 0 && t < THEMES.length ? t : 0;
    }

    public static boolean amoled(Context c) { return Util.prefs(c).getBoolean("amoled", false); }

    /** Changes whenever anything that affects colours changes; activities recreate when it differs. */
    public static String styleSig(Context c) {
        return dark(c) + "/" + themeIndex(c) + "/" + amoled(c) + "/" + Util.prefs(c).getInt("font", 1);
    }

    /** Theme accent for mode (used by the theme picker swatches). */
    public static int themeAccent(int t, boolean dark) { return Color.parseColor(THEMES[t][dark ? 1 : 0]); }

    private static double lum(int c) {
        double[] v = {Color.red(c) / 255.0, Color.green(c) / 255.0, Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    public static double contrast(int a, int b) {
        double la = lum(a), lb = lum(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** White or near-black, whichever reads on {@code bg}: white when it reaches 3.2:1 (keeps the classic white-on-blue), else dark (~6-12:1), else dark. */
    public static int onColor(int bg) {
        return contrast(Color.WHITE, bg) >= 3.2 ? Color.WHITE : 0xFF141414;
    }

    /** Text/icon colour for content drawn on the accent (FAB, send button, badges, sent bubbles). */
    public static int onAccent(Context c) { return onColor(blue(c)); }

    /** Same colour with a new alpha (0..255). */
    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** {@code fg} laid over {@code bg} at {@code f} (0..1) opacity, as an opaque colour. */
    public static int blend(int bg, int fg, float f) {
        return Color.rgb(Math.round(Color.red(bg) + (Color.red(fg) - Color.red(bg)) * f),
                Math.round(Color.green(bg) + (Color.green(fg) - Color.green(bg)) * f),
                Math.round(Color.blue(bg) + (Color.blue(fg) - Color.blue(bg)) * f));
    }

    /** Text selection highlight in the theme colour. */
    public static int highlight(Context c) { return alpha(blue(c), 0x55); }

    /** Tints a framework Switch with the theme accent (thumb + track when on). */
    public static void tintSwitch(android.widget.Switch sw) {
        Context c = sw.getContext();
        int[][] st = {{android.R.attr.state_checked}, {}};
        int off = dark(c) ? 0xFFBDBDBD : 0xFFFFFFFF;
        sw.setThumbTintList(new ColorStateList(st, new int[]{blue(c), off}));
        sw.setTrackTintList(new ColorStateList(st, new int[]{alpha(blue(c), 0x80), dark(c) ? 0x66FFFFFF : 0x40000000}));
    }

    /** Theme-tinted avatar background (soft accent) and its initial colour. */
    public static int avatarBg(Context c) { return blend(cell(c), blue(c), dark(c) ? 0.28f : 0.16f); }
    public static int avatarFg(Context c) { return dark(c) ? blend(blue(c), Color.WHITE, 0.25f) : blue(c); }

    public static boolean rtl(Context c) {
        return c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    private static int pick(Context c, String light, String dark) {
        return Color.parseColor(dark(c) ? dark : light);
    }

    private static int amo(Context c, String light, String dark, String amoled) {
        return Color.parseColor(!dark(c) ? light : amoled(c) ? amoled : dark);
    }

    public static int bg(Context c) { return pick(c, "#FFFFFF", "#000000"); }
    public static int groupedBg(Context c) { return pick(c, "#F5F6F8", "#000000"); }
    public static int cell(Context c) { return amo(c, "#FFFFFF", "#1A1A1A", "#0B0B0B"); }
    public static int sheet(Context c) { return amo(c, "#FFFFFF", "#1C1C1C", "#0E0E0E"); }
    public static int cellPressed(Context c) { return amo(c, "#EDEDED", "#2A2A2A", "#1A1A1A"); }
    public static int label(Context c) { return pick(c, "#000000", "#FFFFFF"); }
    public static int secondary(Context c) { return pick(c, "#8C8C8C", "#8A8A8A"); }
    public static int tertiary(Context c) { return pick(c, "#C4C4C4", "#4D4D4D"); }
    public static int separator(Context c) { return amo(c, "#EBEBEB", "#262626", "#1A1A1A"); }
    /** Received bubbles stay neutral grey in every theme. */
    public static int incoming(Context c) { return amo(c, "#F0F1F3", "#262626", "#1A1A1A"); }
    public static int green(Context c) { return pick(c, "#26B65C", "#2FC46A"); }
    /** The theme accent (named blue for history: Xiaomi blue is theme 0). */
    public static int blue(Context c) { return themeAccent(themeIndex(c), dark(c)); }
    public static int red(Context c) { return pick(c, "#F04A3E", "#FF5A4E"); }
    public static int indigo(Context c) { return pick(c, "#6B5CF5", "#7B6DFF"); }
    public static int orange(Context c) { return pick(c, "#FF8A1F", "#FF9A3A"); }
    public static int fill(Context c) { return amo(c, "#F2F3F5", "#1F1F1F", "#121212"); }
    public static int bar(Context c) { return pick(c, "#FFFFFF", "#000000"); }
    public static int bottomBar(Context c) { return amo(c, "#F7F7F7", "#141414", "#000000"); }

    /** Sent-bubble colour: the theme accent. */
    public static int accent(Context c) { return blue(c); }
    /** Text on sent bubbles: white or dark, whichever is readable on the theme colour. */
    public static int onBubble(Context c) { return onColor(accent(c)); }

    /** Font size multiplier from Settings → Font size. */
    public static float fontScale(Context c) {
        switch (Util.prefs(c).getInt("font", 1)) {
            case 0: return 0.9f;
            case 2: return 1.12f;
            case 3: return 1.25f;
            default: return 1f;
        }
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Re-creates the activity when the theme / mode / font changed while it was in the background. */
    public static boolean recreateIfChanged(Activity a, String[] sig) {
        String now = styleSig(a);
        if (sig[0] == null) { sig[0] = now; return false; }
        if (!sig[0].equals(now)) { sig[0] = now; a.recreate(); return true; }
        return false;
    }

    /** Large empty-state: soft icon above a short line of secondary text. */
    public static void emptyState(TextView t, int iconType) {
        Context c = t.getContext();
        t.setGravity(Gravity.CENTER);
        t.setTextColor(secondary(c));
        t.setCompoundDrawablePadding(dp(c, 14));
        t.setCompoundDrawablesWithIntrinsicBounds(null, new Icon(c, iconType, tertiary(c), 56), null, null);
        t.setPadding(dp(c, 32), dp(c, 48), dp(c, 32), dp(c, 48));
    }

    public static void systemBars(Activity a, int color) {
        Window w = a.getWindow();
        w.setStatusBarColor(color);
        w.setNavigationBarColor(color);
        int flags = w.getDecorView().getSystemUiVisibility();
        if (!dark(a)) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    /** Rounded rect with per-corner radii (top-left, top-right, bottom-right, bottom-left). */
    public static GradientDrawable corners(int color, float tl, float tr, float br, float bl) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** Background with touch feedback. */
    public static Drawable pressable(Context c, int color, float radiusPx) {
        Drawable content = radiusPx > 0 ? round(color, radiusPx) : new ColorDrawable(color);
        Drawable mask = round(Color.WHITE, Math.max(radiusPx, 0.01f));
        int press = dark(c) ? 0x1FFFFFFF : 0x0F000000;
        return new RippleDrawable(ColorStateList.valueOf(press), content, mask);
    }

    public static TextView text(Context c, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static TextView heavy(Context c, float sp, int color) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    public static TextView link(Context c, String s) {
        TextView t = text(c, 16, blue(c), true);
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
        t.setBackground(pressable(c, Color.TRANSPARENT, dp(c, 18)));
        return t;
    }

    /** Xiaomi pill button (filled). */
    public static TextView pill(Context c, String s, int bgColor, int fg) {
        TextView t = text(c, 16, fg, true);
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        t.setBackground(pressable(c, bgColor, dp(c, 24)));
        return t;
    }

    public static View separator(Context c, int insetStartDp) {
        View v = new View(c);
        v.setBackgroundColor(separator(c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 0.5f)));
        lp.setMarginStart(dp(c, insetStartDp));
        v.setLayoutParams(lp);
        return v;
    }

    public static void ellipsize(TextView t, int lines) {
        t.setMaxLines(lines);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }

    /** Wraps a phone number in Unicode first-strong isolates so it renders correctly in RTL text. */
    public static String isolate(String s) {
        if (s == null) return "";
        return "\u2068" + s + "\u2069";
    }

    /** Small rounded count badge text ("3", "99+"). */
    public static String count(int n) { return n > 99 ? String.format(java.util.Locale.getDefault(), "%d+", 99) : String.format(java.util.Locale.getDefault(), "%d", n); }
}
