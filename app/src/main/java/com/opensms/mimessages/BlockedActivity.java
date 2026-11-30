package com.opensms.mimessages;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Telephony;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Xiaomi-style "Blocked" screen: blocked messages, blocked numbers and blocked keywords. */
public class BlockedActivity extends Activity {
    private int tab;
    private List<AppDb.BlockedMsg> msgs = new ArrayList<>();
    private List<String[]> numbers = new ArrayList<>(); // {number, name}
    private List<String> keywords = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        tab = getIntent().getIntExtra("tab", 0);
        load();
    }

    private void load() {
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final List<AppDb.BlockedMsg> m = AppDb.get(app).blockedMsgs();
            for (AppDb.BlockedMsg x : m) Util.contactName(app, x.address);
            final List<String[]> nums = new ArrayList<>();
            for (String n : Util.blockedNumbers(app)) nums.add(new String[]{n, Util.contactName(app, n)});
            final List<String> kws = Util.blockKeywords(app);
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                msgs = m; numbers = nums; keywords = kws;
                render();
            });
        });
    }

    private void render() {
        Grouped g = new Grouped(this, getString(R.string.blocked_messages));
        if (tab != 0 || !msgs.isEmpty()) {
            ImageView act = new ImageView(this);
            act.setImageDrawable(new Icon(this, tab == 0 ? Icon.TRASH : Icon.PLUS, Ui.label(this), 22));
            act.setScaleType(ImageView.ScaleType.CENTER);
            act.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 22)));
            act.setOnClickListener(v -> { if (tab == 0) clearAll(); else if (tab == 1) addNumber(); else addKeyword(); });
            g.barAction(act);
        }

        // segmented control
        LinearLayout seg = new LinearLayout(this);
        seg.setBackground(Ui.round(Ui.fill(this), Ui.dp(this, 20)));
        seg.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        int[] labels = {R.string.tab_messages, R.string.tab_numbers, R.string.tab_keywords};
        for (int i = 0; i < 3; i++) {
            final int w = i;
            TextView t = Ui.text(this, 14, i == tab ? Ui.label(this) : Ui.secondary(this), i == tab);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setBackground(i == tab ? Ui.round(Ui.sheet(this), Ui.dp(this, 17)) : null);
            t.setOnClickListener(v -> { tab = w; render(); });
            seg.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1));
        }
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 6));
        g.body.addView(seg, sl);

        g.section(null);
        if (tab == 0) {
            if (msgs.isEmpty()) emptyRow(g, R.string.no_blocked_messages);
            for (final AppDb.BlockedMsg m : msgs) {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                LinearLayout l1 = new LinearLayout(this);
                TextView n = Ui.text(this, 16, Ui.label(this), true);
                n.setText(Util.cachedName(m.address));
                Ui.ellipsize(n, 1);
                n.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                l1.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
                TextView d = Ui.text(this, 12, Ui.secondary(this), false);
                d.setText(Util.shortDate(this, m.date));
                l1.addView(d);
                col.addView(l1);
                TextView body = Ui.text(this, 14, Ui.secondary(this), false);
                body.setText(m.body == null ? "" : m.body.replace('\n', ' '));
                Ui.ellipsize(body, 2);
                body.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                col.addView(body);
                TextView why = Ui.text(this, 11, Ui.red(this), false);
                why.setText(reason(m.reason));
                why.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                col.addView(why);
                LinearLayout r = g.custom(col);
                r.setBackground(Ui.pressable(this, Color.TRANSPARENT, 0));
                r.setOnClickListener(v -> messageMenu(m));
            }
        } else if (tab == 1) {
            if (numbers.isEmpty()) emptyRow(g, R.string.no_blocked);
            for (final String[] n : numbers) {
                String sub = n[1].equals(Util.pretty(n[0])) ? null : Util.pretty(n[0]);
                g.value(n[1], sub, getString(R.string.unblock), () -> Sheet.confirm(this, n[1], null, getString(R.string.unblock), false, () -> {
                    final Context app = getApplicationContext();
                    Util.IO.execute(() -> { Util.unblock(app, n[0]); Util.MAIN.post(this::load); });
                }));
            }
            g.footer(getString(R.string.blocked_numbers_info));
        } else {
            if (keywords.isEmpty()) emptyRow(g, R.string.no_keywords);
            for (final String k : keywords) {
                g.value(k, getString(R.string.remove), () -> {
                    Util.setBlockKeyword(this, k, false);
                    load();
                });
            }
            g.footer(getString(R.string.keywords_info));
        }
        setContentView(g.root);
    }

    private void emptyRow(Grouped g, int text) {
        TextView t = Ui.text(this, 15, Ui.secondary(this), false);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
        g.custom(t);
    }

    private String reason(String r) {
        if (r == null) return "";
        if (r.startsWith("keyword:")) return getString(R.string.reason_keyword, r.substring(8));
        if (r.equals("ad")) return getString(R.string.reason_ad);
        return getString(R.string.reason_number);
    }

    private void messageMenu(final AppDb.BlockedMsg m) {
        new Sheet(this, Util.cachedName(m.address))
                .item(getString(R.string.restore_to_inbox), Icon.READ, false, () -> restore(m))
                .item(getString(R.string.copy), Icon.COPY, false, () -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("message", m.body == null ? "" : m.body));
                    Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
                })
                .item(getString(R.string.delete), Icon.TRASH, true, () -> {
                    final Context app = getApplicationContext();
                    Util.IO.execute(() -> { AppDb.get(app).removeBlocked(m.id); Util.MAIN.post(this::load); });
                })
                .show();
    }

    private void restore(final AppDb.BlockedMsg m) {
        if (!Util.isDefault(this)) { Toast.makeText(this, R.string.need_default, Toast.LENGTH_LONG).show(); return; }
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            boolean ok = false;
            try {
                ContentValues v = new ContentValues();
                v.put(Telephony.Sms.ADDRESS, m.address);
                v.put(Telephony.Sms.BODY, m.body);
                v.put(Telephony.Sms.DATE, m.date);
                v.put(Telephony.Sms.READ, 1);
                v.put(Telephony.Sms.SEEN, 1);
                v.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX);
                if (m.subId >= 0) v.put(Telephony.Sms.SUBSCRIPTION_ID, m.subId);
                try { v.put(Telephony.Sms.THREAD_ID, Telephony.Threads.getOrCreateThreadId(app, m.address)); } catch (Exception ignored) { }
                ok = app.getContentResolver().insert(Telephony.Sms.Inbox.CONTENT_URI, v) != null;
            } catch (Exception ignored) { }
            if (ok) AppDb.get(app).removeBlocked(m.id);
            final boolean fok = ok;
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                Toast.makeText(this, fok ? R.string.restored : R.string.error_generic, Toast.LENGTH_SHORT).show();
                load();
            });
        });
    }

    private void clearAll() {
        Sheet.confirm(this, getString(R.string.clear_blocked_q), null, getString(R.string.delete_all), true, () -> {
            final Context app = getApplicationContext();
            Util.IO.execute(() -> { AppDb.get(app).clearBlocked(); Util.MAIN.post(this::load); });
        });
    }

    private void addNumber() {
        Sheet.input(this, getString(R.string.add_blocked_number), getString(R.string.enter_name_number), null, false, t -> {
            final String n = t.trim();
            final Context app = getApplicationContext();
            Util.IO.execute(() -> { Util.block(app, n); Util.MAIN.post(this::load); });
        });
    }

    private void addKeyword() {
        Sheet.input(this, getString(R.string.add_keyword), getString(R.string.keyword_hint), null, false, t -> {
            Util.setBlockKeyword(this, t, true);
            load();
        });
    }
}
