package com.opensms.mimessages;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Settings → Theme (پوسته): colour swatches, light/dark mode and AMOLED black, with a live preview.
 * A colour tap rebuilds this screen in place; every other activity re-creates itself on resume
 * because {@link Ui#styleSig} changed.
 */
public class ThemeActivity extends Activity {
    private final String[] sig = new String[1];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        sig[0] = Ui.styleSig(this);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.recreateIfChanged(this, sig);
    }

    private void build() {
        Grouped g = new Grouped(this, getString(R.string.theme));

        g.section(getString(R.string.theme_preview));
        g.custom(preview());

        g.section(getString(R.string.theme_colors));
        g.custom(swatches());

        g.section(getString(R.string.theme_mode));
        g.custom(modeChips());
        g.toggle(getString(R.string.amoled), getString(R.string.amoled_sub), Ui.amoled(this), (v, on) -> {
            Util.prefs(this).edit().putBoolean("amoled", on).apply();
            if (Ui.dark(this)) Util.MAIN.post(this::rebuild);
            else sig[0] = Ui.styleSig(this);
        });

        setContentView(g.root);
    }

    private void rebuild() {
        sig[0] = Ui.styleSig(this);
        build();
    }

    // ------------------------------------------------------------------ preview

    private View preview() {
        Context c = this;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));

        // a conversation-list row: avatar, bold name, time in accent, unread badge
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        AvatarView av = new AvatarView(c);
        av.bind(java.util.Collections.singletonList("preview"), getString(R.string.preview_name));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44));
        al.setMarginEnd(Ui.dp(c, 14));
        row.addView(av, al);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout l1 = new LinearLayout(c);
        TextView name = Ui.heavy(c, 16, Ui.label(c));
        name.setText(R.string.preview_name);
        name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        l1.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        TextView time = Ui.text(c, 12, Ui.blue(c), false);
        time.setText(Util.time(System.currentTimeMillis()));
        l1.addView(time);
        col.addView(l1);
        LinearLayout l2 = new LinearLayout(c);
        l2.setGravity(Gravity.CENTER_VERTICAL);
        TextView snip = Ui.text(c, 14, Ui.secondary(c), false);
        snip.setText(R.string.preview_in);
        Ui.ellipsize(snip, 1);
        snip.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        l2.addView(snip, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = Ui.text(c, 11, Ui.onAccent(c), true);
        badge.setText(Ui.count(2));
        badge.setGravity(Gravity.CENTER);
        badge.setMinWidth(Ui.dp(c, 20));
        badge.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 6), 0);
        badge.setBackground(Ui.round(Ui.blue(c), Ui.dp(c, 10)));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, Ui.dp(c, 20));
        bl.setMarginStart(Ui.dp(c, 8));
        l2.addView(badge, bl);
        col.addView(l2);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(row);

        // bubbles: received (neutral) and sent (theme colour, readable text)
        boolean rtl = Ui.rtl(c);
        TextView in = bubble(getString(R.string.preview_in), Ui.incoming(c), Ui.label(c), rtl);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
        il.gravity = Gravity.START;
        il.topMargin = Ui.dp(c, 16);
        box.addView(in, il);
        TextView out = bubble(getString(R.string.preview_out), Ui.accent(c), Ui.onBubble(c), !rtl);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, -2);
        ol.gravity = Gravity.END;
        ol.topMargin = Ui.dp(c, 6);
        box.addView(out, ol);

        // composer: rounded field + circular send button
        LinearLayout comp = new LinearLayout(c);
        comp.setGravity(Gravity.CENTER_VERTICAL);
        TextView field = Ui.text(c, 15, Ui.tertiary(c), false);
        field.setText(R.string.text_message);
        field.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        field.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 16), Ui.dp(c, 10));
        field.setBackground(Ui.round(Ui.fill(c), Ui.dp(c, 22)));
        comp.addView(field, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView send = new ImageView(c);
        send.setImageDrawable(new Icon(c, Icon.SEND, Ui.onAccent(c), 20));
        send.setScaleType(ImageView.ScaleType.CENTER);
        send.setBackground(Ui.circle(Ui.blue(c)));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44));
        sl.setMarginStart(Ui.dp(c, 8));
        comp.addView(send, sl);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = Ui.dp(c, 16);
        box.addView(comp, cl);
        return box;
    }

    private TextView bubble(String text, int bg, int fg, boolean end) {
        TextView t = Ui.text(this, 15, fg, false);
        t.setText(text);
        t.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.6f));
        t.setPadding(Ui.dp(this, 15), Ui.dp(this, 10), Ui.dp(this, 15), Ui.dp(this, 10));
        t.setBackground(new BubbleDrawable(this, bg).set(bg, end, false, false, false));
        return t;
    }

    // ------------------------------------------------------------------ swatch grid

    private View swatches() {
        final int perRow = 5;
        boolean dark = Ui.dark(this);
        int cur = Ui.themeIndex(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = null;
        for (int i = 0; i < Ui.THEMES.length; i++) {
            if (i % perRow == 0) {
                line = new LinearLayout(this);
                line.setBaselineAligned(false);
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) ll.topMargin = Ui.dp(this, 12);
                grid.addView(line, ll);
            }
            line.addView(swatch(i, i == cur, dark), new LinearLayout.LayoutParams(0, -2, 1));
        }
        return grid;
    }

    private View swatch(final int t, boolean selected, boolean dark) {
        Context c = this;
        int col = Ui.themeAccent(t, dark);
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
        cell.setBackground(Ui.pressable(c, Color.TRANSPARENT, Ui.dp(c, 14)));

        FrameLayout ring = new FrameLayout(c);
        int pad = Ui.dp(c, 3);
        ring.setPadding(pad, pad, pad, pad);
        if (selected) {
            GradientDrawable r = new GradientDrawable();
            r.setShape(GradientDrawable.OVAL);
            r.setColor(Color.TRANSPARENT);
            r.setStroke(Ui.dp(c, 2), col);
            ring.setBackground(r);
        }
        ImageView dot = new ImageView(c);
        dot.setBackground(Ui.circle(col));
        dot.setScaleType(ImageView.ScaleType.CENTER);
        if (selected) dot.setImageDrawable(new Icon(c, Icon.CHECK, Ui.onColor(col), 18));
        ring.addView(dot, new FrameLayout.LayoutParams(-1, -1));
        cell.addView(ring, new LinearLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));

        TextView name = Ui.text(c, 11, selected ? Ui.label(c) : Ui.secondary(c), selected);
        name.setText(Ui.THEME_NAMES[t]);
        name.setGravity(Gravity.CENTER);
        Ui.ellipsize(name, 1);
        name.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), 0);
        cell.addView(name, new LinearLayout.LayoutParams(-1, -2));

        cell.setContentDescription(getString(Ui.THEME_NAMES[t]));
        cell.setOnClickListener(v -> {
            if (Ui.themeIndex(this) == t) return;
            Util.prefs(this).edit().putInt("color_theme", t).apply();
            rebuild();
        });
        return cell;
    }

    // ------------------------------------------------------------------ light / dark

    private View modeChips() {
        LinearLayout seg = new LinearLayout(this);
        seg.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        seg.setBackground(Ui.round(Ui.fill(this), Ui.dp(this, 22)));
        int cur = Ui.themeMode(this);
        int[] labels = {R.string.theme_system, R.string.mode_light, R.string.mode_dark};
        for (int i = 0; i < 3; i++) {
            final int m = i;
            boolean on = i == cur;
            TextView t = Ui.text(this, 14, on ? Ui.label(this) : Ui.secondary(this), on);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            Ui.ellipsize(t, 1);
            t.setPadding(Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9));
            t.setBackground(on ? Ui.round(Ui.cell(this), Ui.dp(this, 18)) : Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 18)));
            t.setOnClickListener(v -> {
                if (Ui.themeMode(this) == m) return;
                Util.prefs(this).edit().putInt("theme", m).apply();
                recreate();
            });
            seg.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return seg;
    }
}
