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
        a.setTheme(dark(a) ? R.style.AppTheme_Dark : R.style.AppTheme_Light);
    }

    public static boolean rtl(Context c) {
        return c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    private static int pick(Context c, String light, String dark) {
        return Color.parseColor(dark(c) ? dark : light);
    }

    public static int bg(Context c) { return pick(c, "#FFFFFF", "#000000"); }
    public static int groupedBg(Context c) { return pick(c, "#F7F7F7", "#000000"); }
    public static int cell(Context c) { return pick(c, "#FFFFFF", "#1A1A1A"); }
    public static int sheet(Context c) { return pick(c, "#FFFFFF", "#1C1C1C"); }
    public static int cellPressed(Context c) { return pick(c, "#EDEDED", "#2A2A2A"); }
    public static int label(Context c) { return pick(c, "#000000", "#FFFFFF"); }
    public static int secondary(Context c) { return pick(c, "#8C8C8C", "#8A8A8A"); }
    public static int tertiary(Context c) { return pick(c, "#C4C4C4", "#4D4D4D"); }
    public static int separator(Context c) { return pick(c, "#EBEBEB", "#262626"); }
    public static int incoming(Context c) { return pick(c, "#F0F0F0", "#262626"); }
    public static int green(Context c) { return pick(c, "#26B65C", "#2FC46A"); }
    public static int blue(Context c) { return pick(c, "#3482FF", "#3D8BFF"); }
    public static int red(Context c) { return pick(c, "#F04A3E", "#FF5A4E"); }
    public static int indigo(Context c) { return pick(c, "#6B5CF5", "#7B6DFF"); }
    public static int orange(Context c) { return pick(c, "#FF8A1F", "#FF9A3A"); }
    public static int fill(Context c) { return pick(c, "#F2F2F2", "#1F1F1F"); }
    public static int bar(Context c) { return pick(c, "#FFFFFF", "#000000"); }
    public static int bottomBar(Context c) { return pick(c, "#F7F7F7", "#141414"); }

    public static final String[] ACCENTS = {"#3482FF", "#26B65C", "#FF8A1F", "#8A5CF5", "#F2558C", "#14A8A0"};
    public static final int[] ACCENT_NAMES = {R.string.color_blue, R.string.color_green, R.string.color_orange,
            R.string.color_purple, R.string.color_pink, R.string.color_teal};

    /** Outgoing bubble / accent colour chosen in Settings (Xiaomi blue by default). */
    public static int accent(Context c) {
        int i = Util.prefs(c).getInt("accent", 0);
        if (i < 0 || i >= ACCENTS.length) i = 0;
        return Color.parseColor(ACCENTS[i]);
    }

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
        int press = dark(c) ? 0x26FFFFFF : 0x14000000;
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
