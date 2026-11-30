package com.opensms.mimessages;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.util.List;

/** "Send Later": fires scheduled messages via AlarmManager and re-arms them after reboot/update. */
public class ScheduledReceiver extends BroadcastReceiver {
    public static final String ACTION_SEND = "com.opensms.mimessages.SEND_SCHEDULED";
    public static final String ACTION_CLEAN_OTP = "com.opensms.mimessages.CLEAN_OTP";

    /** Inexact alarm that moves old verification-code messages to Trash (Settings → auto-delete codes). */
    public static void scheduleOtpClean(Context c, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ACTION_CLEAN_OTP).setClass(c, ScheduledReceiver.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0x07C0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); } catch (Exception ignored) { }
    }

    static PendingIntent pi(Context c, long id) {
        Intent i = new Intent(ACTION_SEND).setClass(c, ScheduledReceiver.class)
                .setData(Uri.parse("mimessages://scheduled/" + id)).putExtra("id", id);
        return PendingIntent.getBroadcast(c, (int) id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void schedule(Context c, long id, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent p = pi(c, id);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        }
    }

    public static void cancel(Context c, long id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pi(c, id));
    }

    /** Sends a scheduled message now and removes it. Call off the main thread. */
    public static void sendNow(Context c, AppDb.Scheduled s) {
        AppDb.get(c).removeScheduled(s.id);
        cancel(c, s.id);
        if (!Util.isDefault(c)) { Notifier.sendFailed(c, s.recipients); return; }
        byte[] jpeg = null;
        if (s.image != null) { File f = new File(s.image); jpeg = ImageUtil.readFile(f); f.delete(); }
        List<String> rec = Util.splitAddrs(s.recipients);
        if (!rec.isEmpty()) SmsSender.sendToConversation(c, rec, s.body, null, jpeg, s.subId);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        final String action = intent.getAction();
        final PendingResult pr = goAsync();
        Util.RX.execute(() -> {
            try {
                if (ACTION_CLEAN_OTP.equals(action)) {
                    Repo.cleanOtp(c);
                } else if (ACTION_SEND.equals(action)) {
                    AppDb.Scheduled s = AppDb.get(c).scheduledById(intent.getLongExtra("id", -1));
                    if (s != null) {
                        if (s.at <= System.currentTimeMillis() + 120_000) sendNow(c, s);
                        else schedule(c, s.id, s.at); // early/foreign trigger: re-arm
                    }
                } else {
                    long now = System.currentTimeMillis();
                    for (AppDb.Scheduled s : AppDb.get(c).allScheduled()) {
                        if (s.at <= now) sendNow(c, s); else schedule(c, s.id, s.at);
                    }
                    if (Repo.otpDeleteHours(c) > 0) scheduleOtpClean(c, now + 3600_000L);
                }
            } catch (Exception ignored) {
            } finally { pr.finish(); }
        });
    }
}
