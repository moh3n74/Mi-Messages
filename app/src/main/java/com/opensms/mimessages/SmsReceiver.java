package com.opensms.mimessages;

import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

/** Receives incoming SMS (SMS_DELIVER, only delivered to the default SMS app), stores it and notifies. */
public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) return;
        final SmsMessage[] parts;
        try { parts = Telephony.Sms.Intents.getMessagesFromIntent(intent); } catch (Exception e) { return; }
        if (parts == null || parts.length == 0 || parts[0] == null) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage p : parts) if (p != null && p.getMessageBody() != null) body.append(p.getMessageBody());
        final String address = parts[0].getDisplayOriginatingAddress();
        final long sentAt = parts[0].getTimestampMillis();
        final int sub = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX",
                intent.getIntExtra("subscription", -1));
        final String text = body.toString();
        final Context c = context.getApplicationContext();
        final PendingResult pr = goAsync();
        Util.RX.execute(() -> {
            try {
                // Xiaomi-style filtering: blocked numbers, blocked keywords and (optionally) ad lines go to Blocked messages.
                String reason = null;
                if (Util.isBlocked(c, address)) reason = "number";
                else {
                    String kw = Util.keywordMatch(c, text);
                    if (kw != null) reason = "keyword:" + kw;
                    else if (Util.blockAds(c) && Util.isAdLine(address) && !Util.isKnown(c, address)) reason = "ad";
                }
                if (reason != null) {
                    AppDb.BlockedMsg bm = new AppDb.BlockedMsg();
                    bm.address = address; bm.body = text; bm.date = System.currentTimeMillis(); bm.subId = sub; bm.reason = reason;
                    AppDb.get(c).addBlocked(bm);
                    return;
                }
                ContentValues v = new ContentValues();
                v.put(Telephony.Sms.ADDRESS, address);
                v.put(Telephony.Sms.BODY, text);
                v.put(Telephony.Sms.DATE, System.currentTimeMillis());
                v.put(Telephony.Sms.DATE_SENT, sentAt);
                v.put(Telephony.Sms.READ, 0);
                v.put(Telephony.Sms.SEEN, 0);
                v.put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX);
                if (sub >= 0) v.put(Telephony.Sms.SUBSCRIPTION_ID, sub);
                long tid = -1;
                try { tid = Telephony.Threads.getOrCreateThreadId(c, address); v.put(Telephony.Sms.THREAD_ID, tid); }
                catch (Exception ignored) { }
                android.net.Uri uri = null;
                try { uri = c.getContentResolver().insert(Telephony.Sms.Inbox.CONTENT_URI, v); } catch (Exception ignored) { }
                int h = Repo.otpDeleteHours(c);
                if (uri != null && h > 0 && Util.smartOtp(c) && Util.findCode(text) != null) {
                    long now = System.currentTimeMillis();
                    AppDb.get(c).addOtp(uri.toString(), tid, now);
                    ScheduledReceiver.scheduleOtpClean(c, now + h * 3600_000L + 60_000L);
                }
                boolean spam = false;
                try { spam = Spam.incoming(c, tid, address, text); } catch (Exception ignored) { }
                if (uri != null) Snapshot.refreshThread(c, tid, true, spam);
                if (!spam || Util.prefs(c).getBoolean("notif_spam", false)) Notifier.onIncomingSms(c, tid, address);
            } catch (Exception ignored) {
            } finally { pr.finish(); }
        });
    }
}
