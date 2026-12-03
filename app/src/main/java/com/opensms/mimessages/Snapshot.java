package com.opensms.mimessages;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Small on-disk copy of the conversation list so it appears instantly on launch. */
public final class Snapshot {
    private static final int VERSION = 3;
    private Snapshot() {}

    private static File file(Context c) { return new File(c.getFilesDir(), "threads.snap"); }

    private static String s(String v) { return v == null ? "" : v; }

    public static synchronized void write(Context c, List<Repo.Conv> list) {
        File tmp = new File(c.getFilesDir(), "threads.snap.tmp");
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))) {
            o.writeInt(VERSION);
            int n = Math.min(list.size(), 400);
            o.writeInt(n);
            for (int i = 0; i < n; i++) {
                Repo.Conv t = list.get(i);
                o.writeLong(t.id); o.writeLong(t.date); o.writeLong(t.pinOrder);
                o.writeUTF(s(t.name)); 
                String snip = s(t.snippet); if (snip.length() > 200) snip = snip.substring(0, 200);
                o.writeUTF(snip); o.writeUTF(s(t.draft));
                o.writeBoolean(t.unread); o.writeBoolean(t.pinned); o.writeBoolean(t.muted);
                o.writeBoolean(t.service); o.writeBoolean(t.known); o.writeBoolean(t.hasAttachment); o.writeBoolean(t.spam);
                o.writeInt(t.unreadCount);
                o.writeInt(t.addrs.size());
                for (String a : t.addrs) o.writeUTF(s(a));
            }
        } catch (Exception e) { tmp.delete(); return; }
        tmp.renameTo(file(c));
    }

    /** Last-modified time of the snapshot file (0 if none). Cheap: safe on the main thread. */
    public static long modified(Context c) { File f = file(c); return f.exists() ? f.lastModified() : 0; }

    /**
     * Brings one conversation in the snapshot up to date with its newest message, so the list
     * shown on launch never flashes an older message. Call off the main thread.
     */
    public static synchronized void refreshThread(Context c, long tid, boolean incoming, Boolean spam) {
        if (tid < 0) return;
        try {
            List<Repo.Conv> list = read(c);
            if (list == null) return;
            Repo.Page p = Repo.loadMessages(c, tid, Long.MAX_VALUE, 8, 0, false);
            Repo.Msg newest = null;
            for (Repo.Msg m : p.msgs) if (!m.hidden && (newest == null || m.date >= newest.date)) newest = m;
            if (newest == null) return;
            String snip = newest.body == null ? "" : newest.body;
            boolean att = !newest.images.isEmpty();
            if (snip.trim().isEmpty() && att) snip = "\uD83D\uDCF7 " + c.getString(R.string.photo);
            Repo.Conv t = null;
            for (Repo.Conv x : list) if (x.id == tid) { t = x; break; }
            if (t == null) {
                t = new Repo.Conv();
                t.id = tid;
                t.addrs.addAll(Repo.recipients(c, tid));
                t.name = Util.groupName(c, t.addrs);
                boolean known = true;
                for (String a : t.addrs) if (!Util.isKnown(c, a)) { known = false; break; }
                t.known = known;
                t.service = !known && t.addrs.size() == 1 && Util.isServiceAddress(t.addrs.get(0));
                list.add(t);
            }
            t.snippet = snip;
            t.hasAttachment = att;
            if (newest.date > 0) t.date = newest.date;
            if (incoming) { t.unread = true; t.unreadCount = Math.max(0, t.unreadCount) + 1; }
            else t.draft = null;
            if (spam != null) t.spam = spam;
            java.util.Collections.sort(list, (a, b) -> Long.compare(b.date, a.date));
            write(c, list);
        } catch (Exception ignored) { }
    }

    /** Updates the read state of one conversation in the snapshot. Call off the main thread. */
    public static synchronized void setRead(Context c, long tid, boolean read) {
        try {
            List<Repo.Conv> list = read(c);
            if (list == null) return;
            for (Repo.Conv t : list) if (t.id == tid) {
                if (t.unread == !read) return;
                t.unread = !read; t.unreadCount = read ? 0 : Math.max(1, t.unreadCount);
                write(c, list);
                return;
            }
        } catch (Exception ignored) { }
    }

    public static List<Repo.Conv> read(Context c) {
        File f = file(c);
        if (!f.exists() || !Util.has(c, android.Manifest.permission.READ_SMS)) return null;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
            if (in.readInt() != VERSION) return null;
            int n = in.readInt();
            List<Repo.Conv> l = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                Repo.Conv t = new Repo.Conv();
                t.id = in.readLong(); t.date = in.readLong(); t.pinOrder = in.readLong();
                t.name = in.readUTF(); t.snippet = in.readUTF();
                String d = in.readUTF(); t.draft = d.isEmpty() ? null : d;
                t.unread = in.readBoolean(); t.pinned = in.readBoolean(); t.muted = in.readBoolean();
                t.service = in.readBoolean(); t.known = in.readBoolean(); t.hasAttachment = in.readBoolean(); t.spam = in.readBoolean();
                t.unreadCount = in.readInt();
                int a = in.readInt();
                for (int j = 0; j < a; j++) t.addrs.add(in.readUTF());
                l.add(t);
            }
            return l;
        } catch (Exception e) { return null; }
    }
}
