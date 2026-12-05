package com.opensms.mimessages;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.text.Editable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Conversation list in the style of Xiaomi Messages (HyperOS / MIUI 14). */
public class MainActivity extends Activity {
    static final int REQ_DEFAULT = 2, REQ_PERMS = 3;
    private static boolean welcomeShown;

    /** Pseudo item: the folded "Notifications" entry. */
    private static final Object FOLDER = new Object();
    /** Pseudo item: the "Spam" entry at the end of the list. */
    private static final Object SPAM = new Object();

    private final List<Repo.Conv> all = new ArrayList<>();
    private final List<Object> items = new ArrayList<>();
    private List<Repo.Hit> hits = new ArrayList<>();
    private List<String[]> contactHits = new ArrayList<>();
    private boolean folderMode, spamMode, searchMode, selectMode;
    private final Set<Long> selected = new HashSet<>();

    private ListView list;
    private LinearLayout header, searchRow, selectBar, toolbar;
    private TextView smallTitle, bigTitle, empty, banner, selTitle;
    private ImageView backBtn, menuBtn, selAll, fab;
    private View fakeSearch;
    private EditText search;
    private Adapter adapter;
    private int loadGen, searchGen;
    private boolean loadedOnce;
    private String styleSig;

    private String styleSig() {
        return Ui.styleSig(this);
    }
    private final Runnable loadRunnable = this::load;
    private final Runnable searchRunnable = this::runSearch;
    private final ContentObserver observer = new ContentObserver(Util.MAIN) {
        @Override public void onChange(boolean self) {
            Util.MAIN.removeCallbacks(loadRunnable);
            Util.MAIN.postDelayed(loadRunnable, 350);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!getIntent().getBooleanExtra("from_welcome", false) && !welcomeShown
                && (!Util.isDefault(this) || !Util.prefs(this).getBoolean("welcome_done", false))) {
            welcomeShown = true;
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        welcomeShown = true;
        Ui.applyTheme(this);
        styleSig = styleSig();
        Ui.systemBars(this, Ui.bg(this));
        Notifier.ensureChannels(this);
        buildUi();
        final Context app = getApplicationContext();
        Util.BG.execute(() -> Repo.maintenance(app, false));
        // Show the last known list instantly from the on-disk snapshot, then refresh in the background.
        List<Repo.Conv> snap = Snapshot.read(this);
        snapMod = Snapshot.modified(this);
        if (snap != null && all.isEmpty()) {
            all.addAll(snap);
            loadedOnce = true;
            rebuild();
        }
    }

    // ------------------------------------------------------------------ UI

    private ImageView iconButton(int type, int color) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Icon(this, type, color, 24));
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 22)));
        return iv;
    }

    private void buildUi() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.bg(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        // ---- toolbar: back (folder), small collapsing title, menu
        toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        backBtn = iconButton(Icon.BACK, Ui.label(this));
        if (Ui.rtl(this)) backBtn.setScaleX(-1);
        backBtn.setOnClickListener(v -> onBackPressed());
        toolbar.addView(backBtn, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        smallTitle = Ui.text(this, 18, Ui.label(this), true);
        smallTitle.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        smallTitle.setAlpha(0f);
        Ui.ellipsize(smallTitle, 1);
        smallTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        toolbar.addView(smallTitle, new LinearLayout.LayoutParams(0, -2, 1));
        selAll = iconButton(Icon.CHECK, Ui.label(this));
        selAll.setOnClickListener(v -> selectAll());
        toolbar.addView(selAll, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        menuBtn = iconButton(Icon.MORE_V, Ui.label(this));
        menuBtn.setOnClickListener(v -> showMainMenu());
        toolbar.addView(menuBtn, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 52)));

        // ---- search row (search mode only)
        searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(Ui.round(Ui.fill(this), Ui.dp(this, 22)));
        pill.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        ImageView si = new ImageView(this);
        si.setImageDrawable(new Icon(this, Icon.SEARCH, Ui.secondary(this), 18));
        pill.addView(si, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        search = new EditText(this);
        search.setHint(R.string.search_hint);
        search.setHintTextColor(Ui.secondary(this));
        search.setTextColor(Ui.label(this));
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setHighlightColor(Ui.highlight(this));
        search.setBackground(null);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
        pill.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView clear = new ImageView(this);
        clear.setImageDrawable(new Icon(this, Icon.CLOSE, Ui.secondary(this), 16));
        clear.setScaleType(ImageView.ScaleType.CENTER);
        clear.setOnClickListener(v -> search.setText(""));
        pill.addView(clear, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
        searchRow.addView(pill, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1));
        TextView cancel = Ui.link(this, getString(R.string.cancel));
        cancel.setOnClickListener(v -> setSearchMode(false));
        searchRow.addView(cancel);
        searchRow.setVisibility(View.GONE);
        root.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            public void afterTextChanged(Editable e) {
                Util.MAIN.removeCallbacks(searchRunnable);
                if (e.toString().trim().isEmpty()) { hits = new ArrayList<>(); contactHits = new ArrayList<>(); rebuild(); }
                else Util.MAIN.postDelayed(searchRunnable, 220);
            }
        });

        // ---- list with a header (large title + search pill) that scrolls away; the toolbar title fades in
        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.dp(this, 96));
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        bigTitle = Ui.heavy(this, 34, Ui.label(this));
        bigTitle.setPadding(Ui.dp(this, 24), Ui.dp(this, 4), Ui.dp(this, 24), Ui.dp(this, 14));
        bigTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        header.addView(bigTitle, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout fs = new LinearLayout(this);
        fs.setGravity(Gravity.CENTER_VERTICAL);
        fs.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        fs.setBackground(Ui.pressable(this, Ui.fill(this), Ui.dp(this, 22)));
        ImageView fsi = new ImageView(this);
        fsi.setImageDrawable(new Icon(this, Icon.SEARCH, Ui.secondary(this), 18));
        fs.addView(fsi, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        TextView fst = Ui.text(this, 16, Ui.secondary(this), false);
        fst.setText(R.string.search_hint);
        fst.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        fs.addView(fst, new LinearLayout.LayoutParams(0, -2, 1));
        fs.setOnClickListener(v -> setSearchMode(true));
        fakeSearch = fs;
        LinearLayout.LayoutParams fsl = new LinearLayout.LayoutParams(-1, Ui.dp(this, 44));
        fsl.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12));
        header.addView(fs, fsl);
        banner = Ui.text(this, 14, Ui.onAccent(this), true);
        banner.setText(R.string.default_banner);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        banner.setBackground(Ui.pressable(this, Ui.blue(this), Ui.dp(this, 20)));
        banner.setOnClickListener(v -> Util.requestDefault(this, REQ_DEFAULT));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 10));
        header.addView(banner, blp);
        list.addHeaderView(header, null, false);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {
                if (s == SCROLL_STATE_TOUCH_SCROLL && searchMode) hideKeyboard();
            }
            public void onScroll(AbsListView v, int first, int visible, int total) { updateCollapse(); }
        });
        FrameLayout listWrap = new FrameLayout(this);
        listWrap.addView(list, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.text(this, 15, Ui.secondary(this), false);
        Ui.emptyState(empty, Icon.BUBBLE);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        listWrap.addView(empty, elp);
        root.addView(listWrap, new LinearLayout.LayoutParams(-1, 0, 1));

        // ---- bottom action bar (multi-select)
        selectBar = new LinearLayout(this);
        selectBar.setGravity(Gravity.CENTER);
        selectBar.setBackgroundColor(Ui.bottomBar(this));
        selectBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        selectBar.setVisibility(View.GONE);
        root.addView(selectBar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 64)));

        // ---- floating compose button
        fab = new ImageView(this);
        fab.setImageDrawable(new Icon(this, Icon.PLUS, Ui.onAccent(this), 26));
        fab.setScaleType(ImageView.ScaleType.CENTER);
        fab.setBackground(Ui.pressable(this, Ui.blue(this), Ui.dp(this, 30)));
        fab.setElevation(Ui.dp(this, 3));
        fab.setContentDescription(getString(R.string.new_message));
        fab.setOnClickListener(v -> startActivity(new Intent(this, ChatActivity.class)));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 60), Gravity.BOTTOM | Gravity.END);
        flp.setMargins(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 32));
        frame.addView(fab, flp);
        setContentView(frame);
        updateChrome();
    }

    private void updateCollapse() {
        float f;
        if (list.getFirstVisiblePosition() > 0) f = 1f;
        else {
            View ch = list.getChildAt(0);
            int h = Math.max(1, bigTitle.getHeight());
            f = ch == null ? 0f : Math.min(1f, Math.max(0f, -ch.getTop() / (float) h));
        }
        smallTitle.setAlpha(selectMode ? 1f : f);
    }

    private void updateChrome() {
        String title = getString(spamMode ? R.string.spam : folderMode ? R.string.notifications_folder : R.string.messages);
        bigTitle.setText(title);
        toolbar.setVisibility(searchMode ? View.GONE : View.VISIBLE);
        searchRow.setVisibility(searchMode ? View.VISIBLE : View.GONE);
        bigTitle.setVisibility(searchMode ? View.GONE : View.VISIBLE);
        fakeSearch.setVisibility(searchMode || folderMode || spamMode ? View.GONE : View.VISIBLE);
        banner.setVisibility(Util.isDefault(this) || searchMode ? View.GONE : View.VISIBLE);
        backBtn.setVisibility(folderMode || spamMode || selectMode ? View.VISIBLE : View.GONE);
        backBtn.setImageDrawable(new Icon(this, selectMode ? Icon.CLOSE : Icon.BACK, Ui.label(this), 24));
        selAll.setVisibility(selectMode ? View.VISIBLE : View.GONE);
        menuBtn.setVisibility(selectMode ? View.GONE : View.VISIBLE);
        smallTitle.setText(selectMode ? getString(R.string.selected_n, selected.size()) : title);
        selectBar.setVisibility(selectMode ? View.VISIBLE : View.GONE);
        fab.setVisibility(selectMode || searchMode ? View.GONE : View.VISIBLE);
        if (selectMode) buildSelectBar();
        updateCollapse();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private void setSearchMode(boolean on) {
        if (on && selectMode) setSelectMode(false);
        searchMode = on;
        if (on) {
            search.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(search, 0);
        } else {
            search.setText("");
            search.clearFocus();
            hideKeyboard();
        }
        updateChrome();
        rebuild();
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        if (list == null) return;
        if (styleSig != null && !styleSig.equals(styleSig())) { recreate(); return; }
        updateChrome();
        try {
            getContentResolver().registerContentObserver(Uri.parse("content://mms-sms/"), true, observer);
            getContentResolver().registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer);
            getContentResolver().registerContentObserver(Telephony.Mms.CONTENT_URI, true, observer);
        } catch (Exception ignored) { }
        if (Util.isDefault(this) && !Util.prefs(this).getBoolean("perms_asked", false)) askPermissions();
        // A message arrived (or was sent/read) while we were away: show the patched snapshot at once,
        // so the row never flashes the previous message before the full reload lands.
        long mod = Snapshot.modified(this);
        if (mod != snapMod && !searchMode && !selectMode) {
            List<Repo.Conv> snap = Snapshot.read(this);
            snapMod = mod;
            if (snap != null) { all.clear(); all.addAll(snap); loadedOnce = true; rebuild(); }
        }
        load();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { getContentResolver().unregisterContentObserver(observer); } catch (Exception ignored) { }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getBooleanExtra("open_folder", false)) { folderMode = true; updateChrome(); rebuild(); }
    }

    private void askPermissions() {
        Util.prefs(this).edit().putBoolean("perms_asked", true).apply();
        List<String> need = new ArrayList<>();
        for (String s : new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE})
            if (!Util.has(this, s)) need.add(s);
        if (Build.VERSION.SDK_INT >= 33 && !Util.has(this, Manifest.permission.POST_NOTIFICATIONS))
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERMS);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) { Util.clearCache(); load(); }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_DEFAULT) {
            updateChrome();
            if (Util.isDefault(this)) askPermissions();
            load();
        }
    }

    @Override
    public void onBackPressed() {
        if (selectMode) { setSelectMode(false); return; }
        if (searchMode) { setSearchMode(false); return; }
        if (folderMode || spamMode) { folderMode = false; spamMode = false; updateChrome(); rebuild(); list.setSelection(0); return; }
        super.onBackPressed();
    }

    // ------------------------------------------------------------------ data

    private long snapMod;

    private void load() {
        if (!Util.has(this, Manifest.permission.READ_SMS)) {
            all.clear(); loadedOnce = true; rebuild(); return;
        }
        final int gen = ++loadGen;
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            List<Repo.Conv> res = Repo.loadThreads(app);
            Map<Long, AppDb.Meta> meta = AppDb.get(app).allMeta();
            Map<Long, Integer> folders = AppDb.get(app).folderOverrides();
            Map<Long, Integer> unread = Repo.unreadCounts(app);
            for (Repo.Conv t : res) {
                t.name = Util.groupName(app, t.addrs);
                AppDb.Meta m = meta.get(t.id);
                if (m != null) {
                    t.pinned = m.pinned; t.pinOrder = m.pinOrder; t.muted = m.muted;
                    if (m.draft != null && !m.draft.trim().isEmpty()) { t.draft = m.draft; t.date = Math.max(t.date, m.draftDate); }
                }
                boolean known = true;
                for (String a : t.addrs) if (!Util.isKnown(app, a)) { known = false; break; }
                t.known = known;
                Integer ov = folders.get(t.id);
                t.service = ov != null ? ov == 1 : (!known && t.addrs.size() == 1 && Util.isServiceAddress(t.addrs.get(0)));
                Integer u = unread.get(t.id);
                t.unreadCount = u == null ? (t.unread ? 1 : 0) : u;
                t.unread = t.unreadCount > 0;
            }
            Spam.classify(app, res, folders);
            Collections.sort(res, (a, b2) -> Long.compare(b2.date, a.date));
            Snapshot.write(app, res);
            final long mod = Snapshot.modified(app);
            Util.MAIN.post(() -> {
                if (gen != loadGen || isFinishing()) return;
                snapMod = mod;
                all.clear();
                all.addAll(res);
                loadedOnce = true;
                rebuild();
            });
        });
    }

    private void runSearch() {
        final String q = search.getText().toString().trim();
        if (q.isEmpty()) return;
        final int gen = ++searchGen;
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            List<Repo.Hit> res = Repo.search(app, q);
            List<String[]> ch = Util.searchContacts(app, q, 30);
            Util.MAIN.post(() -> {
                if (gen != searchGen || isFinishing()) return;
                hits = res;
                contactHits = ch;
                rebuild();
            });
        });
    }

    private boolean folding() { return Util.foldService(this); }

    private void rebuild() {
        items.clear();
        String q = searchMode ? search.getText().toString().trim() : "";
        if (searchMode) {
            if (!q.isEmpty()) {
                String ql = Util.toAsciiDigits(q).toLowerCase(Locale.getDefault());
                List<Repo.Conv> convs = new ArrayList<>();
                Set<String> convAddrs = new HashSet<>();
                for (Repo.Conv t : all) {
                    String hay = (t.name + " " + Util.joinAddrs(t.addrs)).toLowerCase(Locale.getDefault());
                    if (hay.contains(ql) || Util.toAsciiDigits(hay).contains(ql)) {
                        convs.add(t);
                        if (t.addrs.size() == 1) convAddrs.add(Util.norm(t.addrs.get(0)));
                    }
                }
                List<String[]> cs = new ArrayList<>();
                for (String[] c : contactHits) if (!convAddrs.contains(Util.norm(c[1]))) cs.add(c);
                if (!convs.isEmpty()) { items.add(getString(R.string.conversations)); items.addAll(convs); }
                if (!cs.isEmpty()) { items.add(getString(R.string.contacts)); items.addAll(cs); }
                Set<Long> ids = new HashSet<>();
                for (Repo.Conv t : all) ids.add(t.id);
                List<Repo.Hit> hs = new ArrayList<>();
                for (Repo.Hit h : hits) if (ids.contains(h.threadId)) hs.add(h);
                if (!hs.isEmpty()) { items.add(getString(R.string.search_messages_n, hs.size())); items.addAll(hs); }
            }
            empty.setText(q.isEmpty() ? "" : getString(R.string.no_results));
        } else {
            boolean fold = folding();
            List<Repo.Conv> pinned = new ArrayList<>(), rest = new ArrayList<>();
            Repo.Conv latestService = null;
            boolean anySpam = false;
            for (Repo.Conv t : all) {
                if (spamMode) { if (t.spam) rest.add(t); continue; }
                if (t.spam) { anySpam = true; continue; }
                if (folderMode) { if (t.service) rest.add(t); continue; }
                if (fold && t.service && !t.pinned) {
                    if (latestService == null || t.date > latestService.date) latestService = t;
                    continue;
                }
                if (t.pinned) pinned.add(t); else rest.add(t);
            }
            Collections.sort(pinned, (a, b) -> Long.compare(b.pinOrder, a.pinOrder));
            items.addAll(pinned);
            if (latestService != null && !selectMode) {
                // The folder sits in date order among the conversations, like Xiaomi.
                int idx = 0;
                while (idx < rest.size() && rest.get(idx).date > latestService.date) idx++;
                rest.add(idx, null);
            }
            for (Repo.Conv t : rest) items.add(t == null ? FOLDER : t);
            if (anySpam && !folderMode && !spamMode && !selectMode) items.add(SPAM);
            empty.setText(spamMode ? R.string.no_spam : R.string.no_messages);
        }
        empty.setVisibility(loadedOnce && items.isEmpty() && !(searchMode && q.isEmpty()) ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
        if (selectMode) { smallTitle.setText(getString(R.string.selected_n, selected.size())); buildSelectBar(); }
    }

    private Repo.Conv folderSummary(int[] unreadOut, boolean spam) {
        Repo.Conv latest = null;
        int unread = 0;
        for (Repo.Conv t : all) if (spam ? t.spam : (t.service && !t.spam && !t.pinned)) {
            unread += t.unreadCount;
            if (latest == null || t.date > latest.date) latest = t;
        }
        unreadOut[0] = unread;
        return latest;
    }

    // ------------------------------------------------------------------ actions

    private void open(Repo.Conv t) {
        Intent i = new Intent(this, ChatActivity.class);
        i.putExtra("thread_id", t.id);
        i.putExtra("address", Util.joinAddrs(t.addrs));
        startActivity(i);
    }

    private void showMainMenu() {
        Sheet s = new Sheet(this, null);
        s.item(getString(R.string.mark_all_read), Icon.READ, false, this::markAllRead);
        s.item(getString(R.string.select), Icon.CHECK, false, () -> setSelectMode(true));
        s.item(getString(R.string.favorites), Icon.STAR, false, () -> startActivity(new Intent(this, FavoritesActivity.class)));
        s.item(getString(R.string.scheduled_messages), Icon.CLOCK, false, () -> startActivity(new Intent(this, ScheduledListActivity.class)));
        s.item(getString(R.string.spam), Icon.BLOCK, false, () -> { folderMode = false; spamMode = true; updateChrome(); rebuild(); list.setSelection(0); });
        s.item(getString(R.string.blocked_messages), Icon.SHIELD, false, () -> startActivity(new Intent(this, BlockedActivity.class)));
        s.item(getString(R.string.trash), Icon.TRASH, false, () -> startActivity(new Intent(this, RecentlyDeletedActivity.class)));
        s.item(getString(R.string.theme), Icon.PALETTE, false, () -> startActivity(new Intent(this, ThemeActivity.class)));
        s.item(getString(R.string.settings), Icon.GEAR, false, () -> startActivity(new Intent(this, SettingsActivity.class)));
        s.show();
    }

    private boolean requireDefault() {
        if (Util.isDefault(this)) return true;
        Sheet.confirm(this, getString(R.string.not_default_title), getString(R.string.not_default_msg),
                getString(R.string.set_default), false, () -> Util.requestDefault(this, REQ_DEFAULT));
        return false;
    }

    private void markAllRead() {
        if (!requireDefault()) return;
        final List<Long> ids = new ArrayList<>();
        for (Repo.Conv t : all) if (t.unread && (spamMode ? t.spam : !t.spam && (!folderMode || t.service))) { ids.add(t.id); t.unread = false; t.unreadCount = 0; }
        rebuild();
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            for (Long id : ids) { Repo.markRead(app, id); Notifier.cancel(app, id); }
            Util.MAIN.post(this::load);
        });
    }

    // ---- multi-select

    private void setSelectMode(boolean on) {
        selectMode = on;
        if (!on) selected.clear();
        updateChrome();
        rebuild();
    }

    private void toggle(Repo.Conv t) {
        if (!selected.remove(t.id)) selected.add(t.id);
        if (selected.isEmpty()) { setSelectMode(false); return; }
        rebuild();
    }

    private void selectAll() {
        boolean allSel = true;
        for (Object o : items) if (o instanceof Repo.Conv && !selected.contains(((Repo.Conv) o).id)) allSel = false;
        selected.clear();
        if (!allSel) for (Object o : items) if (o instanceof Repo.Conv) selected.add(((Repo.Conv) o).id);
        if (selected.isEmpty()) { setSelectMode(false); return; }
        rebuild();
    }

    private List<Repo.Conv> selectedConvs() {
        List<Repo.Conv> l = new ArrayList<>();
        for (Repo.Conv t : all) if (selected.contains(t.id)) l.add(t);
        return l;
    }

    private void buildSelectBar() {
        selectBar.removeAllViews();
        final List<Repo.Conv> sel = selectedConvs();
        boolean allPinned = !sel.isEmpty(), anyUnread = false;
        for (Repo.Conv t : sel) { allPinned &= t.pinned; anyUnread |= t.unread; }
        final boolean unpin = allPinned, read = anyUnread || sel.isEmpty();
        boolean enabled = !sel.isEmpty();
        barItem(Icon.PIN, getString(unpin ? R.string.unpin : R.string.pin), enabled, () -> setPinned(sel, !unpin));
        barItem(Icon.READ, getString(read ? R.string.read_short : R.string.unread_short), enabled, () -> setRead(sel, read));
        barItem(Icon.BLOCK, getString(R.string.block), enabled, () -> confirmBlock(sel));
        barItem(Icon.TRASH, getString(R.string.delete), enabled, () -> confirmDelete(sel));
        barItem(Icon.MORE_V, getString(R.string.more), enabled, () -> moreMenu(sel));
    }

    private void barItem(int icon, String label, boolean enabled, Runnable r) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 12)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Icon(this, icon, Ui.label(this), 22));
        b.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        TextView t = Ui.text(this, 11, Ui.label(this), false);
        t.setText(label);
        t.setPadding(0, Ui.dp(this, 3), 0, 0);
        Ui.ellipsize(t, 1);
        b.addView(t);
        b.setAlpha(enabled ? 1f : 0.35f);
        b.setEnabled(enabled);
        b.setOnClickListener(v -> r.run());
        selectBar.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void moreMenu(final List<Repo.Conv> sel) {
        if (sel.isEmpty()) return;
        boolean allMuted = true, allService = true;
        for (Repo.Conv t : sel) { allMuted &= t.muted; allService &= t.service; }
        final boolean unmute = allMuted, toPersonal = allService;
        Sheet s = new Sheet(this, getString(R.string.selected_n, sel.size()));
        s.item(getString(unmute ? R.string.show_alerts : R.string.hide_alerts), Icon.BELL_SLASH, false, () -> setMuted(sel, !unmute));
        if (spamMode) {
            s.item(getString(R.string.not_spam), Icon.CHECK, false, () -> setFolder(sel, 0));
        } else {
            s.item(getString(toPersonal ? R.string.move_to_personal : R.string.move_to_notifications), Icon.BELL, false,
                    () -> setFolder(sel, toPersonal ? 0 : 1));
            s.item(getString(R.string.report_spam), Icon.BLOCK, false, () -> setFolder(sel, 2));
        }
        s.item(getString(R.string.mark_unread), Icon.BUBBLE, false, () -> setRead(sel, false));
        s.show();
    }

    private void setPinned(List<Repo.Conv> sel, boolean on) {
        final List<Long> ids = new ArrayList<>();
        for (Repo.Conv t : sel) ids.add(t.id);
        final Context app = getApplicationContext();
        setSelectMode(false);
        Util.IO.execute(() -> { for (Long id : ids) AppDb.get(app).setPinned(id, on); Util.MAIN.post(this::load); });
    }

    private void setMuted(List<Repo.Conv> sel, boolean on) {
        final List<Long> ids = new ArrayList<>();
        for (Repo.Conv t : sel) ids.add(t.id);
        final Context app = getApplicationContext();
        setSelectMode(false);
        Util.IO.execute(() -> {
            for (Long id : ids) { AppDb.get(app).setMuted(id, on); if (on) Notifier.cancel(app, id); }
            Util.MAIN.post(this::load);
        });
    }

    private void setFolder(List<Repo.Conv> sel, int service) {
        final List<Long> ids = new ArrayList<>();
        for (Repo.Conv t : sel) { ids.add(t.id); t.service = service == 1; t.spam = service == 2; }
        final Context app = getApplicationContext();
        setSelectMode(false);
        Toast.makeText(this, service == 2 ? R.string.moved_to_spam : service == 1 ? R.string.moved_to_notifications : R.string.moved_to_messages, Toast.LENGTH_SHORT).show();
        if (service == 2) for (Long id : ids) Notifier.cancel(app, id);
        Util.IO.execute(() -> { for (Long id : ids) AppDb.get(app).setFolder(id, service); Util.MAIN.post(this::load); });
    }

    private void setRead(List<Repo.Conv> sel, boolean read) {
        if (!requireDefault()) return;
        final List<Long> ids = new ArrayList<>();
        for (Repo.Conv t : sel) { ids.add(t.id); t.unread = !read; t.unreadCount = read ? 0 : Math.max(1, t.unreadCount); }
        setSelectMode(false);
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            for (Long id : ids) { if (read) { Repo.markRead(app, id); Notifier.cancel(app, id); } else Repo.markUnread(app, id); }
            Util.MAIN.post(this::load);
        });
    }

    private void confirmBlock(final List<Repo.Conv> sel) {
        if (sel.isEmpty()) return;
        final List<String> addrs = new ArrayList<>();
        for (Repo.Conv t : sel) addrs.addAll(t.addrs);
        String who = sel.size() == 1 ? sel.get(0).name : getString(R.string.people_n, addrs.size());
        Sheet.confirm(this, getString(R.string.block_q, who), getString(R.string.block_msg), getString(R.string.block), true, () -> {
            final Context app = getApplicationContext();
            setSelectMode(false);
            Util.IO.execute(() -> {
                for (String a : addrs) Util.block(app, a);
                Util.MAIN.post(() -> Toast.makeText(this, R.string.blocked_done, Toast.LENGTH_SHORT).show());
            });
        });
    }

    private void confirmDelete(final List<Repo.Conv> convs) {
        if (convs.isEmpty()) return;
        if (!requireDefault()) return;
        Sheet.confirm(this, getResources().getQuantityString(R.plurals.delete_convs_q, convs.size(), convs.size()),
                getString(R.string.delete_conv_msg), getString(R.string.delete), true, () -> {
                    final Context app = getApplicationContext();
                    Set<Long> ids = new HashSet<>();
                    for (Repo.Conv t : convs) ids.add(t.id);
                    for (int i = all.size() - 1; i >= 0; i--) if (ids.contains(all.get(i).id)) all.remove(i);
                    setSelectMode(false);
                    Util.IO.execute(() -> {
                        for (Repo.Conv t : convs) { Repo.softDeleteThread(app, t.id); Notifier.cancel(app, t.id); }
                        Util.MAIN.post(this::load);
                    });
                });
    }

    // ------------------------------------------------------------------ adapter

    private CharSequence highlight(String text, String q) {
        if (text == null) return "";
        String one = text.replace('\n', ' ');
        if (q.isEmpty()) return one;
        String lower = Util.toAsciiDigits(one).toLowerCase(Locale.getDefault());
        String ql = Util.toAsciiDigits(q).toLowerCase(Locale.getDefault());
        int i = lower.indexOf(ql);
        if (i > 30) { one = "\u2026" + one.substring(i - 16); lower = Util.toAsciiDigits(one).toLowerCase(Locale.getDefault()); i = lower.indexOf(ql); }
        SpannableString s = new SpannableString(one);
        if (i >= 0 && i + ql.length() <= one.length()) {
            s.setSpan(new ForegroundColorSpan(Ui.blue(this)), i, i + ql.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), i, i + ql.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }

    private String query() { return searchMode ? search.getText().toString().trim() : ""; }

    class Adapter extends BaseAdapter {
        public int getCount() { return items.size(); }
        public Object getItem(int i) { return items.get(i); }
        public long getItemId(int i) { return i; }
        public int getViewTypeCount() { return 4; }
        public int getItemViewType(int i) {
            Object o = items.get(i);
            if (o instanceof Repo.Conv || o == FOLDER || o == SPAM) return 0;
            if (o instanceof String) return 1;
            if (o instanceof Repo.Hit) return 2;
            return 3;
        }
        public boolean areAllItemsEnabled() { return false; }
        public boolean isEnabled(int i) { return false; }

        public View getView(int pos, View convert, ViewGroup parent) {
            Object o = items.get(pos);
            if (o instanceof Repo.Conv || o == FOLDER || o == SPAM) {
                ConvRow r = convert instanceof ConvRow ? (ConvRow) convert : new ConvRow();
                if (o == FOLDER) r.bindFolder(false); else if (o == SPAM) r.bindFolder(true); else r.bind((Repo.Conv) o);
                return r;
            }
            if (o instanceof String) {
                TextView t = convert instanceof TextView ? (TextView) convert : Ui.text(MainActivity.this, 13, Ui.secondary(MainActivity.this), false);
                t.setPadding(Ui.dp(MainActivity.this, 24), Ui.dp(MainActivity.this, 14), Ui.dp(MainActivity.this, 24), Ui.dp(MainActivity.this, 4));
                t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                t.setText((String) o);
                return t;
            }
            if (o instanceof Repo.Hit) {
                HitRow h = convert instanceof HitRow ? (HitRow) convert : new HitRow();
                h.bind((Repo.Hit) o);
                return h;
            }
            ContactRow c = convert instanceof ContactRow ? (ContactRow) convert : new ContactRow();
            c.bind((String[]) o);
            return c;
        }
    }

    class ConvRow extends LinearLayout {
        final AvatarView avatar;
        final FrameLayout avatarWrap;
        final ImageView folderIcon, muteIcon, check, pinIcon;
        final TextView name, date, snippet, badge;
        Repo.Conv conv;
        boolean isFolder, isSpamFolder;

        ConvRow() {
            super(MainActivity.this);
            Context c = getContext();
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.dp(c, 20), Ui.dp(c, 14), Ui.dp(c, 20), Ui.dp(c, 14));
            avatarWrap = new FrameLayout(c);
            avatar = new AvatarView(c);
            avatarWrap.addView(avatar, new FrameLayout.LayoutParams(-1, -1));
            folderIcon = new ImageView(c);
            folderIcon.setImageDrawable(new Icon(c, Icon.BELL, Ui.avatarFg(c), 22));
            folderIcon.setScaleType(ImageView.ScaleType.CENTER);
            folderIcon.setBackground(Ui.circle(Ui.avatarBg(c)));
            avatarWrap.addView(folderIcon, new FrameLayout.LayoutParams(-1, -1));
            int as = Ui.dp(c, 50);
            LayoutParams alp = new LayoutParams(as, as);
            alp.setMarginEnd(Ui.dp(c, 16));
            addView(avatarWrap, alp);

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            LinearLayout l1 = new LinearLayout(c);
            l1.setGravity(Gravity.CENTER_VERTICAL);
            name = Ui.text(c, 16 * Ui.fontScale(c), Ui.label(c), true);
            Ui.ellipsize(name, 1);
            name.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            l1.addView(name, new LayoutParams(0, -2, 1));
            muteIcon = new ImageView(c);
            muteIcon.setImageDrawable(new Icon(c, Icon.BELL_SLASH, Ui.secondary(c), 14));
            LayoutParams mlp = new LayoutParams(Ui.dp(c, 16), Ui.dp(c, 16));
            mlp.setMarginStart(Ui.dp(c, 4));
            l1.addView(muteIcon, mlp);
            date = Ui.text(c, 12, Ui.secondary(c), false);
            date.setMaxLines(1);
            LayoutParams dlp = new LayoutParams(-2, -2);
            dlp.setMarginStart(Ui.dp(c, 8));
            l1.addView(date, dlp);
            col.addView(l1, new LayoutParams(-1, -2));
            LinearLayout l2 = new LinearLayout(c);
            l2.setGravity(Gravity.CENTER_VERTICAL);
            snippet = Ui.text(c, 14 * Ui.fontScale(c), Ui.secondary(c), false);
            Ui.ellipsize(snippet, 2);
            snippet.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            snippet.setPadding(0, Ui.dp(c, 4), 0, 0);
            snippet.setLineSpacing(0, 1.05f);
            l2.addView(snippet, new LayoutParams(0, -2, 1));
            pinIcon = new ImageView(c);
            pinIcon.setImageDrawable(new Icon(c, Icon.PIN, Ui.secondary(c), 14));
            LayoutParams plp = new LayoutParams(Ui.dp(c, 16), Ui.dp(c, 16));
            plp.setMarginStart(Ui.dp(c, 6));
            l2.addView(pinIcon, plp);
            badge = Ui.text(c, 11, Ui.onAccent(c), true);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(Ui.dp(c, 20));
            badge.setPadding(Ui.dp(c, 6), Ui.dp(c, 1), Ui.dp(c, 6), Ui.dp(c, 1));
            badge.setBackground(Ui.round(Ui.blue(c), Ui.dp(c, 10)));
            LayoutParams blp = new LayoutParams(-2, Ui.dp(c, 20));
            blp.setMarginStart(Ui.dp(c, 8));
            l2.addView(badge, blp);
            col.addView(l2, new LayoutParams(-1, -2));
            addView(col, new LayoutParams(0, -2, 1));

            check = new ImageView(c);
            check.setScaleType(ImageView.ScaleType.CENTER);
            LayoutParams ckl = new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24));
            ckl.setMarginStart(Ui.dp(c, 14));
            addView(check, ckl);

            setOnClickListener(v -> {
                if (isFolder) {
                    if (selectMode) return;
                    if (isSpamFolder) { spamMode = true; folderMode = false; } else folderMode = true;
                    updateChrome(); rebuild(); list.setSelection(0);
                    return;
                }
                if (conv == null) return;
                if (selectMode) toggle(conv); else open(conv);
            });
            setOnLongClickListener(v -> {
                if (isFolder || conv == null || searchMode) return false;
                if (!selectMode) { selected.clear(); selected.add(conv.id); setSelectMode(true); }
                else toggle(conv);
                return true;
            });
        }

        private void decorate(boolean pinnedBg) {
            Context c = getContext();
            setBackground(Ui.pressable(c, pinnedBg ? Ui.fill(c) : Ui.bg(c), 0));
        }

        void bindFolder(boolean spam) {
            isFolder = true;
            isSpamFolder = spam;
            conv = null;
            Context c = getContext();
            int[] u = new int[1];
            Repo.Conv latest = folderSummary(u, spam);
            folderIcon.setImageDrawable(new Icon(c, spam ? Icon.BLOCK : Icon.BELL, spam ? Ui.red(c) : Ui.avatarFg(c), 22));
            folderIcon.setBackground(Ui.circle(spam ? Ui.blend(Ui.cell(c), Ui.red(c), Ui.dark(c) ? 0.26f : 0.14f) : Ui.avatarBg(c)));
            folderIcon.setVisibility(VISIBLE);
            avatar.setVisibility(INVISIBLE);
            name.setText(spam ? R.string.spam : R.string.notifications_folder);
            name.setTypeface(Typeface.create("sans-serif-medium", u[0] > 0 ? Typeface.BOLD : Typeface.NORMAL));
            muteIcon.setVisibility(GONE);
            pinIcon.setVisibility(GONE);
            check.setVisibility(GONE);
            date.setText(latest == null ? "" : Util.shortDate(c, latest.date));
            date.setTextColor(u[0] > 0 ? Ui.blue(c) : Ui.secondary(c));
            snippet.setTextColor(Ui.secondary(c));
            if (latest != null) {
                SpannableStringBuilder sb = new SpannableStringBuilder();
                sb.append(latest.name).append(": ");
                sb.setSpan(new ForegroundColorSpan(Ui.label(c)), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.append(latest.snippet == null ? "" : latest.snippet.replace('\n', ' '));
                snippet.setText(sb);
            } else snippet.setText("");
            badge.setVisibility(u[0] > 0 ? VISIBLE : GONE);
            badge.setText(Ui.count(u[0]));
            badge.setBackground(Ui.round(Ui.blue(c), Ui.dp(c, 10)));
            badge.setTextColor(Ui.onAccent(c));
            decorate(false);
        }

        void bind(Repo.Conv t) {
            isFolder = false;
            conv = t;
            Context c = getContext();
            folderIcon.setVisibility(GONE);
            avatar.setVisibility(VISIBLE);
            avatar.bind(t.addrs, t.name);
            String q = query();
            name.setText(q.isEmpty() ? t.name : highlight(t.name, q));
            name.setTypeface(Typeface.create("sans-serif-medium", t.unread ? Typeface.BOLD : Typeface.NORMAL));
            muteIcon.setVisibility(t.muted ? VISIBLE : GONE);
            date.setText(Util.shortDate(c, t.date));
            boolean hot = t.unreadCount > 0 && !t.muted && !selectMode;
            date.setTextColor(hot ? Ui.blue(c) : Ui.secondary(c));
            snippet.setTextColor(t.unread ? Ui.blend(Ui.bg(c), Ui.label(c), 0.72f) : Ui.secondary(c));
            if (t.draft != null) {
                String dl = getString(R.string.draft_prefix);
                SpannableString s = new SpannableString(dl + " " + t.draft.replace('\n', ' '));
                s.setSpan(new ForegroundColorSpan(Ui.red(c)), 0, dl.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                snippet.setText(s);
            } else {
                snippet.setText(TextUtils.isEmpty(t.snippet) ? "" : t.snippet.replace('\n', ' '));
            }
            pinIcon.setVisibility(t.pinned && !folderMode ? VISIBLE : GONE);
            if (selectMode) {
                badge.setVisibility(GONE);
                check.setVisibility(VISIBLE);
                boolean sel = selected.contains(t.id);
                GradientDrawable g = Ui.circle(sel ? Ui.blue(c) : Color.TRANSPARENT);
                if (!sel) g.setStroke(Ui.dp(c, 1.5f), Ui.tertiary(c));
                check.setBackground(g);
                check.setImageDrawable(sel ? new Icon(c, Icon.CHECK, Ui.onAccent(c), 14) : null);
            } else {
                check.setVisibility(GONE);
                badge.setVisibility(t.unreadCount > 0 ? VISIBLE : GONE);
                badge.setText(Ui.count(t.unreadCount));
                int bc = t.muted ? Ui.tertiary(c) : Ui.blue(c);
                badge.setBackground(Ui.round(bc, Ui.dp(c, 10)));
                badge.setTextColor(Ui.onColor(bc));
            }
            decorate(t.pinned && !folderMode && !searchMode);
        }
    }

    class HitRow extends LinearLayout {
        final AvatarView avatar;
        final TextView name, date, body;
        Repo.Hit hit;

        HitRow() {
            super(MainActivity.this);
            Context c = getContext();
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.dp(c, 20), Ui.dp(c, 10), Ui.dp(c, 20), Ui.dp(c, 10));
            setBackground(Ui.pressable(c, Ui.bg(c), 0));
            avatar = new AvatarView(c);
            int as = Ui.dp(c, 44);
            LayoutParams alp = new LayoutParams(as, as);
            alp.setMarginEnd(Ui.dp(c, 14));
            addView(avatar, alp);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            LinearLayout l1 = new LinearLayout(c);
            name = Ui.text(c, 16, Ui.label(c), true);
            Ui.ellipsize(name, 1);
            name.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            l1.addView(name, new LayoutParams(0, -2, 1));
            date = Ui.text(c, 12, Ui.secondary(c), false);
            l1.addView(date);
            col.addView(l1);
            body = Ui.text(c, 14, Ui.secondary(c), false);
            Ui.ellipsize(body, 2);
            body.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            col.addView(body);
            addView(col, new LayoutParams(0, -2, 1));
            setOnClickListener(v -> {
                if (hit == null) return;
                Repo.Conv t = null;
                for (Repo.Conv x : all) if (x.id == hit.threadId) t = x;
                if (t == null) return;
                Intent i = new Intent(MainActivity.this, ChatActivity.class);
                i.putExtra("thread_id", t.id);
                i.putExtra("address", Util.joinAddrs(t.addrs));
                i.putExtra("focus_date", hit.date);
                startActivity(i);
            });
        }

        void bind(Repo.Hit h) {
            hit = h;
            Repo.Conv t = null;
            for (Repo.Conv x : all) if (x.id == h.threadId) { t = x; break; }
            if (t != null) { avatar.bind(t.addrs, t.name); name.setText(t.name); }
            date.setText(Util.shortDate(getContext(), h.date));
            body.setText(highlight(h.body, query()));
        }
    }

    class ContactRow extends LinearLayout {
        final AvatarView avatar;
        final TextView name, num;
        String[] e;

        ContactRow() {
            super(MainActivity.this);
            Context c = getContext();
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.dp(c, 20), Ui.dp(c, 10), Ui.dp(c, 20), Ui.dp(c, 10));
            setBackground(Ui.pressable(c, Ui.bg(c), 0));
            avatar = new AvatarView(c);
            int as = Ui.dp(c, 44);
            LayoutParams alp = new LayoutParams(as, as);
            alp.setMarginEnd(Ui.dp(c, 14));
            addView(avatar, alp);
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            name = Ui.text(c, 16, Ui.label(c), true);
            name.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            col.addView(name);
            num = Ui.text(c, 13, Ui.secondary(c), false);
            num.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            col.addView(num);
            addView(col, new LayoutParams(0, -2, 1));
            setOnClickListener(v -> {
                if (e == null) return;
                startActivity(new Intent(MainActivity.this, ChatActivity.class).putExtra("address", e[1]));
            });
        }

        void bind(String[] x) {
            e = x;
            List<String> a = new ArrayList<>();
            a.add(x[1]);
            avatar.bind(a, x[0]);
            name.setText(highlight(x[0], query()));
            num.setText(Util.pretty(x[1]));
        }
    }
}
