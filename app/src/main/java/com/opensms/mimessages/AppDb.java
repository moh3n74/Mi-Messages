package com.opensms.mimessages;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** App-private data: pins, mutes, drafts, folder overrides, Trash, scheduled, favorites, blocked messages, OTP log. */
public final class AppDb extends SQLiteOpenHelper {
    private static AppDb inst;

    public static synchronized AppDb get(Context c) {
        if (inst == null) inst = new AppDb(c.getApplicationContext());
        return inst;
    }

    private AppDb(Context c) { super(c, "mimessages.db", null, 2); }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE meta(thread_id INTEGER PRIMARY KEY, pinned INTEGER DEFAULT 0, pin_order INTEGER DEFAULT 0,"
                + " muted INTEGER DEFAULT 0, draft TEXT, draft_date INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE deleted(_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT, thread_key TEXT, address TEXT,"
                + " body TEXT, date INTEGER, box INTEGER, sub_id INTEGER, files TEXT, subject TEXT, deleted_at INTEGER)");
        db.execSQL("CREATE TABLE scheduled(_id INTEGER PRIMARY KEY AUTOINCREMENT, thread_id INTEGER, recipients TEXT,"
                + " body TEXT, image TEXT, sub_id INTEGER, at INTEGER)");
        createV2(db);
    }

    private static void createV2(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS favorites(msg_key TEXT PRIMARY KEY, thread_id INTEGER, address TEXT,"
                + " body TEXT, date INTEGER, out INTEGER, added INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS blocked_msgs(_id INTEGER PRIMARY KEY AUTOINCREMENT, address TEXT, body TEXT,"
                + " date INTEGER, sub_id INTEGER, reason TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS otp(uri TEXT PRIMARY KEY, thread_id INTEGER, date INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS folder(thread_id INTEGER PRIMARY KEY, service INTEGER)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) { if (o < 2) createV2(db); }

    // ------------------------------------------------------------ meta

    public static final class Meta { public boolean pinned, muted; public long pinOrder; public String draft; public long draftDate; }

    public synchronized Map<Long, Meta> allMeta() {
        Map<Long, Meta> m = new HashMap<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT thread_id,pinned,pin_order,muted,draft,draft_date FROM meta", null)) {
            while (c.moveToNext()) {
                Meta x = new Meta();
                x.pinned = c.getInt(1) != 0; x.pinOrder = c.getLong(2); x.muted = c.getInt(3) != 0;
                x.draft = c.getString(4); x.draftDate = c.getLong(5);
                m.put(c.getLong(0), x);
            }
        } catch (Exception ignored) { }
        return m;
    }

    public synchronized Meta meta(long tid) {
        Meta x = new Meta();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT pinned,pin_order,muted,draft,draft_date FROM meta WHERE thread_id=?",
                new String[]{String.valueOf(tid)})) {
            if (c.moveToFirst()) {
                x.pinned = c.getInt(0) != 0; x.pinOrder = c.getLong(1); x.muted = c.getInt(2) != 0;
                x.draft = c.getString(3); x.draftDate = c.getLong(4);
            }
        } catch (Exception ignored) { }
        return x;
    }

    private void upsert(long tid, ContentValues v) {
        SQLiteDatabase db = getWritableDatabase();
        if (db.update("meta", v, "thread_id=?", new String[]{String.valueOf(tid)}) == 0) {
            v.put("thread_id", tid);
            db.insert("meta", null, v);
        }
    }

    public synchronized void setPinned(long tid, boolean pinned) {
        ContentValues v = new ContentValues();
        v.put("pinned", pinned ? 1 : 0);
        v.put("pin_order", System.currentTimeMillis());
        upsert(tid, v);
    }

    public synchronized void setMuted(long tid, boolean muted) {
        ContentValues v = new ContentValues();
        v.put("muted", muted ? 1 : 0);
        upsert(tid, v);
    }

    public boolean isMuted(long tid) { return meta(tid).muted; }

    public synchronized void setDraft(long tid, String draft) {
        if (tid < 0) return;
        ContentValues v = new ContentValues();
        boolean empty = draft == null || draft.trim().isEmpty();
        if (empty) v.putNull("draft"); else v.put("draft", draft);
        v.put("draft_date", empty ? 0 : System.currentTimeMillis());
        upsert(tid, v);
    }

    // ------------------------------------------------------------ recently deleted

    public static final class Deleted {
        public long id; public String kind, threadKey, address, body, files, subject;
        public long date, deletedAt; public int box, subId;
    }

    public synchronized long addDeleted(Deleted d) {
        ContentValues v = new ContentValues();
        v.put("kind", d.kind); v.put("thread_key", d.threadKey); v.put("address", d.address); v.put("body", d.body);
        v.put("date", d.date); v.put("box", d.box); v.put("sub_id", d.subId); v.put("files", d.files);
        v.put("subject", d.subject); v.put("deleted_at", System.currentTimeMillis());
        return getWritableDatabase().insert("deleted", null, v);
    }

    public synchronized List<Deleted> deleted() {
        List<Deleted> r = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT _id,kind,thread_key,address,body,date,box,sub_id,files,subject,deleted_at"
                + " FROM deleted ORDER BY date DESC", null)) {
            while (c.moveToNext()) {
                Deleted d = new Deleted();
                d.id = c.getLong(0); d.kind = c.getString(1); d.threadKey = c.getString(2); d.address = c.getString(3);
                d.body = c.getString(4); d.date = c.getLong(5); d.box = c.getInt(6); d.subId = c.getInt(7);
                d.files = c.getString(8); d.subject = c.getString(9); d.deletedAt = c.getLong(10);
                r.add(d);
            }
        } catch (Exception ignored) { }
        return r;
    }

    public synchronized void removeDeleted(long id) {
        getWritableDatabase().delete("deleted", "_id=?", new String[]{String.valueOf(id)});
    }

    // ------------------------------------------------------------ scheduled

    public static final class Scheduled {
        public long id, threadId, at; public String recipients, body, image; public int subId;
    }

    public synchronized long addScheduled(Scheduled s) {
        ContentValues v = new ContentValues();
        v.put("thread_id", s.threadId); v.put("recipients", s.recipients); v.put("body", s.body);
        v.put("image", s.image); v.put("sub_id", s.subId); v.put("at", s.at);
        return getWritableDatabase().insert("scheduled", null, v);
    }

    private List<Scheduled> querySched(String where, String[] args) {
        List<Scheduled> r = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT _id,thread_id,recipients,body,image,sub_id,at FROM scheduled"
                + (where == null ? "" : " WHERE " + where) + " ORDER BY at ASC", args)) {
            while (c.moveToNext()) {
                Scheduled s = new Scheduled();
                s.id = c.getLong(0); s.threadId = c.getLong(1); s.recipients = c.getString(2); s.body = c.getString(3);
                s.image = c.getString(4); s.subId = c.getInt(5); s.at = c.getLong(6);
                r.add(s);
            }
        } catch (Exception ignored) { }
        return r;
    }

    public synchronized List<Scheduled> scheduled(long tid) { return querySched("thread_id=?", new String[]{String.valueOf(tid)}); }
    public synchronized List<Scheduled> allScheduled() { return querySched(null, null); }

    public synchronized Scheduled scheduledById(long id) {
        List<Scheduled> l = querySched("_id=?", new String[]{String.valueOf(id)});
        return l.isEmpty() ? null : l.get(0);
    }

    public synchronized void updateScheduledAt(long id, long at) {
        ContentValues v = new ContentValues();
        v.put("at", at);
        getWritableDatabase().update("scheduled", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void removeScheduled(long id) {
        getWritableDatabase().delete("scheduled", "_id=?", new String[]{String.valueOf(id)});
    }

    // ------------------------------------------------------------ notification-folder overrides

    /** thread_id -> 1 (always Notifications folder) or 0 (always personal). Missing = automatic. */
    public synchronized Map<Long, Integer> folderOverrides() {
        Map<Long, Integer> m = new HashMap<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT thread_id,service FROM folder", null)) {
            while (c.moveToNext()) m.put(c.getLong(0), c.getInt(1));
        } catch (Exception ignored) { }
        return m;
    }

    public synchronized void setFolder(long tid, int service) {
        ContentValues v = new ContentValues();
        v.put("thread_id", tid); v.put("service", service);
        getWritableDatabase().insertWithOnConflict("folder", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ------------------------------------------------------------ favorites (starred messages)

    public static final class Fav { public String key, address, body; public long threadId, date; public boolean out; }

    public synchronized void addFavorite(Fav f) {
        ContentValues v = new ContentValues();
        v.put("msg_key", f.key); v.put("thread_id", f.threadId); v.put("address", f.address); v.put("body", f.body);
        v.put("date", f.date); v.put("out", f.out ? 1 : 0); v.put("added", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("favorites", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized void removeFavorite(String key) {
        getWritableDatabase().delete("favorites", "msg_key=?", new String[]{key});
    }

    public synchronized java.util.Set<String> favoriteKeys() {
        java.util.Set<String> s = new java.util.HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT msg_key FROM favorites", null)) {
            while (c.moveToNext()) s.add(c.getString(0));
        } catch (Exception ignored) { }
        return s;
    }

    public synchronized List<Fav> favorites() {
        List<Fav> r = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT msg_key,thread_id,address,body,date,out FROM favorites ORDER BY date DESC", null)) {
            while (c.moveToNext()) {
                Fav f = new Fav();
                f.key = c.getString(0); f.threadId = c.getLong(1); f.address = c.getString(2); f.body = c.getString(3);
                f.date = c.getLong(4); f.out = c.getInt(5) != 0;
                r.add(f);
            }
        } catch (Exception ignored) { }
        return r;
    }

    // ------------------------------------------------------------ blocked messages (number / keyword filter)

    public static final class BlockedMsg { public long id, date; public String address, body, reason; public int subId; }

    public synchronized long addBlocked(BlockedMsg b) {
        ContentValues v = new ContentValues();
        v.put("address", b.address); v.put("body", b.body); v.put("date", b.date); v.put("sub_id", b.subId); v.put("reason", b.reason);
        return getWritableDatabase().insert("blocked_msgs", null, v);
    }

    public synchronized List<BlockedMsg> blockedMsgs() {
        List<BlockedMsg> r = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT _id,address,body,date,sub_id,reason FROM blocked_msgs ORDER BY date DESC LIMIT 2000", null)) {
            while (c.moveToNext()) {
                BlockedMsg b = new BlockedMsg();
                b.id = c.getLong(0); b.address = c.getString(1); b.body = c.getString(2); b.date = c.getLong(3);
                b.subId = c.getInt(4); b.reason = c.getString(5);
                r.add(b);
            }
        } catch (Exception ignored) { }
        return r;
    }

    public synchronized void removeBlocked(long id) {
        getWritableDatabase().delete("blocked_msgs", "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void clearBlocked() { getWritableDatabase().delete("blocked_msgs", null, null); }

    // ------------------------------------------------------------ verification-code messages (auto delete)

    public synchronized void addOtp(String uri, long tid, long date) {
        ContentValues v = new ContentValues();
        v.put("uri", uri); v.put("thread_id", tid); v.put("date", date);
        getWritableDatabase().insertWithOnConflict("otp", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** {uri, thread_id} of code messages received before {@code before}. */
    public synchronized List<String[]> otpBefore(long before) {
        List<String[]> r = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT uri,thread_id FROM otp WHERE date<?", new String[]{String.valueOf(before)})) {
            while (c.moveToNext()) r.add(new String[]{c.getString(0), String.valueOf(c.getLong(1))});
        } catch (Exception ignored) { }
        return r;
    }

    public synchronized void removeOtp(String uri) { getWritableDatabase().delete("otp", "uri=?", new String[]{uri}); }
}
