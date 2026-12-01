package com.opensms.mimessages;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Settings in the Xiaomi grouped-list style. */
public class SettingsActivity extends Activity {
    private TextView defaultValue, keepValue, accentValue, themeValue, fontValue, otpValue, simValue;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        build();
    }

    private void build() {
        final SharedPreferences sp = Util.prefs(this);
        Grouped g = new Grouped(this, getString(R.string.settings));

        g.section(getString(R.string.sec_general));
        defaultValue = g.value(getString(R.string.default_status), "", () -> {
            if (!Util.isDefault(this)) Util.requestDefault(this, 1);
        });

        g.section(getString(R.string.sec_notifications));
        g.toggle(getString(R.string.show_notifications), null, !sp.getBoolean("notif_off", false),
                (v, on) -> sp.edit().putBoolean("notif_off", !on).apply());
        g.toggle(getString(R.string.popup_notifications), getString(R.string.popup_notifications_sub), sp.getBoolean("notif_popup", true),
                (v, on) -> sp.edit().putBoolean("notif_popup", on).apply());
        g.toggle(getString(R.string.lock_content), getString(R.string.lock_content_sub), sp.getBoolean("lock_content", true),
                (v, on) -> sp.edit().putBoolean("lock_content", on).apply());
        g.value(getString(R.string.sound_vibration), getString(R.string.sound_vibration_sub), "", this::openChannelSettings);
        g.toggle(getString(R.string.notif_for_service), getString(R.string.notif_for_service_sub), sp.getBoolean("notif_service", true),
                (v, on) -> sp.edit().putBoolean("notif_service", on).apply());

        g.section(getString(R.string.sec_sms));
        g.toggle(getString(R.string.delivery_reports), getString(R.string.delivery_reports_sub), sp.getBoolean("delivery_reports", true),
                (v, on) -> sp.edit().putBoolean("delivery_reports", on).apply());
        g.toggle(getString(R.string.group_messaging), getString(R.string.group_messaging_sub), sp.getBoolean("group_mms", true),
                (v, on) -> sp.edit().putBoolean("group_mms", on).apply());
        g.toggle(getString(R.string.show_count), getString(R.string.show_count_sub), sp.getBoolean("show_count", true),
                (v, on) -> sp.edit().putBoolean("show_count", on).apply());
        simValue = g.value(getString(R.string.default_sim), getString(R.string.default_sim_sub), "", this::chooseSim);

        g.section(getString(R.string.sec_organize));
        g.toggle(getString(R.string.fold_service), getString(R.string.fold_service_sub), sp.getBoolean("fold_service", true),
                (v, on) -> sp.edit().putBoolean("fold_service", on).apply());
        g.value(getString(R.string.common_phrases), "", () -> startActivity(new Intent(this, TemplatesActivity.class)));

        g.section(getString(R.string.sec_smart));
        g.toggle(getString(R.string.smart_otp), getString(R.string.smart_otp_sub), sp.getBoolean("smart_otp", true),
                (v, on) -> sp.edit().putBoolean("smart_otp", on).apply());
        g.toggle(getString(R.string.delete_codes), getString(R.string.delete_codes_sub), sp.getBoolean("delete_codes", false),
                (v, on) -> sp.edit().putBoolean("delete_codes", on).apply());
        otpValue = g.value(getString(R.string.otp_autodelete), getString(R.string.otp_autodelete_sub), "", this::chooseOtp);

        g.section(getString(R.string.sec_blocking));
        g.value(getString(R.string.blocked_messages), "", () -> openBlocked(0));
        g.value(getString(R.string.blocked_contacts), "", () -> openBlocked(1));
        g.value(getString(R.string.blocked_keywords), "", () -> openBlocked(2));
        g.toggle(getString(R.string.spam_filter), getString(R.string.spam_filter_sub), sp.getBoolean("spam_filter", true),
                (v, on) -> sp.edit().putBoolean("spam_filter", on).apply());
        g.toggle(getString(R.string.notif_spam), getString(R.string.notif_spam_sub), sp.getBoolean("notif_spam", false),
                (v, on) -> sp.edit().putBoolean("notif_spam", on).apply());
        g.toggle(getString(R.string.block_ads), getString(R.string.block_ads_sub), sp.getBoolean("block_ads", false),
                (v, on) -> sp.edit().putBoolean("block_ads", on).apply());

        g.section(getString(R.string.sec_appearance));
        themeValue = g.value(getString(R.string.dark_mode), "", this::chooseTheme);
        accentValue = g.value(getString(R.string.bubble_color), "", this::chooseAccent);
        fontValue = g.value(getString(R.string.font_size), "", this::chooseFont);

        g.section(getString(R.string.sec_history));
        keepValue = g.value(getString(R.string.keep_messages), getString(R.string.keep_messages_sub), "", this::chooseKeep);
        g.value(getString(R.string.trash), getString(R.string.trash_sub), "", () -> startActivity(new Intent(this, RecentlyDeletedActivity.class)));

        g.footer(getString(R.string.about));
        setContentView(g.root);
        refresh();
    }

    private void openBlocked(int tab) { startActivity(new Intent(this, BlockedActivity.class).putExtra("tab", tab)); }

    private void openChannelSettings() {
        try {
            Notifier.ensureChannels(this);
            Intent i;
            if (Build.VERSION.SDK_INT >= 26) {
                i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                i.putExtra(Settings.EXTRA_CHANNEL_ID, Notifier.messageChannel(this));
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()));
            }
            startActivity(i);
        } catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    private static final int[] OTP_HOURS = {0, 1, 24, 168};

    private String otpLabel(int h) {
        return getString(h == 1 ? R.string.after_1h : h == 24 ? R.string.after_24h : h == 168 ? R.string.after_7d : R.string.off);
    }

    private void chooseOtp() {
        String[] opts = new String[OTP_HOURS.length];
        int cur = 0, h = Repo.otpDeleteHours(this);
        for (int i = 0; i < OTP_HOURS.length; i++) { opts[i] = otpLabel(OTP_HOURS[i]); if (OTP_HOURS[i] == h) cur = i; }
        Sheet.choose(this, getString(R.string.otp_autodelete), opts, cur, w -> {
            Util.prefs(this).edit().putInt("otp_delete_h", OTP_HOURS[w]).apply();
            if (OTP_HOURS[w] > 0) ScheduledReceiver.scheduleOtpClean(getApplicationContext(), System.currentTimeMillis() + 60_000L);
            refresh();
        });
    }

    private String keepLabel(int k) {
        return getString(k == 1 ? R.string.one_year : k == 2 ? R.string.thirty_days : R.string.forever);
    }

    private void chooseKeep() {
        final String[] opts = {getString(R.string.forever), getString(R.string.one_year), getString(R.string.thirty_days)};
        int cur = Util.prefs(this).getInt("keep", 0);
        Sheet.choose(this, getString(R.string.keep_messages), opts, cur, w -> {
            if (w == 0) { Util.prefs(this).edit().putInt("keep", 0).apply(); refresh(); return; }
            Sheet.confirm(this, getString(R.string.keep_messages), getString(R.string.keep_confirm, opts[w]), getString(R.string.delete), true, () -> {
                Util.prefs(this).edit().putInt("keep", w).apply();
                refresh();
                final Context app = getApplicationContext();
                Util.IO.execute(() -> Repo.applyRetention(app));
            });
        });
    }

    private void chooseAccent() {
        final String[] opts = new String[Ui.ACCENTS.length];
        for (int i = 0; i < opts.length; i++) opts[i] = getString(Ui.ACCENT_NAMES[i]);
        Sheet.choose(this, getString(R.string.bubble_color), opts, Util.prefs(this).getInt("accent", 0), w -> {
            Util.prefs(this).edit().putInt("accent", w).apply();
            refresh();
        });
    }

    private void chooseTheme() {
        final String[] opts = {getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)};
        Sheet.choose(this, getString(R.string.dark_mode), opts, Ui.themeMode(this), w -> {
            Util.prefs(this).edit().putInt("theme", w).apply();
            recreate();
        });
    }

    private void chooseFont() {
        final String[] opts = {getString(R.string.font_small), getString(R.string.font_normal), getString(R.string.font_large), getString(R.string.font_xl)};
        Sheet.choose(this, getString(R.string.font_size), opts, Util.prefs(this).getInt("font", 1), w -> {
            Util.prefs(this).edit().putInt("font", w).apply();
            refresh();
        });
    }

    private void chooseSim() {
        final List<SubscriptionInfo> sims = Util.sims(this);
        if (sims.isEmpty()) { Toast.makeText(this, R.string.no_sim, Toast.LENGTH_SHORT).show(); return; }
        String[] labels = new String[sims.size()];
        int cur = -1, saved = Util.prefs(this).getInt("sim_last", -1);
        for (int i = 0; i < sims.size(); i++) {
            labels[i] = Util.simLabel(this, sims.get(i));
            if (sims.get(i).getSubscriptionId() == saved) cur = i;
        }
        Sheet.choose(this, getString(R.string.default_sim), labels, cur, w -> {
            Util.prefs(this).edit().putInt("sim_last", sims.get(w).getSubscriptionId()).apply();
            refresh();
        });
    }

    private void refresh() {
        if (defaultValue == null) return;
        SharedPreferences sp = Util.prefs(this);
        int ai = sp.getInt("accent", 0);
        accentValue.setText(Ui.ACCENT_NAMES[ai >= 0 && ai < Ui.ACCENT_NAMES.length ? ai : 0]);
        accentValue.setTextColor(Ui.accent(this));
        int tm = Ui.themeMode(this);
        themeValue.setText(tm == 1 ? R.string.theme_light : tm == 2 ? R.string.theme_dark : R.string.theme_system);
        int f = sp.getInt("font", 1);
        fontValue.setText(f == 0 ? R.string.font_small : f == 2 ? R.string.font_large : f == 3 ? R.string.font_xl : R.string.font_normal);
        defaultValue.setText(Util.isDefault(this) ? R.string.yes_default : R.string.no_default);
        defaultValue.setTextColor(Util.isDefault(this) ? Ui.secondary(this) : Ui.red(this));
        keepValue.setText(keepLabel(sp.getInt("keep", 0)));
        otpValue.setText(otpLabel(Repo.otpDeleteHours(this)));
        String simLabel = getString(R.string.sim_auto);
        int saved = sp.getInt("sim_last", -1);
        for (SubscriptionInfo s : Util.sims(this)) if (s.getSubscriptionId() == saved) simLabel = Util.simLabel(this, s);
        simValue.setText(simLabel);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }
}
