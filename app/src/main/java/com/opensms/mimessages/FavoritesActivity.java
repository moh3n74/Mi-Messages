package com.opensms.mimessages;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Favorite (starred) messages from all conversations. A copy of the text is kept even if the message is deleted. */
public class FavoritesActivity extends Activity {
    private List<AppDb.Fav> items = new ArrayList<>();
    private boolean loaded;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final List<AppDb.Fav> l = AppDb.get(app).favorites();
            for (AppDb.Fav f : l) for (String a : Util.splitAddrs(f.address)) Util.contactName(app, a);
            Util.MAIN.post(() -> { if (!isFinishing()) { items = l; loaded = true; render(); } });
        });
    }

    private void render() {
        Grouped g = new Grouped(this, getString(R.string.favorites));
        g.section(null);
        if (items.isEmpty()) {
            TextView t = Ui.text(this, 15, Ui.secondary(this), false);
            t.setText(loaded ? R.string.no_favorites : R.string.loading);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 32), 0, Ui.dp(this, 32));
            g.custom(t);
        }
        for (final AppDb.Fav f : items) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.TOP);
            AvatarView av = new AvatarView(this);
            List<String> addrs = Util.splitAddrs(f.address);
            String name = addrs.size() > 1 ? Util.cachedGroupName(addrs) : Util.cachedName(f.address);
            av.bind(addrs, name);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
            ap.setMarginEnd(Ui.dp(this, 14));
            row.addView(av, ap);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout l1 = new LinearLayout(this);
            TextView n = Ui.text(this, 15, Ui.label(this), true);
            n.setText(f.out ? getString(R.string.me_to, name) : name);
            Ui.ellipsize(n, 1);
            n.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            l1.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
            TextView d = Ui.text(this, 12, Ui.secondary(this), false);
            d.setText(Util.shortDate(this, f.date));
            l1.addView(d);
            col.addView(l1);
            TextView body = Ui.text(this, 15, Ui.label(this), false);
            body.setText(f.body);
            body.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            body.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            body.setBackground(Ui.round(f.out ? Ui.fill(this) : Ui.incoming(this), Ui.dp(this, 14)));
            Ui.ellipsize(body, 6);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
            bl.topMargin = Ui.dp(this, 6);
            col.addView(body, bl);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout r = g.custom(row);
            r.setBackground(Ui.pressable(this, Color.TRANSPARENT, 0));
            r.setOnClickListener(v -> new Sheet(this, name)
                    .item(getString(R.string.open_in_chat), Icon.BUBBLE, false, () -> {
                        Intent i = new Intent(this, ChatActivity.class);
                        if (f.threadId >= 0) i.putExtra("thread_id", f.threadId);
                        i.putExtra("address", f.address);
                        i.putExtra("focus_date", f.date);
                        startActivity(i);
                    })
                    .item(getString(R.string.copy), Icon.COPY, false, () -> {
                        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("message", f.body == null ? "" : f.body));
                        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
                    })
                    .item(getString(R.string.unfavorite), Icon.STAR, true, () -> {
                        final Context app = getApplicationContext();
                        Util.IO.execute(() -> { AppDb.get(app).removeFavorite(f.key); Util.MAIN.post(this::load); });
                    }).show());
        }
        setContentView(g.root);
    }
}
