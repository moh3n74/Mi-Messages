package com.opensms.mimessages;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Xiaomi (HyperOS) settings-list builder: back arrow, large title, grey section headers, flat rows. */
public class Grouped {
    public final Activity a;
    public final LinearLayout root, body;
    public final FrameLayout bar;
    private LinearLayout section;

    public Grouped(Activity a, String title) {
        this.a = a;
        Ui.systemBars(a, Ui.groupedBg(a));
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.groupedBg(a));
        bar = new FrameLayout(a);
        ImageView back = new ImageView(a);
        back.setImageDrawable(new Icon(a, Icon.BACK, Ui.label(a), 24));
        back.setScaleType(ImageView.ScaleType.CENTER);
        if (Ui.rtl(a)) back.setScaleX(-1);
        back.setBackground(Ui.pressable(a, Color.TRANSPARENT, Ui.dp(a, 22)));
        back.setOnClickListener(v -> a.finish());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44), Gravity.START | Gravity.CENTER_VERTICAL);
        bl.setMarginStart(Ui.dp(a, 8));
        bar.addView(back, bl);
        root.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(a, 52)));
        ScrollView sv = new ScrollView(a);
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, Ui.dp(a, 32));
        TextView t = Ui.heavy(a, 30, Ui.label(a));
        t.setText(title);
        t.setPadding(Ui.dp(a, 24), Ui.dp(a, 4), Ui.dp(a, 24), Ui.dp(a, 8));
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        body.addView(t, new LinearLayout.LayoutParams(-1, -2));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    /** Adds a view to the toolbar's end side (e.g. a "+" button). */
    public void barAction(View v) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44), Gravity.END | Gravity.CENTER_VERTICAL);
        lp.setMarginEnd(Ui.dp(a, 8));
        bar.addView(v, lp);
    }

    public Grouped section(String header) {
        if (header != null) {
            TextView h = Ui.text(a, 13, Ui.secondary(a), false);
            h.setText(header);
            h.setPadding(Ui.dp(a, 32), Ui.dp(a, 20), Ui.dp(a, 32), Ui.dp(a, 8));
            h.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            body.addView(h, new LinearLayout.LayoutParams(-1, -2));
        } else {
            body.addView(new View(a), new LinearLayout.LayoutParams(-1, Ui.dp(a, 12)));
        }
        // v1.5: each section is a flat rounded card (no dividers, no shadow).
        section = new LinearLayout(a);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setBackground(Ui.round(Ui.cell(a), Ui.dp(a, 20)));
        section.setClipToOutline(true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(a, 16), 0, Ui.dp(a, 16), 0);
        body.addView(section, sl);
        return this;
    }

    public void footer(String text) {
        TextView f = Ui.text(a, 13, Ui.secondary(a), false);
        f.setText(text);
        f.setPadding(Ui.dp(a, 32), Ui.dp(a, 12), Ui.dp(a, 32), Ui.dp(a, 4));
        f.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        body.addView(f, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout row() {
        if (section == null) section(null);
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(a, 60));
        r.setPadding(Ui.dp(a, 20), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        section.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private LinearLayout labels(LinearLayout r, String title, String sub, int color) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.text(a, 16, color, false);
        t.setText(title);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        col.addView(t);
        if (sub != null) {
            TextView s = Ui.text(a, 13, Ui.secondary(a), false);
            s.setText(sub);
            s.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            s.setPadding(0, Ui.dp(a, 2), 0, 0);
            col.addView(s);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMarginEnd(Ui.dp(a, 12));
        r.addView(col, lp);
        return col;
    }

    public Switch toggle(String title, String sub, boolean value, Switch.OnCheckedChangeListener l) {
        LinearLayout r = row();
        labels(r, title, sub, Ui.label(a));
        Switch sw = new Switch(a);
        Ui.tintSwitch(sw);
        sw.setChecked(value);
        sw.setOnCheckedChangeListener(l);
        r.addView(sw);
        r.setBackground(Ui.pressable(a, Color.TRANSPARENT, 0));
        r.setOnClickListener(v -> sw.toggle());
        return sw;
    }

    public TextView value(String title, String value, Runnable onClick) { return value(title, null, value, onClick); }

    public TextView value(String title, String sub, String value, Runnable onClick) {
        LinearLayout r = row();
        labels(r, title, sub, Ui.label(a));
        TextView v = Ui.text(a, 14, Ui.secondary(a), false);
        v.setText(value);
        v.setMaxWidth(Ui.dp(a, 160));
        Ui.ellipsize(v, 1);
        r.addView(v);
        if (onClick != null) {
            ImageView chev = new ImageView(a);
            chev.setImageDrawable(new Icon(a, Icon.CHEVRON_RIGHT, Ui.tertiary(a), 14));
            if (Ui.rtl(a)) chev.setScaleX(-1);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16));
            cl.setMarginStart(Ui.dp(a, 4));
            r.addView(chev, cl);
            r.setBackground(Ui.pressable(a, Color.TRANSPARENT, 0));
            r.setOnClickListener(x -> onClick.run());
        }
        return v;
    }

    public TextView action(String title, int color, Runnable onClick) {
        LinearLayout r = row();
        TextView t = Ui.text(a, 16, color, false);
        t.setText(title);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        r.setBackground(Ui.pressable(a, Color.TRANSPARENT, 0));
        r.setOnClickListener(x -> onClick.run());
        return t;
    }

    /** Empty-state block (icon above text) shown on the page background, outside any card. iconType 0 = no icon. */
    public TextView empty(String text, int iconType) {
        TextView t = Ui.text(a, 15, Ui.secondary(a), false);
        t.setText(text);
        if (iconType != 0) Ui.emptyState(t, iconType);
        else { t.setGravity(Gravity.CENTER); t.setPadding(Ui.dp(a, 32), Ui.dp(a, 48), Ui.dp(a, 32), Ui.dp(a, 48)); }
        body.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    public LinearLayout custom(View v) {
        LinearLayout r = row();
        r.addView(v, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }
}
