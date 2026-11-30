package com.opensms.mimessages;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** All timed (scheduled) messages across conversations. */
public class ScheduledListActivity extends Activity {
    private List<AppDb.Scheduled> items = new ArrayList<>();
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
            final List<AppDb.Scheduled> l = AppDb.get(app).allScheduled();
            for (AppDb.Scheduled s : l) for (String a : Util.splitAddrs(s.recipients)) Util.contactName(app, a);
            Util.MAIN.post(() -> { if (!isFinishing()) { items = l; loaded = true; render(); } });
        });
    }

    private void render() {
        Grouped g = new Grouped(this, getString(R.string.scheduled_messages));
        g.section(null);
        if (items.isEmpty()) {
            TextView t = Ui.text(this, 15, Ui.secondary(this), false);
            t.setText(loaded ? R.string.no_scheduled : R.string.loading);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 32), 0, Ui.dp(this, 32));
            g.custom(t);
        }
        for (final AppDb.Scheduled s : items) {
            final List<String> addrs = Util.splitAddrs(s.recipients);
            final String name = Util.cachedGroupName(addrs);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView n = Ui.text(this, 16, Ui.label(this), true);
            n.setText(name);
            n.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            Ui.ellipsize(n, 1);
            col.addView(n);
            TextView when = Ui.text(this, 13, Ui.blue(this), false);
            when.setText(getString(R.string.send_later_at, Util.scheduleDate(this, s.at)));
            when.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            col.addView(when);
            TextView body = Ui.text(this, 14, Ui.secondary(this), false);
            String t = s.body == null ? "" : s.body;
            if (s.image != null) t = "\uD83D\uDCF7 " + getString(R.string.photo) + (t.isEmpty() ? "" : " " + t);
            body.setText(t.replace('\n', ' '));
            Ui.ellipsize(body, 2);
            body.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            col.addView(body);
            LinearLayout r = g.custom(col);
            r.setBackground(Ui.pressable(this, Color.TRANSPARENT, 0));
            r.setOnClickListener(v -> {
                final Context app = getApplicationContext();
                new Sheet(this, name)
                        .item(getString(R.string.open_in_chat), Icon.BUBBLE, false, () -> {
                            Intent i = new Intent(this, ChatActivity.class);
                            if (s.threadId >= 0) i.putExtra("thread_id", s.threadId);
                            i.putExtra("address", s.recipients);
                            startActivity(i);
                        })
                        .item(getString(R.string.send_now), Icon.SEND, false, () -> Util.IO.execute(() -> {
                            ScheduledReceiver.sendNow(app, s);
                            Util.MAIN.post(this::load);
                        }))
                        .item(getString(R.string.change_time), Icon.CLOCK, false, () -> Sheet.pickTime(this, getString(R.string.change_time), s.at, at -> {
                            if (at <= System.currentTimeMillis()) return;
                            Util.IO.execute(() -> {
                                AppDb.get(app).updateScheduledAt(s.id, at);
                                ScheduledReceiver.schedule(app, s.id, at);
                                Util.MAIN.post(this::load);
                            });
                        }))
                        .item(getString(R.string.delete), Icon.TRASH, true, () -> Util.IO.execute(() -> {
                            ScheduledReceiver.cancel(app, s.id);
                            AppDb.get(app).removeScheduled(s.id);
                            if (s.image != null) new File(s.image).delete();
                            Util.MAIN.post(this::load);
                        })).show();
            });
        }
        setContentView(g.root);
    }
}
