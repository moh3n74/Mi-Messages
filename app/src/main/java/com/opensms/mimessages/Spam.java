package com.opensms.mimessages;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * On-device spam detection for unsolicited ads (Persian + English). Nothing leaves the phone.
 * A thread is spam when its sender is not a contact, the user never wrote to it, and its latest
 * incoming message scores as an ad. The user's own choice (move to / out of Spam) always wins.
 */
public final class Spam {
    private Spam() {}

    public static boolean enabled(Context c) { return Util.prefs(c).getBoolean("spam_filter", true); }

    // "لغو11", "لغو 11", "لغو=۵", "ارسال عدد 1", "STOP 11": the unsubscribe line every Iranian bulk ad carries
    private static final Pattern OPT_OUT = Pattern.compile(
            "(لغو|انصراف|عدم\\s*دریافت)\\s*[:=،,\\-]?\\s*(عدد\\s*)?[0-9]{1,3}|ارسال\\s*عدد\\s*[0-9]{1,3}|\\b(stop|unsubscribe)\\b|\\boff\\s*[0-9]{1,3}\\b");
    private static final Pattern LINK = Pattern.compile("(https?://|www\\.|\\b[a-z0-9-]+\\.(ir|com|net|org|me|co|link|app|shop|xyz|site|online)\\b|bit\\.ly|t\\.me/|zaya\\.io|b2n\\.ir)");

    private static final String[] STRONG = {
            "شرط بندی", "شرطبندی", "کازینو", "بونوس", "پیش بینی فوتبال", "بازی انفجار", "پوکر", "بت فوروارد",
            "casino", "betting", "jackpot", "you have won", "you won", "claim your prize",
            "عضو کانال", "فالوور", "کسب درآمد", "درآمد دلاری", "درآمد میلیونی", "وام فوری", "وام بدون ضامن",
            "خرید اقساطی بدون", "کاهش وزن", "لاغری", "قرعه کشی", "برنده خوش شانس"
    };
    private static final String[] WEAK = {
            "تخفیف", "حراج", "جشنواره", "فروش ویژه", "رایگان", "هدیه", "جایزه", "برنده", "کد تخفیف", "ثبت نام",
            "کلیک کنید", "کلیک", "لینک", "عضو شوید", "مشاوره رایگان", "وام", "بدون ضامن", "اقساط", "اقساطی",
            "آخرین فرصت", "فقط تا", "فرصت محدود", "ظرفیت محدود", "پیشنهاد ویژه", "سفارش دهید", "خرید کنید",
            "همین حالا", "بازدید کنید", "اپلیکیشن", "نصب کنید", "اینستاگرام", "تلگرام", "کانال", "پیج ما",
            "میلیون تومان", "سرمایه گذاری", "ارز دیجیتال", "اشانتیون", "کش بک", "امتیاز بگیرید", "شارژ هدیه",
            "تور مسافرتی", "تور ", "بلیط", "دوره آموزشی", "وبینار", "کلاس", "املاک", "فروش آپارتمان", "مشاور املاک", "فروشگاه",
            "discount", "sale", "free", "offer", "promo", "deal", "click", "subscribe", "loan", "bonus", "% off", "win "
    };
    // transactional / personal messages that must never land in Spam
    private static final String[] SAFE = {
            "کد تایید", "کد ورود", "رمز", "رمز پویا", "کد یکبار", "یکبار مصرف", "مانده", "برداشت", "واریز",
            "موجودی", "حساب شما", "تراکنش", "قبض", "نوبت شما", "مرسوله", "کد رهگیری", "پیگیری", "سفارش شما",
            "verification", "verify", "otp", "password", "passcode", "your code", "balance", "transaction"
    };

    static String normalize(String s) {
        if (s == null) return "";
        String t = Util.toAsciiDigits(s).toLowerCase(Locale.ROOT)
                .replace('\u064A', '\u06CC').replace('\u0649', '\u06CC').replace('\u0643', '\u06A9')
                .replace('\u200C', ' ').replace('\u200F', ' ').replace('\u200E', ' ').replace('ـ', ' ');
        return t.replaceAll("\\s+", " ");
    }

    /** Pure text/sender check. {@code known} = sender is in contacts. */
    public static boolean looksLikeSpam(String address, String body, boolean known) {
        if (known || body == null) return false;
        String b = normalize(body);
        if (b.trim().isEmpty()) return false;
        int score = 0;
        for (String k : SAFE) if (b.contains(k)) score -= 3;
        if (Util.findCode(body) != null) score -= 3;
        if (OPT_OUT.matcher(b).find()) score += 4;
        for (String k : STRONG) if (b.contains(k)) score += 3;
        int weak = 0;
        for (String k : WEAK) if (b.contains(k)) weak++;
        score += Math.min(weak, 4);
        if (LINK.matcher(b).find()) score += 1;
        if (address != null && Util.isAdLine(address)) score += 1;
        if (b.contains("%") || b.contains("٪")) score += 1;
        return score >= 3;
    }

    /** Latest incoming SMS body per thread, plus the set of threads the user has written in. */
    public static final class Info {
        public final Map<Long, String> lastIn = new HashMap<>();
        public final Set<Long> replied = new HashSet<>();
    }

    public static Info info(Context c, Set<Long> wanted) {
        Info r = new Info();
        if (wanted.isEmpty()) return r;
        ContentResolver cr = c.getContentResolver();
        try (Cursor cur = cr.query(Telephony.Sms.Inbox.CONTENT_URI, new String[]{"thread_id", "body"}, null, null, "date DESC")) {
            if (cur != null) while (cur.moveToNext() && r.lastIn.size() < wanted.size()) {
                long tid = cur.getLong(0);
                if (wanted.contains(tid) && !r.lastIn.containsKey(tid)) r.lastIn.put(tid, cur.getString(1));
            }
        } catch (Exception ignored) { }
        try (Cursor cur = cr.query(Telephony.Sms.CONTENT_URI, new String[]{"thread_id"},
                "type IN (2,4,5,6)", null, null)) {
            if (cur != null) while (cur.moveToNext()) r.replied.add(cur.getLong(0));
        } catch (Exception ignored) { }
        return r;
    }

    public static boolean userWroteIn(Context c, long tid) {
        if (tid < 0) return false;
        try (Cursor cur = c.getContentResolver().query(Telephony.Sms.CONTENT_URI, new String[]{"_id"},
                "thread_id=? AND type IN (2,4,5,6)", new String[]{String.valueOf(tid)}, null)) {
            return cur != null && cur.getCount() > 0;
        } catch (Exception e) { return false; }
    }

    /** Applies overrides (2 = spam, 0/1 = user said not spam) and automatic detection to loaded threads. */
    public static void classify(Context c, List<Repo.Conv> threads, Map<Long, Integer> overrides) {
        boolean on = enabled(c);
        Set<Long> cand = new HashSet<>();
        for (Repo.Conv t : threads) {
            Integer ov = overrides.get(t.id);
            if (on && ov == null && !t.known && t.addrs.size() == 1) cand.add(t.id);
        }
        Info inf = info(c, cand);
        for (Repo.Conv t : threads) {
            Integer ov = overrides.get(t.id);
            if (ov != null) t.spam = ov == 2;
            else t.spam = cand.contains(t.id) && !inf.replied.contains(t.id)
                    && looksLikeSpam(t.addrs.get(0), inf.lastIn.containsKey(t.id) ? inf.lastIn.get(t.id) : t.snippet, false);
            if (t.spam) t.service = false;
        }
    }

    /** For an incoming SMS: should it be treated as spam (no alert)? */
    public static boolean incoming(Context c, long tid, String address, String body) {
        Integer ov = tid >= 0 ? AppDb.get(c).folderOverrides().get(tid) : null;
        if (ov != null) return ov == 2;
        if (!enabled(c) || Util.isKnown(c, address)) return false;
        return looksLikeSpam(address, body, false) && !userWroteIn(c, tid);
    }
}
