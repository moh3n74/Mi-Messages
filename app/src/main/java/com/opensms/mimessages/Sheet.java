package com.opensms.mimessages;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Xiaomi HyperOS-style floating bottom sheet: rounded card at the bottom, list rows or pill buttons. */
public class Sheet {
    public interface IntCallback { void on(int which); }
    public interface TextCallback { void on(String text); }
    public interface TimeCallback { void on(long at); }

    private final Activity a;
    private final Dialog d;
    private final LinearLayout card, list, buttons;
    private boolean hasButtons;

    public Sheet(Activity a, String title) { this(a, title, null); }

    public Sheet(Activity a, String title, String message) {
        this.a = a;
        d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.sheet(a), Ui.dp(a, 28)));
        card.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 14));
        if (title != null) {
            TextView t = Ui.text(a, 18, Ui.label(a), true);
            t.setText(title);
            t.setGravity(Gravity.CENTER);
            Ui.ellipsize(t, 2);
            t.setPadding(Ui.dp(a, 24), Ui.dp(a, 16), Ui.dp(a, 24), Ui.dp(a, message == null ? 10 : 4));
            card.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        if (message != null) {
            TextView m = Ui.text(a, 15, Ui.secondary(a), false);
            m.setText(message);
            m.setGravity(Gravity.CENTER);
            m.setPadding(Ui.dp(a, 24), Ui.dp(a, 4), Ui.dp(a, 24), Ui.dp(a, 12));
            card.addView(m, new LinearLayout.LayoutParams(-1, -2));
        }
        ScrollView sv = new ScrollView(a);
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.weight = 1;
        card.addView(sv, slp);
        buttons = new LinearLayout(a);
        buttons.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), 0);
        buttons.setVisibility(View.GONE);
        card.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.BOTTOM);
        int m = Ui.dp(a, 12);
        wrap.setPadding(m, 0, m, m);
        wrap.addView(card, new LinearLayout.LayoutParams(-1, -2));
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.4f);
        }
    }

    public Dialog dialog() { return d; }

    /** A tappable list row. */
    public Sheet item(String label, Runnable r) { return item(label, 0, false, r); }

    public Sheet item(String label, int icon, boolean destructive, Runnable r) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 54));
        row.setPadding(Ui.dp(a, 26), 0, Ui.dp(a, 26), 0);
        row.setBackground(Ui.pressable(a, Color.TRANSPARENT, 0));
        int color = destructive ? Ui.red(a) : Ui.label(a);
        if (icon != 0) {
            ImageView iv = new ImageView(a);
            iv.setImageDrawable(new Icon(a, icon, color, 20));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22));
            ip.setMarginEnd(Ui.dp(a, 16));
            row.addView(iv, ip);
        }
        TextView t = Ui.text(a, 16, color, false);
        t.setText(label);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        row.setOnClickListener(v -> { d.dismiss(); if (r != null) r.run(); });
        list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return this;
    }

    /** Single-choice row with a check mark on the selected one. */
    public Sheet choice(String[] labels, int checked, IntCallback cb) {
        for (int i = 0; i < labels.length; i++) {
            final int w = i;
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(a, 54));
            row.setPadding(Ui.dp(a, 26), 0, Ui.dp(a, 22), 0);
            row.setBackground(Ui.pressable(a, Color.TRANSPARENT, 0));
            TextView t = Ui.text(a, 16, i == checked ? Ui.blue(a) : Ui.label(a), i == checked);
            t.setText(labels[i]);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            if (i == checked) {
                ImageView iv = new ImageView(a);
                iv.setImageDrawable(new Icon(a, Icon.CHECK, Ui.blue(a), 20));
                row.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22)));
            }
            row.setOnClickListener(v -> { d.dismiss(); cb.on(w); });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        return this;
    }

    public Sheet view(View v) {
        list.addView(v, new LinearLayout.LayoutParams(-1, -2));
        return this;
    }

    /** Adds a pill button; primary = accent filled, else gray. Buttons sit side by side. */
    public Sheet button(String label, boolean primary, boolean destructive, Runnable r) {
        hasButtons = true;
        buttons.setVisibility(View.VISIBLE);
        int bgc = primary ? (destructive ? Ui.red(a) : Ui.blue(a)) : Ui.fill(a);
        int fg = primary ? Ui.onColor(bgc) : (destructive ? Ui.red(a) : Ui.label(a));
        TextView b = Ui.pill(a, label, bgc, fg);
        b.setOnClickListener(v -> { d.dismiss(); if (r != null) r.run(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 48), 1);
        if (buttons.getChildCount() > 0) lp.setMarginStart(Ui.dp(a, 12));
        buttons.addView(b, lp);
        return this;
    }

    public Sheet cancel() { return button(a.getString(R.string.cancel), false, false, null); }

    public Sheet show() {
        if (!hasButtons && list.getChildCount() > 0) cancel();
        if (!a.isFinishing()) try { d.show(); } catch (Exception ignored) { }
        return this;
    }

    // ------------------------------------------------------------------ shortcuts

    public static void confirm(Activity a, String title, String msg, String ok, boolean destructive, Runnable r) {
        new Sheet(a, title, msg).cancel().button(ok, true, destructive, r).show();
    }

    public static void choose(Activity a, String title, String[] labels, int checked, IntCallback cb) {
        new Sheet(a, title).choice(labels, checked, cb).show();
    }

    /**
     * Xiaomi-style wheel picker for a date and time. Day labels use the app's calendar formatting,
     * so they show the Persian (Jalali) calendar when the phone is in Persian.
     */
    public static void pickTime(Activity a, String title, long initial, TimeCallback cb) {
        final int days = 366;
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.set(java.util.Calendar.HOUR_OF_DAY, 12);
        today.set(java.util.Calendar.MINUTE, 0);
        today.set(java.util.Calendar.SECOND, 0);
        today.set(java.util.Calendar.MILLISECOND, 0);
        final long base = today.getTimeInMillis();
        String[] dayLabels = new String[days];
        java.text.Format df = Util.dateFormat("EEE d MMM");
        for (int i = 0; i < days; i++) {
            long t = base + i * 86_400_000L;
            dayLabels[i] = i == 0 ? a.getString(R.string.today) : i == 1 ? a.getString(R.string.tomorrow) : df.format(new java.util.Date(t));
        }
        String[] hours = new String[24], mins = new String[60];
        for (int i = 0; i < 24; i++) hours[i] = String.format(java.util.Locale.getDefault(), "%02d", i);
        for (int i = 0; i < 60; i++) mins[i] = String.format(java.util.Locale.getDefault(), "%02d", i);
        java.util.Calendar init = java.util.Calendar.getInstance();
        init.setTimeInMillis(initial);
        java.util.Calendar initDay = (java.util.Calendar) init.clone();
        initDay.set(java.util.Calendar.HOUR_OF_DAY, 12);
        initDay.set(java.util.Calendar.MINUTE, 0);
        initDay.set(java.util.Calendar.SECOND, 0);
        initDay.set(java.util.Calendar.MILLISECOND, 0);
        int dayIdx = (int) Math.round((initDay.getTimeInMillis() - base) / 86_400_000d);
        final android.widget.NumberPicker dp = wheel(a, dayLabels, Math.max(0, Math.min(days - 1, dayIdx)));
        final android.widget.NumberPicker hp = wheel(a, hours, init.get(java.util.Calendar.HOUR_OF_DAY));
        final android.widget.NumberPicker mp = wheel(a, mins, init.get(java.util.Calendar.MINUTE));
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // hh:mm order stays the same in RTL
        row.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
        row.addView(dp, new LinearLayout.LayoutParams(0, -2, 2.2f));
        row.addView(hp, new LinearLayout.LayoutParams(0, -2, 1));
        TextView colon = Ui.text(a, 20, Ui.label(a), true);
        colon.setText(":");
        row.addView(colon);
        row.addView(mp, new LinearLayout.LayoutParams(0, -2, 1));
        new Sheet(a, title).view(row).cancel().button(a.getString(R.string.ok), true, false, () -> {
            java.util.Calendar r = java.util.Calendar.getInstance();
            r.setTimeInMillis(base + dp.getValue() * 86_400_000L);
            r.set(java.util.Calendar.HOUR_OF_DAY, hp.getValue());
            r.set(java.util.Calendar.MINUTE, mp.getValue());
            r.set(java.util.Calendar.SECOND, 0);
            r.set(java.util.Calendar.MILLISECOND, 0);
            cb.on(r.getTimeInMillis());
        }).show();
    }

    private static android.widget.NumberPicker wheel(Activity a, String[] labels, int value) {
        android.widget.NumberPicker np = new android.widget.NumberPicker(a);
        np.setMinValue(0);
        np.setMaxValue(labels.length - 1);
        np.setDisplayedValues(labels);
        np.setValue(value);
        np.setWrapSelectorWheel(false);
        np.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        return np;
    }

    public static void input(Activity a, String title, String hint, String initial, boolean multiline, TextCallback cb) {
        Sheet s = new Sheet(a, title);
        final EditText e = new EditText(a);
        e.setHint(hint);
        e.setHintTextColor(Ui.secondary(a));
        e.setTextColor(Ui.label(a));
        e.setTextSize(16);
        e.setBackground(Ui.round(Ui.fill(a), Ui.dp(a, 16)));
        e.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        if (multiline) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMaxLines(6);
        } else e.setSingleLine(true);
        if (initial != null) { e.setText(initial); e.setSelection(e.length()); }
        LinearLayout box = new LinearLayout(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 20), Ui.dp(a, 4));
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        s.view(box);
        s.cancel().button(a.getString(R.string.ok), true, false, () -> {
            String t = e.getText().toString().trim();
            if (!t.isEmpty()) cb.on(t);
        });
        Window w = s.d.getWindow();
        if (w != null) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        s.show();
        e.requestFocus();
    }
}
