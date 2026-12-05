# Mi Messages Open

<div dir="rtl">

یک اپ پیامک (SMS/MMS) متن‌باز و رایگان برای اندروید با طراحی و قابلیت‌های بسیار نزدیک به اپ پیام‌های شیائومی (HyperOS / MIUI).

کاملاً رایگان، بدون تبلیغ، بدون ردیابی و بدون نیاز به اینترنت (به‌جز ارسال عکس). فقط با APIهای خود اندروید نوشته شده و هیچ کتابخانه جانبی ندارد.

## دانلود

آخرین نسخه (APK): [MiMessages-1.5.apk](apk/MiMessages-1.5.apk) — یا از بخش [Releases](https://github.com/moh3n74/Mi-Messages/releases).

### بررسی صحت فایل (SHA-256)

- هش فایل `MiMessages-1.5.apk`:
```
c530f972530ff33791efb56b830f98e6e80d93815cf0dcac22bc88053f8f4b2c
```
- اثرانگشت گواهی امضا (Signing certificate SHA-256):
```
082d6ffb6fbd0ba7b7d70d3fb0416ce82b5e0d966e523f04201002fc3902c7d1
```

بررسی در کامپیوتر: `sha256sum MiMessages-1.5.apk` (ویندوز: `certutil -hashfile MiMessages-1.5.apk SHA256`)

## نصب

1. فایل APK را روی گوشی دانلود کنید و باز کنید. اگر اندروید پرسید، اجازه «نصب از منابع ناشناس» را برای مرورگر یا فایل‌منیجر بدهید.
2. اپ را باز کنید و در صفحه خوش‌آمد، دکمه **«تنظیم به‌عنوان اپ پیامک پیش‌فرض»** را بزنید. در اندروید ۱۰ به بالا فقط اپ پیش‌فرض اجازه خواندن و ارسال پیامک دارد.
3. دسترسی‌های **مخاطبین**، **تلفن** (برای دو سیم‌کارت) و **اعلان‌ها** را بدهید.
4. برای ارسال عکس (MMS) دیتای موبایل باید روشن باشد.

برای برگشت به اپ قبلی، کافی است در تنظیمات اندروید ← برنامه‌های پیش‌فرض ← پیامک، اپ دیگری را انتخاب کنید. پیام‌ها روی گوشی می‌مانند و پاک نمی‌شوند.

## قابلیت‌ها

- طراحی HyperOS: عنوان بزرگ جمع‌شونده، دکمه شناور +، آواتارهای رنگی
- پوشه «اعلان‌ها» برای پیامک‌های خدماتی، بانکی و تبلیغاتی
- دو دکمه ارسال جدا برای سیم ۱ و سیم ۲
- پیام زمان‌دار با انتخابگر تقویم شمسی
- علاقه‌مندی‌ها (ستاره‌دار کردن پیام) و جملات آماده
- مسدودسازی بر اساس شماره و کلمه، با گزارش پیام‌های مسدودشده
- کپی کد تأیید از داخل گفتگو و اعلان، حذف خودکار کدها
- پنل + برای گالری، دوربین، مخاطب، موقعیت مکانی و موضوع
- انتخاب چندتایی با نوار پایین: سنجاق، خوانده‌شده، مسدود، حذف
- جستجو با برجسته‌سازی، سطل زباله ۳۰ روزه
- پوسته‌های رنگی (آبی شیائومی، سبز، بنفش، نارنجی، صورتی، قرمز، فیروزه‌ای، نیلی، طلایی، گرافیتی) با پیش‌نمایش زنده، حالت مشکی AMOLED، چهار اندازه فونت، حالت تاریک، رابط فارسی و راست‌چین
- رابط ساده و مدرن: گوشه‌های گردتر، کارت‌های تنظیمات، نوار نوشتن شناور، انتقال محو کوتاه
- بازشدن فوری لیست پیام‌ها

## محدودیت‌ها

- RCS (نشانگر در حال تایپ، رسید خواندن) و سرویس‌های اختصاصی اپل/شیائومی/گوگل از طریق پیامک ممکن نیست.
- ارسال ویدیو و صدا از طریق MMS پشتیبانی نمی‌شود (فقط متن و عکس).
- MMS به تنظیمات APN اپراتور بستگی دارد.

## ساخت از سورس

بخش Build در پایین (انگلیسی) را ببینید. برای امضا، کلید خودتان را بسازید و رمز آن را در متغیر محیطی `KS_PASS` قرار دهید.

## حمایت مالی

اگر این اپ به کارتان آمد، می‌توانید از توسعه آن حمایت کنید:

**Gram (شبکه TON):**

```
UQBYE02U0KF3KNbu17oltrV4LnUt6yq4H4k1UJP6W8VH3TDo
```

**Tron (TRX یا USDT روی شبکه TRC20):**

```
TYzxayq1kgNXs3v9tBUd9oHAtX2eAyFCVH
```

قبل از ارسال، شبکه را دوباره بررسی کنید.

## مجوز

MIT — آزاد برای استفاده، تغییر و انتشار.

</div>

---

## English

A free, open-source SMS/MMS app for Android that looks and works like Xiaomi Messages (HyperOS / MIUI). Free, no ads, no tracking. Pure Java, Android framework APIs only.

**Download:** [MiMessages-1.5.apk](apk/MiMessages-1.5.apk) or see [Releases](https://github.com/moh3n74/Mi-Messages/releases). On first launch, set it as the default SMS app (required by Android 10+ to send and read SMS).

**SHA-256 of `MiMessages-1.5.apk`:** `c530f972530ff33791efb56b830f98e6e80d93815cf0dcac22bc88053f8f4b2c`  
**Signing certificate SHA-256:** `082d6ffb6fbd0ba7b7d70d3fb0416ce82b5e0d966e523f04201002fc3902c7d1`

**Donate:** Gram (TON) `UQBYE02U0KF3KNbu17oltrV4LnUt6yq4H4k1UJP6W8VH3TDo` · Tron (TRX / USDT-TRC20) `TYzxayq1kgNXs3v9tBUd9oHAtX2eAyFCVH`

An open-source (MIT) SMS/MMS app for Android that closely follows the look and features of Xiaomi Messages (HyperOS / MIUI 14), within what plain SMS/MMS allows.
It is not affiliated with Xiaomi.

- Package: `com.opensms.mimessages`, so it installs next to OpenMessages (`com.opensms.messages`)
- Pure Java, Android framework APIs only (no AndroidX, no libraries). minSdk 23, targetSdk 34
- English by default with a full Persian translation (`values-fa`). Layouts are RTL-safe. Dates use the Persian (Jalali) calendar when the phone is set to Persian. Persian and Arabic digits are handled in verification codes, search and number matching.

## First run
On Android 10 and later, only the **default SMS app** can read, send and receive SMS. A sideloaded app has to be made the default:
1. Tap **Set as default** on the welcome screen and confirm.
2. Allow Contacts, Phone (for both SIMs) and Notifications. Location is only asked for if you use "Location" in the + panel.

## Features
**Conversation list**
- White/black flat design, a large "Messages" title that collapses into the toolbar when you scroll, and a search pill
- Round coloured letter avatars (or contact photos)
- Bold names and blue unread-count badges, a red "Draft:" line, a muted bell icon
- Pinned conversations on a grey background at the top
- Floating round blue **+** button to start a new message
- **Notifications folder**: business, short-code, alphanumeric and Iranian ad/service-line senders that aren't in your contacts are grouped under one "Notifications" entry, like Xiaomi's notification messages. It shows an unread total and the latest sender. Any conversation can be moved in or out of the folder (More → Move…, or Details), and the folding can be turned off in Settings.
- **Long-press for multi-select**: checkboxes, select all, and a bottom action bar with Pin, Read/Unread, Block, Delete and More (mute, move to/from Notifications, mark unread). There is no swipe, as on Xiaomi.
- ⋮ menu: Mark all as read, Select, Favorites, Timed messages, Blocked, Trash, Settings
- Opens instantly: the list is shown from an on-disk snapshot and then refreshed in the background. The phone book is read once in bulk.

**Search**: searches contact names and numbers (from the whole phone book), conversations and all message text (SMS and MMS). Matches are highlighted in blue. Tapping a message result jumps to that message.

**Conversation**
- Flat rounded bubbles: blue (or your colour) for sent, light grey for received, no tails. Corners tighten inside a run of messages.
- Centred date/time headers, and time and status ("Sending…", "Sent", "Delivered", a red "Not sent" with a (!) button to resend) under each run of bubbles
- Header shows the name and the full number. Tap it to open the contact, or add it if it's not saved. There's a call button and a ⋮ menu (Details, Contact, Favorites, Select).
- Links, phone numbers and emails can be tapped. Messages that are only emoji show large.
- Received iPhone and Google Messages reactions show as a badge on the message they refer to.

**Composer**
- **Dual SIM: two send buttons side by side ("1" and "2")**, one per SIM, as on Xiaomi. With one SIM there is one button. The last SIM used is remembered per conversation.
- SMS character/part counter (remaining/parts)
- **+ panel**: Gallery, Camera, Contact (inserted as text: name and number), Location (inserted as a Google Maps link), Common phrases, Timed message, Subject (sends as MMS)
- Long-press a send button to make a timed message from that SIM

**Timed (scheduled) messages**
- Wheel picker for day, hour and minute. Day names use the Jalali calendar in Persian.
- Shown in the chat as a dashed bubble with a clock icon. Tap it to send now, change the time, edit or delete.
- A list of all timed messages is in the ⋮ menu
- Uses exact alarms when allowed and is re-armed after a reboot

**Message long-press menu**: Copy code, Copy, Forward, Favorite/Remove from favorites, Select text, Resend (failed messages), Details (type, from/to, sent/received time, SIM, status, SMS parts), Select multiple (Copy/Forward/Favorite/Delete), Delete.

**Favorites**: star any message. The list keeps a copy of the text even if the message is deleted. Tap an item to open it in its conversation, copy it or remove it.

**Verification codes**
- Detects 4–8 digit one-time codes, with English and Persian keywords and Persian/Arabic digits
- A "Copy code" chip in the chat and a "Copy code" button on the notification
- Optional: delete the message after copying, or auto-delete code messages to Trash after 1 hour, 24 hours or 7 days

**Common phrases**: editable quick-reply templates (add, edit, reorder, delete), inserted from the + panel. Defaults are provided in English and Persian.

**Blocking** (Settings → Blocking, or ⋮ → Blocked)
- Blocked messages log: restore to inbox, copy, delete, clear all. Each message shows the reason (number, keyword or ad line).
- Block by number: the app's own list, plus Android's system block list when allowed
- Block by keyword: SMS containing a blocked word go to Blocked with no notification
- Optional: block unknown Iranian ad lines (1000…, 2000…, 3000…, 5000…, 9000…)

**Notifications**: conversation-style notifications with contact avatar, inline Reply, Mark as read and Copy code. Settings for:
- turning notifications off
- pop-up (heads-up) on or off (switches between two channels)
- hiding message text on the lock screen (only "N new messages" shows)
- sound and vibration (opens the system channel settings)
- alerts for folded notification messages

No notification is shown for muted conversations or the chat that is open.

**Settings** (Xiaomi-style list)
- Default SMS app, notifications (above)
- Delivery reports, group MMS, character counter, preferred SIM
- Fold notification messages, Common phrases
- Verification code assistant (on/off), delete code after copying, auto-delete codes
- Blocked messages, numbers and keywords, block ad lines
- **Theme** (Settings → Theme, or ⋮ → Theme): 10 colour themes (Xiaomi Blue, Green, Purple, Orange, Pink, Red, Teal, Indigo, Gold, Graphite) with a live preview; each recolours the accent, buttons, sent bubbles (text auto white/dark for contrast), badges, switches, links, selection and the notification accent. Plus an **AMOLED black** option for dark mode
- Dark mode (follow system/light/dark), font size (4 steps)
- Simple, modern look (v1.5): softer 20dp corners, settings in rounded cards, floating composer with a round send button, theme-tinted avatars, empty states with icons, short fade transitions
- Delete old messages (never/1 year/30 days), Trash

**Trash**: deleted messages and conversations (pictures included) are kept in the app's own database for 30 days, with Recover and Delete permanently.

**MMS** (kept from OpenMessages): receive (WAP push → system download → own PDU parser → system store), send picture and group MMS, view, share and save pictures, and download MMS another app left undownloaded.

## Not possible or not included
- **RCS / chat features** (typing indicators, read receipts, high-res media over data): need carrier or Google Jibe access, so they can't be done in a third-party app
- **Xiaomi cloud sync, Mi account, Xiaomi's AI "smart messages" cards** (bills, flights, express delivery) and Xiaomi's Security app spam database: these are closed Xiaomi services. Folding into Notifications here uses a local heuristic (sender format and number ranges, not in contacts).
- **Private/encrypted messages**: not implemented (not required)
- **Contact card as a .vcf MMS attachment**: sent as plain text instead
- **Video and audio MMS**: not shown or sent (pictures and text only)
- **Blocked calls log**: not included. Number blocking is passed to Android's system list, which also blocks calls.

## Known limits and risks
- Not tested on a real device or carrier from the build machine. It compiles cleanly and was code-reviewed for crashes (null checks, provider queries off the main thread, permissions, RTL).
- With Android's system block list, Android itself may drop SMS from blocked numbers before they reach the app, so those won't appear in the Blocked log. Keyword and ad-line blocks are always logged.
- MMS needs mobile data and correct carrier APN settings
- The Notifications-folder heuristic can misplace a sender. Use Move to Notifications / Move to personal messages to fix it per conversation; the choice is remembered.
- Location uses the phone's last known or a fresh network/GPS fix, which can take up to 20 seconds. It is sent as a link, not a map image.
- Exact timed-message delivery depends on Android allowing exact alarms. Otherwise it may run a few minutes late.

## Build
`./build.sh` (aapt2 + javac + d8 + zipalign + apksigner, no Gradle; uses the SDK and the aarch64 JDK in `/workspace/work/android`). Output: `build/MiMessages.apk`.
Strings for both languages are generated from one table: `python3 tools/gen_strings.py`.

**Signing key**: `release.jks`, alias `xsms`. The keystore is not included in the source zip. Keep it, because updates must be signed with the same key.
