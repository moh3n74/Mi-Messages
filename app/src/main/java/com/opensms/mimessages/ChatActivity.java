package com.opensms.mimessages;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.telephony.SubscriptionInfo;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.StyleSpan;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AutoCompleteTextView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** A conversation (or New Message), Xiaomi Messages style: flat rounded bubbles, dual-SIM send buttons, "+" panel. */
public class ChatActivity extends Activity {
    static final int REQ_DEFAULT = 21, REQ_PICK = 22, REQ_CAMERA = 23, REQ_CONTACT = 24, REQ_DETAILS = 25,
            REQ_CARD = 26, REQ_LOCATION = 27;
    /** Thread currently on screen (no notification for it). */
    public static volatile long visibleThread = -1;

    private long threadId = -1;
    private final List<String> recipients = new ArrayList<>();
    private final List<String[]> pending = new ArrayList<>(); // New Message chips: {address, label}
    private boolean newMode;

    private final List<Repo.Msg> raw = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>();
    private List<AppDb.Scheduled> scheduled = new ArrayList<>();
    private boolean hasMore, loadingMore, firstLoad = true;
    private long focusDate;
    private String flashKey, lastOutKey;
    private int loadGen;

    private File attachment;
    private File cameraFile;
    private int subId = -1;
    private List<SubscriptionInfo> sims = new ArrayList<>();
    private boolean selecting;
    private final Set<String> selectedKeys = new HashSet<>();
    private LocationManager locManager;
    private LocationListener locListener;

    // views
    private TextView headName, headSub, counter, selectCount;
    private ImageView callBtn, moreBtn, plusBtn, attachThumb;
    private LinearLayout toRow, composer, selectBar, attachBar, panel, sendBox;
    private FlowLayout chips;
    private AutoCompleteTextView toField;
    private ListView list;
    private MsgAdapter adapter;
    private EditText input, subjectField;
    private int bubbleMax;
    private float fs;

    private final Runnable loadRunnable = () -> load(false);
    private final ContentObserver observer = new ContentObserver(Util.MAIN) {
        @Override public void onChange(boolean self) {
            Util.MAIN.removeCallbacks(loadRunnable);
            Util.MAIN.postDelayed(loadRunnable, 250);
        }
    };

    // ====================================================================== setup

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        Ui.systemBars(this, Ui.bg(this));
        getWindow().getDecorView().setBackgroundColor(Ui.bg(this));
        bubbleMax = (int) (getResources().getDisplayMetrics().widthPixels * 0.72f);
        fs = Ui.fontScale(this);

        Intent it = getIntent();
        threadId = it.getLongExtra("thread_id", -1);
        focusDate = it.getLongExtra("focus_date", 0);
        String addr = it.getStringExtra("address");
        String prefill = null;
        Uri data = it.getData();
        if (data != null && addr == null && data.getScheme() != null && data.getScheme().matches("smsto|sms|mmsto|mms")) {
            String ssp = data.getSchemeSpecificPart();
            if (ssp != null) {
                int q = ssp.indexOf('?');
                addr = q >= 0 ? ssp.substring(0, q) : ssp;
                if (q >= 0) {
                    for (String kv : ssp.substring(q + 1).split("&"))
                        if (kv.startsWith("body=")) prefill = Uri.decode(kv.substring(5));
                }
            }
        }
        if (addr != null) for (String a : Util.splitAddrs(addr.replace(" ", ""))) recipients.add(a);
        if (it.hasExtra("sms_body")) prefill = it.getStringExtra("sms_body");
        else if (it.hasExtra(Intent.EXTRA_TEXT)) prefill = it.getStringExtra(Intent.EXTRA_TEXT);
        if (it.hasExtra("forward_text")) prefill = it.getStringExtra("forward_text");
        newMode = threadId < 0 && recipients.isEmpty();

        setContentView(buildUi());
        if (prefill != null) input.setText(prefill);

        Uri stream = null;
        try { stream = it.getParcelableExtra(Intent.EXTRA_STREAM); } catch (Exception ignored) { }
        if (stream != null) attachImage(stream);
        String fwdImage = it.getStringExtra("forward_image");
        if (fwdImage != null) attachImage(Uri.fromFile(new File(fwdImage)));

        refreshHeader();
        setupSims(); // send buttons right away; refreshed once the thread is resolved
        resolveThread();
    }

    private void resolveThread() {
        final Context app = getApplicationContext();
        final long tid0 = threadId;
        final List<String> rec0 = new ArrayList<>(recipients);
        if (newMode) { setupSims(); return; }
        Util.IO.execute(() -> {
            long tid = tid0;
            List<String> rec = rec0;
            if (tid < 0 && !rec.isEmpty()) {
                try { tid = Telephony.Threads.getOrCreateThreadId(app, new LinkedHashSet<>(rec)); } catch (Exception ignored) { }
            }
            if (tid >= 0) {
                List<String> fromThread = Repo.recipients(app, tid);
                if (!fromThread.isEmpty()) rec = fromThread;
            }
            for (String a : rec) Util.contactName(app, a);
            final String draft = tid >= 0 ? AppDb.get(app).meta(tid).draft : null;
            final long ftid = tid;
            final List<String> frec = rec;
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                threadId = ftid;
                recipients.clear();
                recipients.addAll(frec);
                if (draft != null && input.length() == 0) { input.setText(draft); input.setSelection(input.length()); }
                visibleThread = threadId;
                refreshHeader();
                setupSims();
                load(true);
            });
        });
    }

    private ImageView iconButton(int type, int color, int size) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Icon(this, type, color, size));
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 22)));
        return iv;
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));

        // ---- header: back | name + full number (tap → contact) | call | more
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        ImageView back = iconButton(Icon.BACK, Ui.label(this), 24);
        if (Ui.rtl(this)) back.setScaleX(-1);
        back.setOnClickListener(v -> onBackPressed());
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout headCol = new LinearLayout(this);
        headCol.setOrientation(LinearLayout.VERTICAL);
        headCol.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2));
        headCol.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 10)));
        headName = Ui.text(this, 18, Ui.label(this), true);
        Ui.ellipsize(headName, 1);
        headName.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        headCol.addView(headName, new LinearLayout.LayoutParams(-1, -2));
        headSub = Ui.text(this, 12, Ui.secondary(this), false);
        Ui.ellipsize(headSub, 1);
        headSub.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        headCol.addView(headSub, new LinearLayout.LayoutParams(-1, -2));
        headCol.setOnClickListener(v -> openContactOrDetails());
        header.addView(headCol, new LinearLayout.LayoutParams(0, -2, 1));
        callBtn = iconButton(Icon.PHONE, Ui.label(this), 22);
        callBtn.setOnClickListener(v -> call());
        header.addView(callBtn, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        moreBtn = iconButton(Icon.MORE_V, Ui.label(this), 24);
        moreBtn.setOnClickListener(v -> headerMenu());
        header.addView(moreBtn, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // ---- To: row (new message)
        toRow = new LinearLayout(this);
        toRow.setGravity(Gravity.CENTER_VERTICAL);
        toRow.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        TextView toLabel = Ui.text(this, 16, Ui.secondary(this), false);
        toLabel.setText(R.string.to);
        toRow.addView(toLabel);
        chips = new FlowLayout(this);
        chips.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        toField = new AutoCompleteTextView(this);
        toField.setHint(R.string.enter_name_number);
        toField.setHintTextColor(Ui.tertiary(this));
        toField.setTextColor(Ui.label(this));
        toField.setBackground(null);
        toField.setTextSize(16);
        toField.setSingleLine(true);
        toField.setThreshold(1);
        toField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        toField.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        toField.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        toField.setDropDownBackgroundDrawable(new ColorDrawable(Ui.sheet(this)));
        final ContactAdapter ca = new ContactAdapter();
        toField.setAdapter(ca);
        toField.setOnItemClickListener((p, v, pos, id) -> {
            String[] e = ca.getItem(pos);
            addChip(e[1], e[0]);
            toField.setText("");
        });
        toField.setOnEditorActionListener((v, a, e) -> { commitTyped(); input.requestFocus(); return true; });
        toField.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            public void afterTextChanged(Editable e) {
                String s = e.toString();
                if (s.endsWith(",") || s.endsWith(";") || s.endsWith("\u060C")) commitTyped();
            }
        });
        toField.setOnKeyListener((v, code, ev) -> {
            if (code == KeyEvent.KEYCODE_DEL && ev.getAction() == KeyEvent.ACTION_DOWN && toField.length() == 0 && !pending.isEmpty()) {
                pending.remove(pending.size() - 1);
                renderChips();
                return true;
            }
            return false;
        });
        chips.addView(toField, new ViewGroup.MarginLayoutParams(-1, -2));
        toRow.addView(chips, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView addContact = iconButton(Icon.PLUS, Ui.blue(this), 20);
        GradientDrawable acg = Ui.circle(Ui.fill(this));
        addContact.setBackground(acg);
        addContact.setOnClickListener(v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_CONTACT); }
            catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
        });
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34));
        aclp.setMarginStart(Ui.dp(this, 6));
        toRow.addView(addContact, aclp);
        root.addView(toRow, new LinearLayout.LayoutParams(-1, -2));
        View sep = new View(this);
        sep.setBackgroundColor(Ui.separator(this));
        root.addView(sep, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(this, 0.5f))));

        // ---- messages
        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setStackFromBottom(true);
        list.setTranscriptMode(AbsListView.TRANSCRIPT_MODE_NORMAL);
        list.setClipToPadding(false);
        list.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        list.setCacheColorHint(Color.TRANSPARENT);
        adapter = new MsgAdapter();
        list.setAdapter(adapter);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {
                if (s == SCROLL_STATE_TOUCH_SCROLL && panel.getVisibility() == View.VISIBLE) showPanel(false);
            }
            public void onScroll(AbsListView v, int first, int visible, int total) {
                if (!firstLoad && first <= 2 && hasMore && !loadingMore && total > 0) loadMore();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        // ---- attachment preview
        attachBar = new LinearLayout(this);
        attachBar.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), 0);
        attachBar.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout af = new FrameLayout(this);
        attachThumb = new ImageView(this);
        attachThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundClip(attachThumb, Ui.dp(this, 12));
        af.addView(attachThumb, new FrameLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84)));
        ImageView aclose = new ImageView(this);
        aclose.setImageDrawable(new Icon(this, Icon.CLOSE, Color.WHITE, 12));
        aclose.setScaleType(ImageView.ScaleType.CENTER);
        aclose.setBackground(Ui.circle(0xAA000000));
        aclose.setOnClickListener(v -> setAttachment(null));
        FrameLayout.LayoutParams acl = new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.TOP | Gravity.END);
        acl.setMargins(0, Ui.dp(this, 4), Ui.dp(this, 4), 0);
        af.addView(aclose, acl);
        attachBar.addView(af);
        attachBar.setVisibility(View.GONE);
        root.addView(attachBar, new LinearLayout.LayoutParams(-1, -2));

        // ---- composer: + | field (counter) | send button(s)
        composer = new LinearLayout(this);
        composer.setGravity(Gravity.BOTTOM);
        // v1.5: flat floating composer - no grey bar, a rounded input pill and circular buttons.
        composer.setBackgroundColor(Ui.bg(this));
        composer.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 10));
        plusBtn = iconButton(Icon.PLUS, Ui.secondary(this), 22);
        plusBtn.setBackground(Ui.pressable(this, Ui.fill(this), Ui.dp(this, 22)));
        plusBtn.setOnClickListener(v -> showPanel(panel.getVisibility() != View.VISIBLE));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        plp.setMarginEnd(Ui.dp(this, 8));
        composer.addView(plusBtn, plp);

        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.VERTICAL);
        field.setBackground(Ui.round(Ui.fill(this), Ui.dp(this, 22)));
        subjectField = new EditText(this);
        subjectField.setHint(R.string.subject);
        subjectField.setHintTextColor(Ui.tertiary(this));
        subjectField.setTextColor(Ui.label(this));
        subjectField.setTypeface(Typeface.DEFAULT_BOLD);
        subjectField.setBackground(null);
        subjectField.setTextSize(15);
        subjectField.setSingleLine(true);
        subjectField.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 2));
        subjectField.setVisibility(View.GONE);
        field.addView(subjectField, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout inRow = new LinearLayout(this);
        inRow.setGravity(Gravity.BOTTOM);
        input = new EditText(this);
        input.setHint(R.string.text_message);
        input.setHintTextColor(Ui.tertiary(this));
        input.setTextColor(Ui.label(this));
        input.setBackground(null);
        input.setTextSize(16 * fs);
        input.setMaxLines(6);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        input.setPadding(Ui.dp(this, 16), Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11));
        input.setHighlightColor(Ui.highlight(this));
        input.setOnFocusChangeListener((v, f) -> { if (f) showPanel(false); });
        input.setOnClickListener(v -> showPanel(false));
        inRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        counter = Ui.text(this, 11, Ui.secondary(this), false);
        counter.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 14), Ui.dp(this, 13));
        counter.setVisibility(View.GONE);
        inRow.addView(counter);
        field.addView(inRow, new LinearLayout.LayoutParams(-1, -2));
        composer.addView(field, new LinearLayout.LayoutParams(0, -2, 1));
        sendBox = new LinearLayout(this);
        sendBox.setGravity(Gravity.BOTTOM);
        composer.addView(sendBox, new LinearLayout.LayoutParams(-2, -2));
        root.addView(composer, new LinearLayout.LayoutParams(-1, -2));
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            public void afterTextChanged(Editable e) { updateComposer(); }
        });

        // ---- "+" panel
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Ui.bottomBar(this));
        panel.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 16));
        LinearLayout r1 = new LinearLayout(this), r2 = new LinearLayout(this);
        r1.addView(panelItem(Icon.GALLERY, R.string.gallery, this::pickImage), panelLp());
        r1.addView(panelItem(Icon.CAMERA, R.string.camera, this::takePhoto), panelLp());
        r1.addView(panelItem(Icon.CARD, R.string.contact_card, this::pickContactCard), panelLp());
        r1.addView(panelItem(Icon.LOCATION, R.string.location, this::insertLocation), panelLp());
        r2.addView(panelItem(Icon.TEMPLATE, R.string.common_phrases, this::pickTemplate), panelLp());
        r2.addView(panelItem(Icon.CLOCK, R.string.timed_message, () -> scheduleSend(subId)), panelLp());
        r2.addView(panelItem(Icon.TEXT_SELECT, R.string.subject, () -> {
            subjectField.setVisibility(subjectField.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            showPanel(false);
            if (subjectField.getVisibility() == View.VISIBLE) subjectField.requestFocus();
        }), panelLp());
        r2.addView(new View(this), panelLp());
        panel.addView(r1, new LinearLayout.LayoutParams(-1, -2));
        panel.addView(r2, new LinearLayout.LayoutParams(-1, -2));
        panel.setVisibility(View.GONE);
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));

        // ---- selection bar
        selectBar = new LinearLayout(this);
        selectBar.setGravity(Gravity.CENTER_VERTICAL);
        selectBar.setBackgroundColor(Ui.bottomBar(this));
        selectBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        selectBar.setVisibility(View.GONE);
        root.addView(selectBar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 64)));

        updateComposer();
        return root;
    }

    private LinearLayout.LayoutParams panelLp() { return new LinearLayout.LayoutParams(0, -2, 1); }

    private View panelItem(int icon, int label, Runnable r) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Icon(this, icon, Ui.label(this), 26));
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setBackground(Ui.pressable(this, Ui.bg(this), Ui.dp(this, 18)));
        b.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        TextView t = Ui.text(this, 12, Ui.secondary(this), false);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), 0);
        Ui.ellipsize(t, 1);
        b.addView(t, new LinearLayout.LayoutParams(-1, -2));
        iv.setOnClickListener(v -> r.run());
        return b;
    }

    private void showPanel(boolean on) {
        if (on) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
        panel.setVisibility(on ? View.VISIBLE : View.GONE);
        plusBtn.setRotation(on ? 45f : 0f);
    }

    static void roundClip(View v, final int radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius); }
        });
        v.setClipToOutline(true);
    }

    private boolean isGroup() { return recipients.size() > 1; }

    private void refreshHeader() {
        toRow.setVisibility(newMode ? View.VISIBLE : View.GONE);
        callBtn.setVisibility(!newMode && recipients.size() == 1 && Util.isPhoneLike(recipients.get(0)) ? View.VISIBLE : View.GONE);
        moreBtn.setVisibility(newMode ? View.GONE : View.VISIBLE);
        if (selecting) {
            headName.setText(getString(R.string.selected_n, selectedKeys.size()));
            headSub.setVisibility(View.GONE);
            return;
        }
        if (newMode) {
            headName.setText(R.string.new_message);
            headSub.setVisibility(View.GONE);
            toField.requestFocus();
            return;
        }
        if (isGroup()) {
            headName.setText(Util.cachedGroupName(recipients));
            headSub.setText(getString(R.string.people_n, recipients.size()));
            headSub.setVisibility(View.VISIBLE);
        } else {
            String a = recipients.isEmpty() ? "" : recipients.get(0);
            String name = Util.cachedName(a);
            String num = Util.pretty(a);
            headName.setText(name);
            headSub.setText(num);
            headSub.setVisibility(num.equals(name) || num.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    // ====================================================================== lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        visibleThread = threadId;
        try {
            getContentResolver().registerContentObserver(Uri.parse("content://mms-sms/"), true, observer);
            getContentResolver().registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer);
            getContentResolver().registerContentObserver(Telephony.Mms.CONTENT_URI, true, observer);
        } catch (Exception ignored) { }
        if (threadId >= 0) { Notifier.cancel(this, threadId); if (!firstLoad) load(false); }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (visibleThread == threadId) visibleThread = -1;
        try { getContentResolver().unregisterContentObserver(observer); } catch (Exception ignored) { }
        if (!newMode && threadId >= 0) {
            final String d = input.getText().toString();
            final long tid = threadId;
            final Context app = getApplicationContext();
            Util.IO.execute(() -> AppDb.get(app).setDraft(tid, d));
        }
    }

    @Override
    protected void onDestroy() {
        stopLocation();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (selecting) { setSelecting(false); return; }
        if (panel.getVisibility() == View.VISIBLE) { showPanel(false); return; }
        super.onBackPressed();
    }

    // ====================================================================== loading

    private void load(final boolean scrollToEnd) {
        if (threadId < 0 || !Util.has(this, Manifest.permission.READ_SMS)) return;
        final long tid = threadId;
        final int gen = ++loadGen;
        final int limit = Math.min(3000, Math.max(200, raw.size()));
        final long fd = firstLoad ? focusDate : 0;
        final boolean group = isGroup();
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final Repo.Page p = Repo.loadMessages(app, tid, Long.MAX_VALUE, limit, fd > 0 ? fd - 1 : 0, group);
            final List<AppDb.Scheduled> sch = AppDb.get(app).scheduled(tid);
            boolean unread = false;
            for (Repo.Msg m : p.msgs) if (m.unread) { unread = true; break; }
            if (unread) Repo.markRead(app, tid);
            Util.MAIN.post(() -> {
                if (gen != loadGen || isFinishing()) return;
                boolean atBottom = list.getLastVisiblePosition() >= adapter.getCount() - 2;
                raw.clear();
                raw.addAll(p.msgs);
                hasMore = p.hasMore;
                Repo.applyReactions(raw);
                scheduled = sch;
                rebuildRows();
                adapter.notifyDataSetChanged();
                if (fd > 0) {
                    int idx = 0;
                    for (int i = 0; i < rows.size(); i++)
                        if (rows.get(i) instanceof Repo.Msg && ((Repo.Msg) rows.get(i)).date >= fd) { idx = i; flashKey = ((Repo.Msg) rows.get(i)).key; break; }
                    list.setSelectionFromTop(idx, list.getHeight() / 3);
                    Util.MAIN.postDelayed(() -> { flashKey = null; adapter.notifyDataSetChanged(); }, 1800);
                } else if (firstLoad || atBottom || scrollToEnd) {
                    list.setSelection(adapter.getCount() - 1);
                }
                firstLoad = false;
            });
        });
    }

    private void loadMore() {
        if (raw.isEmpty() || threadId < 0) return;
        loadingMore = true;
        final long before = raw.get(0).date;
        final long tid = threadId;
        final boolean group = isGroup();
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final Repo.Page p = Repo.loadMessages(app, tid, before, 200, 0, group);
            Util.MAIN.post(() -> {
                loadingMore = false;
                if (isFinishing() || tid != threadId) return;
                Set<String> have = new HashSet<>();
                for (Repo.Msg m : raw) have.add(m.key);
                List<Repo.Msg> add = new ArrayList<>();
                for (Repo.Msg m : p.msgs) if (!have.contains(m.key)) add.add(m);
                hasMore = p.hasMore && !add.isEmpty();
                if (add.isEmpty()) return;
                int first = list.getFirstVisiblePosition();
                View v = list.getChildAt(0);
                int top = v == null ? 0 : v.getTop();
                int old = rows.size();
                raw.addAll(0, add);
                Repo.applyReactions(raw);
                rebuildRows();
                adapter.notifyDataSetChanged();
                list.setSelectionFromTop(first + (rows.size() - old), top);
            });
        });
    }

    private void rebuildRows() {
        rows.clear();
        lastOutKey = null;
        for (Repo.Msg m : raw) if (!m.hidden) { rows.add(m); if (m.out) lastOutKey = m.key; }
        rows.addAll(scheduled);
    }

    // ====================================================================== composer

    private void updateComposer() {
        String s = input.getText().toString();
        boolean has = s.trim().length() > 0 || attachment != null;
        for (int i = 0; i < sendBox.getChildCount(); i++) {
            View v = sendBox.getChildAt(i);
            v.setAlpha(has ? 1f : 0.4f);
            v.setEnabled(has);
        }
        if (Util.prefs(this).getBoolean("show_count", true) && s.length() > 0 && attachment == null) {
            int[] r = SmsMessage.calculateLength(s, false);
            counter.setVisibility(View.VISIBLE);
            counter.setText(String.format(Locale.getDefault(), "%d/%d", r[2], r[0]));
        } else counter.setVisibility(View.GONE);
    }

    /** One send button per active SIM (Xiaomi shows "1" and "2" side by side), else one send button. */
    private void buildSendButtons() {
        sendBox.removeAllViews();
        if (sims.size() >= 2) {
            for (final SubscriptionInfo s : sims) {
                final int sid = s.getSubscriptionId();
                FrameLayout f = new FrameLayout(this);
                f.setBackground(Ui.pressable(this, Ui.accent(this), Ui.dp(this, 22)));
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(new Icon(this, Icon.SEND, Ui.onAccent(this), 16));
                iv.setScaleType(ImageView.ScaleType.CENTER);
                f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                TextView n = Ui.text(this, 10, Ui.onAccent(this), true);
                n.setText(String.format(Locale.getDefault(), "%d", s.getSimSlotIndex() + 1));
                FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
                nl.setMargins(0, 0, Ui.dp(this, 7), Ui.dp(this, 3));
                f.addView(n, nl);
                f.setContentDescription(Util.simLabel(this, s));
                f.setOnClickListener(v -> doSend(sid));
                f.setOnLongClickListener(v -> { scheduleSend(sid); return true; });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
                lp.setMarginStart(Ui.dp(this, 8));
                sendBox.addView(f, lp);
            }
        } else {
            ImageView b = new ImageView(this);
            b.setImageDrawable(new Icon(this, Icon.SEND, Ui.onAccent(this), 20));
            b.setScaleType(ImageView.ScaleType.CENTER);
            b.setBackground(Ui.pressable(this, Ui.accent(this), Ui.dp(this, 22)));
            b.setContentDescription(getString(R.string.send));
            b.setOnClickListener(v -> doSend(subId));
            b.setOnLongClickListener(v -> { scheduleSend(subId); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
            lp.setMarginStart(Ui.dp(this, 8));
            sendBox.addView(b, lp);
        }
        updateComposer();
    }

    private void showNotDefault() {
        Sheet.confirm(this, getString(R.string.not_default_title), getString(R.string.not_default_msg),
                getString(R.string.set_default), false, () -> Util.requestDefault(this, REQ_DEFAULT));
    }

    private void addChip(String address, String label) {
        if (address == null || address.trim().isEmpty()) return;
        for (String[] p : pending) if (Util.norm(p[0]).equals(Util.norm(address))) return;
        pending.add(new String[]{address.trim(), label == null || label.isEmpty() ? Util.pretty(address) : label});
        renderChips();
    }

    private void commitTyped() {
        String s = toField.getText().toString().replaceAll("[,;\u060C]", " ").trim();
        if (!s.isEmpty()) addChip(s, null);
        toField.setText("");
    }

    private void renderChips() {
        chips.removeAllViews();
        for (final String[] p : pending) {
            TextView ch = Ui.text(this, 15, Ui.blue(this), false);
            ch.setText(p[1]);
            ch.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
            ch.setBackground(Ui.pressable(this, Ui.fill(this), Ui.dp(this, 16)));
            ch.setOnClickListener(v -> { pending.remove(p); renderChips(); });
            chips.addView(ch, new ViewGroup.MarginLayoutParams(-2, -2));
        }
        chips.addView(toField, new ViewGroup.MarginLayoutParams(-1, -2));
        toField.requestFocus();
    }

    private boolean collectRecipients() {
        if (newMode) {
            commitTyped();
            if (pending.isEmpty()) { Toast.makeText(this, R.string.add_recipient, Toast.LENGTH_SHORT).show(); return false; }
            recipients.clear();
            for (String[] p : pending) recipients.add(p[0]);
        }
        return !recipients.isEmpty();
    }

    private void doSend(final int sub) {
        final String text = input.getText().toString().trim();
        final String subject = subjectField.getVisibility() == View.VISIBLE ? subjectField.getText().toString().trim() : null;
        if (text.isEmpty() && attachment == null) return;
        if (!Util.isDefault(this)) { showNotDefault(); return; }
        if (!collectRecipients()) return;
        final List<String> rc = new ArrayList<>(recipients);
        final File att = attachment;
        final boolean wasNew = newMode;
        final Context app = getApplicationContext();
        rememberSim(sub);
        input.setText("");
        subjectField.setText("");
        subjectField.setVisibility(View.GONE);
        setAttachment(null);
        showPanel(false);
        Util.IO.execute(() -> {
            byte[] jpeg = att != null ? ImageUtil.readFile(att) : null;
            SmsSender.sendToConversation(app, rc, text, subject, jpeg, sub);
            boolean individually = rc.size() > 1 && jpeg == null && (subject == null || subject.isEmpty())
                    && !Util.prefs(app).getBoolean("group_mms", true);
            long tid = threadId;
            if (tid < 0 && !individually) {
                try { tid = Telephony.Threads.getOrCreateThreadId(app, new LinkedHashSet<>(rc)); } catch (Exception ignored) { }
            }
            if (tid >= 0) AppDb.get(app).setDraft(tid, null);
            final long ftid = tid;
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                if (individually && wasNew) { finish(); return; }
                if (wasNew) becomeThread(ftid);
                load(true);
            });
        });
    }

    private void rememberSim(int sub) {
        if (sub < 0) return;
        subId = sub;
        Util.prefs(this).edit().putInt("sim_last", sub).putInt("sim_" + simKey(), sub).apply();
    }

    private void becomeThread(long tid) {
        newMode = false;
        threadId = tid;
        visibleThread = tid;
        pending.clear();
        refreshHeader();
        setupSims();
        input.requestFocus();
    }

    // ---- timed (scheduled) messages

    private void scheduleSend(final int sub) {
        showPanel(false);
        final String text = input.getText().toString().trim();
        if (text.isEmpty() && attachment == null) { Toast.makeText(this, R.string.type_first, Toast.LENGTH_SHORT).show(); return; }
        if (!Util.isDefault(this)) { showNotDefault(); return; }
        if (newMode) {
            commitTyped();
            if (pending.isEmpty()) { Toast.makeText(this, R.string.add_recipient, Toast.LENGTH_SHORT).show(); return; }
        }
        Sheet.pickTime(this, getString(R.string.timed_message), System.currentTimeMillis() + 3600_000L, at -> {
            if (at <= System.currentTimeMillis()) { Toast.makeText(this, R.string.time_in_past, Toast.LENGTH_SHORT).show(); return; }
            commitSchedule(text, at, sub);
        });
    }

    private void commitSchedule(final String text, final long at, final int sub) {
        if (!collectRecipients()) return;
        final List<String> rc = new ArrayList<>(recipients);
        final File att = attachment;
        final boolean wasNew = newMode;
        final Context app = getApplicationContext();
        input.setText("");
        setAttachment(null);
        Util.IO.execute(() -> {
            long tid = threadId;
            if (tid < 0) try { tid = Telephony.Threads.getOrCreateThreadId(app, new LinkedHashSet<>(rc)); } catch (Exception ignored) { }
            AppDb.Scheduled s = new AppDb.Scheduled();
            s.threadId = tid; s.recipients = Util.joinAddrs(rc); s.body = text; s.subId = sub; s.at = at;
            if (att != null) {
                File dir = new File(app.getFilesDir(), "scheduled");
                dir.mkdirs();
                File dst = new File(dir, System.currentTimeMillis() + "_" + att.getName());
                byte[] d = ImageUtil.readFile(att);
                if (d != null) try (FileOutputStream fo = new FileOutputStream(dst)) { fo.write(d); s.image = dst.getPath(); } catch (Exception ignored) { }
            }
            s.id = AppDb.get(app).addScheduled(s);
            ScheduledReceiver.schedule(app, s.id, at);
            final long ftid = tid;
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                Toast.makeText(this, getString(R.string.scheduled_saved, Util.scheduleDate(this, at)), Toast.LENGTH_LONG).show();
                if (wasNew && ftid >= 0) becomeThread(ftid);
                load(true);
            });
        });
    }

    private void scheduledMenu(final AppDb.Scheduled s) {
        final Context app = getApplicationContext();
        Sheet sh = new Sheet(this, getString(R.string.send_later_at, Util.scheduleDate(this, s.at)));
        sh.item(getString(R.string.send_now), Icon.SEND, false, () -> Util.IO.execute(() -> {
            ScheduledReceiver.sendNow(app, s);
            Util.MAIN.post(() -> load(true));
        }));
        sh.item(getString(R.string.change_time), Icon.CLOCK, false, () -> Sheet.pickTime(this, getString(R.string.change_time), s.at, at -> {
            if (at <= System.currentTimeMillis()) { Toast.makeText(this, R.string.time_in_past, Toast.LENGTH_SHORT).show(); return; }
            Util.IO.execute(() -> {
                AppDb.get(app).updateScheduledAt(s.id, at);
                ScheduledReceiver.schedule(app, s.id, at);
                Util.MAIN.post(() -> load(false));
            });
        }));
        sh.item(getString(R.string.edit), Icon.COMPOSE, false, () -> Util.IO.execute(() -> {
            ScheduledReceiver.cancel(app, s.id);
            AppDb.get(app).removeScheduled(s.id);
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                input.setText(s.body == null ? "" : s.body);
                input.setSelection(input.length());
                if (s.image != null) attachImage(Uri.fromFile(new File(s.image)));
                input.requestFocus();
                load(false);
            });
        }));
        sh.item(getString(R.string.delete), Icon.TRASH, true, () -> Util.IO.execute(() -> {
            ScheduledReceiver.cancel(app, s.id);
            AppDb.get(app).removeScheduled(s.id);
            if (s.image != null) new File(s.image).delete();
            Util.MAIN.post(() -> load(true));
        }));
        sh.show();
    }

    // ====================================================================== "+" panel actions

    private void pickImage() {
        showPanel(false);
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, getString(R.string.gallery)), REQ_PICK);
        } catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    private void takePhoto() {
        showPanel(false);
        try {
            cameraFile = new File(MmsFileProvider.dir(this, "share"), "cam_" + System.currentTimeMillis() + ".jpg");
            Uri out = MmsFileProvider.uriFor(cameraFile);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, out);
            i.setClipData(ClipData.newRawUri("", out));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_CAMERA);
        } catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    private void pickContactCard() {
        showPanel(false);
        try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_CARD); }
        catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    private void insertText(String s) {
        int st = Math.max(0, input.getSelectionStart());
        Editable e = input.getText();
        String pre = st > 0 && e.charAt(st - 1) != '\n' && e.charAt(st - 1) != ' ' ? " " : "";
        e.insert(st, pre + s);
        input.requestFocus();
    }

    private void pickTemplate() {
        showPanel(false);
        final List<String> t = Util.templates(this);
        Sheet s = new Sheet(this, getString(R.string.common_phrases));
        for (final String x : t) s.item(x, () -> insertText(x));
        s.item(getString(R.string.edit_phrases), Icon.COMPOSE, false, () -> startActivity(new Intent(this, TemplatesActivity.class)));
        s.show();
    }

    private void insertLocation() {
        showPanel(false);
        if (!Util.has(this, Manifest.permission.ACCESS_FINE_LOCATION) && !Util.has(this, Manifest.permission.ACCESS_COARSE_LOCATION)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            return;
        }
        locManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (locManager == null) { Toast.makeText(this, R.string.location_failed, Toast.LENGTH_SHORT).show(); return; }
        Location best = null;
        List<String> providers;
        try { providers = locManager.getProviders(true); } catch (Exception e) { providers = new ArrayList<>(); }
        for (String p : providers) {
            try {
                Location l = locManager.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (Exception ignored) { }
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 5 * 60_000L) { putLocation(best); return; }
        final Location fallback = best;
        Toast.makeText(this, R.string.locating, Toast.LENGTH_SHORT).show();
        stopLocation();
        locListener = new LocationListener() {
            @Override public void onLocationChanged(Location l) { stopLocation(); putLocation(l); }
            @Override public void onStatusChanged(String p, int s, Bundle e) { }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
        };
        boolean started = false;
        for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            // GPS needs the precise-location grant; with "approximate" only it throws and we keep the network fix.
            try {
                if (locManager.isProviderEnabled(p)) { locManager.requestLocationUpdates(p, 0, 0, locListener, Looper.getMainLooper()); started = true; }
            } catch (Exception ignored) { }
        }
        if (!started) {
            stopLocation();
            if (fallback != null) putLocation(fallback); else Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show();
            return;
        }
        Util.MAIN.postDelayed(() -> {
            if (locListener == null) return;
            stopLocation();
            if (isFinishing()) return;
            if (fallback != null) putLocation(fallback); else Toast.makeText(this, R.string.location_failed, Toast.LENGTH_LONG).show();
        }, 20_000);
    }

    private void stopLocation() {
        try { if (locManager != null && locListener != null) locManager.removeUpdates(locListener); } catch (Exception ignored) { }
        locListener = null;
    }

    private void putLocation(Location l) {
        if (l == null || isFinishing()) return;
        insertText("\uD83D\uDCCD " + String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", l.getLatitude(), l.getLongitude()));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == REQ_LOCATION) {
            boolean ok = false;
            for (int x : r) ok |= x == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (ok) insertLocation(); else Toast.makeText(this, R.string.location_denied, Toast.LENGTH_LONG).show();
        }
    }

    private void attachImage(final Uri u) {
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final File f = ImageUtil.compressToFile(app, u, new File(app.getCacheDir(), "outgoing"));
            final Bitmap thumb = f == null ? null : ImageUtil.decode(app, Uri.fromFile(f), 300);
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                if (f == null) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); return; }
                setAttachment(f);
                attachThumb.setImageBitmap(thumb);
            });
        });
    }

    private void setAttachment(File f) {
        attachment = f;
        attachBar.setVisibility(f == null ? View.GONE : View.VISIBLE);
        input.setHint(f == null ? R.string.text_message : R.string.mms_hint);
        updateComposer();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) attachImage(data.getData());
        else if (req == REQ_CAMERA && res == RESULT_OK && cameraFile != null && cameraFile.length() > 0) attachImage(Uri.fromFile(cameraFile));
        else if ((req == REQ_CONTACT || req == REQ_CARD) && res == RESULT_OK && data != null && data.getData() != null) {
            final Uri u = data.getData();
            final Context app = getApplicationContext();
            Util.IO.execute(() -> {
                String num = null, name = null;
                try (Cursor c = app.getContentResolver().query(u, new String[]{
                        ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}, null, null, null)) {
                    if (c != null && c.moveToFirst()) { num = c.getString(0); name = c.getString(1); }
                } catch (Exception ignored) { }
                final String fn = num, fname = name;
                Util.MAIN.post(() -> {
                    if (isFinishing() || fn == null) return;
                    if (req == REQ_CONTACT) addChip(fn, fname);
                    else insertText("\uD83D\uDC64 " + (fname == null ? "" : fname + "\n") + fn);
                });
            });
        } else if (req == REQ_DETAILS && res == RESULT_OK && data != null && data.getBooleanExtra("deleted", false)) {
            finish();
        } else if (req == REQ_DEFAULT) {
            load(false);
        }
    }

    // ====================================================================== SIM

    private String simKey() { return recipients.size() == 1 ? Util.norm(recipients.get(0)) : "t" + threadId; }

    private void setupSims() {
        sims = Util.sims(this);
        if (sims.size() < 2) subId = sims.size() == 1 ? sims.get(0).getSubscriptionId() : -1;
        else {
            int saved = Util.preferredSim(this, simKey());
            int def = Util.resolveSub(this, -1);
            subId = sims.get(0).getSubscriptionId();
            for (SubscriptionInfo s : sims) if (s.getSubscriptionId() == def) subId = def;
            for (SubscriptionInfo s : sims) if (s.getSubscriptionId() == saved) subId = saved;
        }
        buildSendButtons();
    }

    // ====================================================================== header actions

    private void call() {
        if (recipients.size() != 1) return;
        try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(recipients.get(0))))); }
        catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    /** Tapping the name opens the contact card (or "add contact"); groups open the details page. */
    private void openContactOrDetails() {
        if (newMode || selecting) return;
        if (recipients.size() != 1) { openDetails(); return; }
        final String a = recipients.get(0);
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            final long cid = Util.contactId(app, a);
            Util.MAIN.post(() -> openContact(a, cid));
        });
    }

    private void openContact(String addr, long cid) {
        try {
            if (cid >= 0) startActivity(new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, cid)));
            else {
                Intent i = new Intent(Intent.ACTION_INSERT_OR_EDIT);
                i.setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE);
                i.putExtra(ContactsContract.Intents.Insert.PHONE, addr);
                startActivity(i);
            }
        } catch (Exception e) { Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show(); }
    }

    private void openDetails() {
        if (newMode || threadId < 0) return;
        Intent i = new Intent(this, DetailsActivity.class);
        i.putExtra("thread_id", threadId);
        i.putExtra("address", Util.joinAddrs(recipients));
        startActivityForResult(i, REQ_DETAILS);
    }

    private void headerMenu() {
        Sheet s = new Sheet(this, null);
        s.item(getString(R.string.details), Icon.INFO, false, this::openDetails);
        if (recipients.size() == 1) s.item(getString(R.string.contact), Icon.PERSON, false, this::openContactOrDetails);
        s.item(getString(R.string.favorites), Icon.STAR, false, () -> startActivity(new Intent(this, FavoritesActivity.class)));
        s.item(getString(R.string.select), Icon.CHECK, false, () -> setSelecting(true));
        s.show();
    }

    // ====================================================================== selection

    private void setSelecting(boolean on) {
        selecting = on;
        if (!on) selectedKeys.clear();
        selectBar.setVisibility(on ? View.VISIBLE : View.GONE);
        composer.setVisibility(on ? View.GONE : View.VISIBLE);
        if (on) showPanel(false);
        buildSelectBar();
        refreshHeader();
        adapter.notifyDataSetChanged();
    }

    private void toggleSelect(Repo.Msg m) {
        if (!selectedKeys.remove(m.key)) selectedKeys.add(m.key);
        buildSelectBar();
        refreshHeader();
        adapter.notifyDataSetChanged();
    }

    private void buildSelectBar() {
        selectBar.removeAllViews();
        final List<Repo.Msg> sel = selectedMsgs();
        boolean en = !sel.isEmpty();
        boolean allFav = en;
        for (Repo.Msg m : sel) allFav &= m.fav;
        final boolean unfav = allFav;
        barItem(Icon.COPY, getString(R.string.copy), en, () -> {
            StringBuilder b = new StringBuilder();
            for (Repo.Msg m : sel) if (!m.body.isEmpty()) { if (b.length() > 0) b.append("\n"); b.append(m.body); }
            copyText(b.toString());
            setSelecting(false);
        });
        barItem(Icon.FORWARD, getString(R.string.forward), en, this::forwardSelected);
        barItem(unfav ? Icon.STAR_FILLED : Icon.STAR, getString(unfav ? R.string.unfavorite : R.string.favorite), en, () -> {
            setFavorite(sel, !unfav);
            setSelecting(false);
        });
        barItem(Icon.TRASH, getString(R.string.delete), en, this::deleteSelected);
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
        b.addView(t);
        b.setAlpha(enabled ? 1f : 0.35f);
        b.setEnabled(enabled);
        b.setOnClickListener(v -> r.run());
        selectBar.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private List<Repo.Msg> selectedMsgs() {
        List<Repo.Msg> l = new ArrayList<>();
        for (Repo.Msg m : raw) if (selectedKeys.contains(m.key)) l.add(m);
        return l;
    }

    private void deleteSelected() {
        final List<Repo.Msg> l = selectedMsgs();
        if (l.isEmpty()) return;
        confirmDelete(l);
    }

    private void confirmDelete(final List<Repo.Msg> l) {
        if (!Util.isDefault(this)) { showNotDefault(); return; }
        Sheet.confirm(this, getResources().getQuantityString(R.plurals.delete_msgs_q, l.size(), l.size()),
                getString(R.string.delete_conv_msg), getString(R.string.delete), true, () -> {
                    final List<String> rec = new ArrayList<>(recipients);
                    final Context app = getApplicationContext();
                    Set<String> keys = new HashSet<>();
                    for (Repo.Msg m : l) keys.add(m.key);
                    for (int i = raw.size() - 1; i >= 0; i--) if (keys.contains(raw.get(i).key)) raw.remove(i);
                    rebuildRows();
                    adapter.notifyDataSetChanged();
                    if (selecting) setSelecting(false);
                    Util.IO.execute(() -> { Repo.softDelete(app, l, rec); Util.MAIN.post(() -> load(false)); });
                });
    }

    private void forwardSelected() {
        List<Repo.Msg> l = selectedMsgs();
        if (l.isEmpty()) return;
        StringBuilder b = new StringBuilder();
        for (Repo.Msg m : l) if (!m.body.isEmpty()) { if (b.length() > 0) b.append("\n"); b.append(m.body); }
        Repo.Msg withImage = null;
        for (Repo.Msg m : l) if (!m.images.isEmpty()) { withImage = m; break; }
        setSelecting(false);
        forward(b.toString(), withImage);
    }

    private void forward(final String text, final Repo.Msg imageMsg) {
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            String path = null;
            if (imageMsg != null && !imageMsg.images.isEmpty()) {
                byte[] d = ImageUtil.readUri(app, Uri.parse("content://mms/part/" + imageMsg.images.get(0)));
                if (d != null) {
                    File f = new File(MmsFileProvider.dir(app, "share"), "fwd_" + System.currentTimeMillis() + ".jpg");
                    try (FileOutputStream fo = new FileOutputStream(f)) { fo.write(d); path = f.getPath(); } catch (Exception ignored) { }
                }
            }
            final String fp = path;
            Util.MAIN.post(() -> {
                if (isFinishing()) return;
                Intent i = new Intent(this, ChatActivity.class);
                i.putExtra("forward_text", text);
                if (fp != null) i.putExtra("forward_image", fp);
                startActivity(i);
            });
        });
    }

    // ====================================================================== message actions

    private void copyText(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("message", s));
        if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private void copyCode(final Repo.Msg m) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("code", m.code));
        final boolean del = Util.prefs(this).getBoolean("delete_codes", false) && Util.isDefault(this);
        Toast.makeText(this, del ? R.string.code_copied_deleted : R.string.code_copied, Toast.LENGTH_SHORT).show();
        if (del) {
            final List<String> rec = new ArrayList<>(recipients);
            final Context app = getApplicationContext();
            final List<Repo.Msg> l = new ArrayList<>();
            l.add(m);
            Util.MAIN.postDelayed(() -> Util.IO.execute(() -> { Repo.softDelete(app, l, rec); Util.MAIN.post(() -> load(false)); }), 1500);
        }
    }

    private void setFavorite(final List<Repo.Msg> l, final boolean on) {
        final Context app = getApplicationContext();
        final long tid = threadId;
        final String conv = Util.joinAddrs(recipients);
        for (Repo.Msg m : l) m.fav = on;
        adapter.notifyDataSetChanged();
        Toast.makeText(this, on ? R.string.added_favorite : R.string.removed_favorite, Toast.LENGTH_SHORT).show();
        Util.IO.execute(() -> {
            for (Repo.Msg m : l) {
                if (on) {
                    AppDb.Fav f = new AppDb.Fav();
                    f.key = m.key; f.threadId = tid; f.address = m.out || m.sender == null ? conv : m.sender;
                    f.body = m.body.isEmpty() && !m.images.isEmpty() ? "\uD83D\uDCF7 " + app.getString(R.string.photo) : m.body;
                    f.date = m.date; f.out = m.out;
                    AppDb.get(app).addFavorite(f);
                } else AppDb.get(app).removeFavorite(m.key);
            }
        });
    }

    private void resend(final Repo.Msg m) {
        if (!Util.isDefault(this)) { showNotDefault(); return; }
        final Context app = getApplicationContext();
        final String addr = m.sender != null ? m.sender : (recipients.isEmpty() ? null : recipients.get(0));
        final int sub = m.subId >= 0 ? m.subId : subId;
        Util.IO.execute(() -> {
            if (m.mms) SmsSender.retryMms(app, m.uri(), sub);
            else if (addr != null) SmsSender.retrySms(app, m.uri(), addr, m.body, sub);
            Util.MAIN.post(() -> load(true));
        });
    }

    private void selectTextDialog(Repo.Msg m) {
        startActivity(new Intent(this, SelectTextActivity.class).putExtra("text", m.body));
    }

    private void detailsDialog(Repo.Msg m) {
        StringBuilder b = new StringBuilder();
        b.append(getString(R.string.d_type)).append(": ").append(m.mms ? "MMS" : "SMS").append('\n');
        String who = m.out ? Util.cachedGroupName(recipients) : Util.cachedName(m.sender != null ? m.sender : (recipients.isEmpty() ? "" : recipients.get(0)));
        String num = m.out ? "" : Util.pretty(m.sender != null ? m.sender : (recipients.isEmpty() ? "" : recipients.get(0)));
        b.append(getString(m.out ? R.string.d_to : R.string.d_from)).append(": ").append(who);
        if (!num.isEmpty() && !num.equals(who)) b.append(" (").append(num).append(')');
        b.append('\n');
        if (m.out) b.append(getString(R.string.d_sent)).append(": ").append(Util.fmt("yyyy/MM/dd HH:mm:ss", m.date)).append('\n');
        else {
            if (m.dateSent > 0) b.append(getString(R.string.d_sent)).append(": ").append(Util.fmt("yyyy/MM/dd HH:mm:ss", m.dateSent)).append('\n');
            b.append(getString(R.string.d_received)).append(": ").append(Util.fmt("yyyy/MM/dd HH:mm:ss", m.date)).append('\n');
        }
        int slot = Util.simSlot(sims, m.subId);
        if (slot > 0) b.append(getString(R.string.d_sim)).append(": ").append(getString(R.string.sim_n, slot)).append('\n');
        if (m.out) {
            int st = m.status == Repo.ST_DELIVERED ? R.string.delivered : m.status == Repo.ST_SENDING ? R.string.sending
                    : m.status == Repo.ST_FAILED || m.status == Repo.ST_DELIVERY_FAILED ? R.string.not_delivered : R.string.sent;
            b.append(getString(R.string.d_status)).append(": ").append(getString(st)).append('\n');
        }
        if (!m.mms && !m.body.isEmpty()) {
            int[] r = SmsMessage.calculateLength(m.body, false);
            b.append(getString(R.string.d_parts)).append(": ").append(String.format(Locale.getDefault(), "%d", r[0]));
        }
        TextView t = Ui.text(this, 15, Ui.label(this), false);
        t.setText(b.toString().trim());
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(this, 24), Ui.dp(this, 4), Ui.dp(this, 24), Ui.dp(this, 8));
        new Sheet(this, getString(R.string.details)).view(t).button(getString(R.string.ok), true, false, null).show();
    }

    private void showMessageMenu(final Repo.Msg m) {
        Sheet s = new Sheet(this, null);
        if (m.code != null) s.item(getString(R.string.copy_code, m.code), Icon.COPY, false, () -> copyCode(m));
        if (!m.body.isEmpty()) s.item(getString(R.string.copy), Icon.COPY, false, () -> copyText(m.body));
        if (!m.body.isEmpty()) s.item(getString(R.string.copy_part), Icon.TEXT_SELECT, false, () -> selectTextDialog(m));
        s.item(getString(R.string.forward), Icon.FORWARD, false, () -> forward(m.body, m));
        List<Repo.Msg> one = new ArrayList<>();
        one.add(m);
        s.item(getString(m.fav ? R.string.unfavorite : R.string.favorite), m.fav ? Icon.STAR_FILLED : Icon.STAR, false, () -> setFavorite(one, !m.fav));
        if (m.out && (m.status == Repo.ST_FAILED || m.status == Repo.ST_DELIVERY_FAILED))
            s.item(getString(R.string.resend), Icon.SEND, false, () -> resend(m));
        s.item(getString(R.string.details), Icon.INFO, false, () -> detailsDialog(m));
        s.item(getString(R.string.multi_select), Icon.CHECK, false, () -> {
            selectedKeys.clear();
            selectedKeys.add(m.key);
            setSelecting(true);
        });
        s.item(getString(R.string.delete), Icon.TRASH, true, () -> confirmDelete(one));
        s.show();
    }

    /** Downloads an MMS that another app left as a notification (m_type 130) and replaces the placeholder. */
    private void downloadPlaceholder(final Repo.Msg m) {
        if (!Util.isDefault(this)) { showNotDefault(); return; }
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show();
        final Context app = getApplicationContext();
        Util.IO.execute(() -> {
            try (Cursor c = app.getContentResolver().query(m.uri(), new String[]{"ct_l", "tr_id", "sub_id"}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(0) != null) {
                    String from = m.sender != null ? m.sender : (recipients.isEmpty() ? null : recipients.get(0));
                    SmsSender.downloadMms(app, c.getString(0), c.getString(1), c.isNull(2) ? -1 : c.getInt(2), from, m.id);
                }
            } catch (Exception ignored) { }
        });
    }

    // ====================================================================== adapter

    private static boolean emojiOnly(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.isEmpty() || t.length() > 12) return false;
        int count = 0;
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0x200D || cp == 0xFE0F || (cp >= 0x1F3FB && cp <= 0x1F3FF)) continue;
            if (Character.isLetterOrDigit(cp) || Character.isWhitespace(cp) || cp < 0x2100) return false;
            count++;
        }
        return count > 0 && count <= 3;
    }

    private boolean sameSender(Repo.Msg a, Repo.Msg b) {
        if (a.out != b.out) return false;
        if (a.out || !isGroup()) return true;
        return Util.norm(a.sender).equals(Util.norm(b.sender));
    }

    private static final long GAP_HEADER = 10 * 60 * 1000L, GAP_GROUP = 3 * 60 * 1000L;

    class MsgAdapter extends BaseAdapter {
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public int getViewTypeCount() { return 2; }
        public int getItemViewType(int i) { return rows.get(i) instanceof Repo.Msg ? 0 : 1; }
        public boolean areAllItemsEnabled() { return false; }
        public boolean isEnabled(int i) { return false; }

        public View getView(int pos, View convert, ViewGroup parent) {
            Object o = rows.get(pos);
            if (o instanceof AppDb.Scheduled) {
                SchedRow r = convert instanceof SchedRow ? (SchedRow) convert : new SchedRow();
                r.bind((AppDb.Scheduled) o);
                return r;
            }
            Repo.Msg m = (Repo.Msg) o;
            Repo.Msg prev = null, next = null;
            if (pos > 0 && rows.get(pos - 1) instanceof Repo.Msg) prev = (Repo.Msg) rows.get(pos - 1);
            if (pos + 1 < rows.size() && rows.get(pos + 1) instanceof Repo.Msg) next = (Repo.Msg) rows.get(pos + 1);
            MsgRow r = convert instanceof MsgRow ? (MsgRow) convert : new MsgRow();
            r.bind(m, prev, next);
            return r;
        }
    }

    class MsgRow extends LinearLayout {
        final LinearLayout col, bubbleLine;
        final TextView timeHeader, senderName, bubble, badge, chip, status, errorIcon;
        final FrameLayout area, bubbleWrap;
        final ImageView check;
        final LinearLayout images;
        final BubbleDrawable bd;
        Repo.Msg msg;

        MsgRow() {
            super(ChatActivity.this);
            Context c = getContext();
            setOrientation(VERTICAL);
            timeHeader = Ui.text(c, 12, Ui.secondary(c), false);
            timeHeader.setGravity(Gravity.CENTER);
            timeHeader.setPadding(0, Ui.dp(c, 16), 0, Ui.dp(c, 8));
            addView(timeHeader, new LayoutParams(-1, -2));
            senderName = Ui.text(c, 12, Ui.secondary(c), false);
            senderName.setPadding(Ui.dp(c, 20), Ui.dp(c, 4), Ui.dp(c, 20), Ui.dp(c, 2));
            senderName.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            addView(senderName, new LayoutParams(-1, -2));

            LinearLayout line = new LinearLayout(c);
            line.setGravity(Gravity.CENTER_VERTICAL);
            check = new ImageView(c);
            check.setScaleType(ImageView.ScaleType.CENTER);
            LayoutParams ckl = new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24));
            ckl.setMarginStart(Ui.dp(c, 16));
            line.addView(check, ckl);
            area = new FrameLayout(c);
            line.addView(area, new LayoutParams(0, -2, 1));
            addView(line, new LayoutParams(-1, -2));

            col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            area.addView(col, new FrameLayout.LayoutParams(-2, -2));

            images = new LinearLayout(c);
            images.setOrientation(VERTICAL);
            col.addView(images, new LayoutParams(-2, -2));

            bubbleLine = new LinearLayout(c);
            bubbleLine.setGravity(Gravity.CENTER_VERTICAL);
            bubbleWrap = new FrameLayout(c);
            bubble = new TextView(c);
            bubble.setTextSize(16 * fs);
            bubble.setMaxWidth(bubbleMax);
            bubble.setLineSpacing(0, 1.08f);
            bubble.setMovementMethod(LinkMovementMethod.getInstance());
            bd = new BubbleDrawable(c, 0);
            bubble.setBackground(bd);
            bubbleWrap.addView(bubble, new FrameLayout.LayoutParams(-2, -2));
            badge = new TextView(c);
            badge.setTextSize(12);
            badge.setGravity(Gravity.CENTER);
            badge.setPadding(Ui.dp(c, 6), Ui.dp(c, 1), Ui.dp(c, 6), Ui.dp(c, 2));
            bubbleWrap.addView(badge, new FrameLayout.LayoutParams(-2, -2));
            errorIcon = Ui.text(c, 13, Color.WHITE, true);
            errorIcon.setText("!");
            errorIcon.setGravity(Gravity.CENTER);
            errorIcon.setBackground(Ui.circle(Ui.red(c)));
            bubbleLine.addView(bubbleWrap, new LayoutParams(-2, -2));
            LayoutParams el = new LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20));
            el.setMarginStart(Ui.dp(c, 6));
            el.setMarginEnd(Ui.dp(c, 6));
            bubbleLine.addView(errorIcon, el);
            col.addView(bubbleLine, new LayoutParams(-2, -2));

            chip = Ui.text(c, 13, Ui.blue(c), true);
            chip.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), Ui.dp(c, 6));
            chip.setCompoundDrawablesRelativeWithIntrinsicBounds(new Icon(c, Icon.COPY, Ui.blue(c), 14), null, null, null);
            chip.setCompoundDrawablePadding(Ui.dp(c, 6));
            chip.setBackground(Ui.pressable(c, Ui.fill(c), Ui.dp(c, 16)));
            LayoutParams chl = new LayoutParams(-2, -2);
            chl.setMargins(0, Ui.dp(c, 6), 0, 0);
            col.addView(chip, chl);

            status = Ui.text(c, 11, Ui.secondary(c), false);
            status.setPadding(Ui.dp(c, 4), Ui.dp(c, 3), Ui.dp(c, 4), 0);
            col.addView(status, new LayoutParams(-2, -2));

            setOnClickListener(v -> { if (selecting && msg != null) toggleSelect(msg); });
            bubble.setOnClickListener(v -> {
                if (msg == null) return;
                if (selecting) toggleSelect(msg);
                else if (msg.notDownloaded) downloadPlaceholder(msg);
            });
            bubble.setOnLongClickListener(v -> { if (msg != null && !selecting) showMessageMenu(msg); return true; });
            errorIcon.setOnClickListener(v -> { if (msg != null) resend(msg); });
            chip.setOnClickListener(v -> { if (msg != null && msg.code != null) copyCode(msg); });
        }

        void bind(Repo.Msg m, Repo.Msg prev, Repo.Msg next) {
            msg = m;
            Context c = getContext();
            boolean rtl = Ui.rtl(c);
            boolean showTime = prev == null || m.date - prev.date > GAP_HEADER || !sameDay(prev.date, m.date);
            boolean nextHasHeader = next != null && (next.date - m.date > GAP_HEADER || !sameDay(m.date, next.date));
            boolean contPrev = !showTime && prev != null && sameSender(prev, m) && m.date - prev.date < GAP_GROUP;
            boolean contNext = next != null && !nextHasHeader && sameSender(m, next) && next.date - m.date < GAP_GROUP;

            timeHeader.setVisibility(showTime ? VISIBLE : GONE);
            if (showTime) timeHeader.setText(Util.headerDate(c, m.date));

            boolean showName = isGroup() && !m.out && !contPrev && m.sender != null;
            senderName.setVisibility(showName ? VISIBLE : GONE);
            if (showName) senderName.setText(Util.cachedName(m.sender));

            check.setVisibility(selecting ? VISIBLE : GONE);
            if (selecting) {
                boolean sel = selectedKeys.contains(m.key);
                GradientDrawable g = Ui.circle(sel ? Ui.blue(c) : Color.TRANSPARENT);
                if (!sel) g.setStroke(Ui.dp(c, 1.5f), Ui.tertiary(c));
                check.setBackground(g);
                check.setImageDrawable(sel ? new Icon(c, Icon.CHECK, Ui.onAccent(c), 14) : null);
            }

            int side = Ui.dp(c, 16);
            FrameLayout.LayoutParams colLp = (FrameLayout.LayoutParams) col.getLayoutParams();
            colLp.gravity = (m.out ? Gravity.END : Gravity.START) | Gravity.TOP;
            colLp.setMarginStart(side);
            colLp.setMarginEnd(side);
            colLp.bottomMargin = contNext ? Ui.dp(c, 3) : Ui.dp(c, 10);
            col.setLayoutParams(colLp);
            col.setGravity(m.out ? Gravity.END : Gravity.START);

            // images
            images.removeAllViews();
            for (final Long pid : m.images) images.addView(imageView(pid, m));

            // text bubble
            boolean hasText = !m.body.isEmpty() || m.subject != null || m.notDownloaded;
            bubbleWrap.setVisibility(hasText ? VISIBLE : GONE);
            boolean physicalRight = m.out != rtl;
            if (hasText) {
                boolean big = m.subject == null && emojiOnly(m.body);
                CharSequence txt;
                if (m.notDownloaded) txt = getString(R.string.mms_not_downloaded);
                else if (m.subject != null) {
                    SpannableStringBuilder sb = new SpannableStringBuilder(m.subject);
                    sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    if (!m.body.isEmpty()) sb.append("\n").append(m.body);
                    txt = sb;
                } else txt = m.body;
                bubble.setText(txt); // alignment follows the text's own direction (Persian right, English left)
                if (!big && !m.notDownloaded) {
                    try { Linkify.addLinks(bubble, Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES | Linkify.PHONE_NUMBERS); } catch (Exception ignored) { }
                }
                int onOut = Ui.onBubble(c);
                bubble.setTextColor(m.out && !big ? onOut : Ui.label(c));
                bubble.setLinkTextColor(m.out && !big ? onOut : Ui.blue(c));
                bubble.setHighlightColor(Ui.highlight(c));
                if (big) {
                    bubble.setTextSize(42);
                    bubble.setBackground(null);
                    bubble.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
                } else {
                    bubble.setTextSize(16 * fs);
                    bubble.setBackground(bd);
                    int col0 = m.out ? Ui.accent(c) : Ui.incoming(c);
                    if (flashKey != null && flashKey.equals(m.key)) {
                        col0 = Ui.orange(c);
                        bubble.setTextColor(Ui.onColor(col0));
                        bubble.setLinkTextColor(Ui.onColor(col0));
                    }
                    bd.set(col0, physicalRight, contPrev, contNext, false);
                    bubble.setPadding(Ui.dp(c, 15), Ui.dp(c, 10), Ui.dp(c, 15), Ui.dp(c, 10));
                }
            }

            // reactions received from iPhones / Google Messages (shown as a small badge)
            FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) bubble.getLayoutParams();
            FrameLayout.LayoutParams gl = (FrameLayout.LayoutParams) badge.getLayoutParams();
            if (!m.reactions.isEmpty() && hasText) {
                StringBuilder sb = new StringBuilder();
                for (Repo.Reaction r : m.reactions) if (sb.length() < 12) sb.append(r.emoji);
                badge.setText(sb.toString());
                GradientDrawable g = Ui.round(Ui.incoming(c), Ui.dp(c, 12));
                g.setStroke(Ui.dp(c, 2), Ui.bg(c));
                badge.setBackground(g);
                badge.setVisibility(VISIBLE);
                bl.topMargin = Ui.dp(c, 16);
                gl.gravity = Gravity.TOP | (m.out ? Gravity.START : Gravity.END);
            } else {
                badge.setVisibility(GONE);
                bl.topMargin = 0;
            }
            bubble.setLayoutParams(bl);
            badge.setLayoutParams(gl);

            // failure icon sits on the inner side of outgoing bubbles
            boolean failed = m.status == Repo.ST_FAILED || m.status == Repo.ST_DELIVERY_FAILED;
            errorIcon.setVisibility(failed ? VISIBLE : GONE);
            bubbleLine.removeView(errorIcon);
            if (m.out) bubbleLine.addView(errorIcon, 0); else bubbleLine.addView(errorIcon);

            // verification code chip
            boolean showChip = m.code != null && !m.out;
            chip.setVisibility(showChip ? VISIBLE : GONE);
            if (showChip) chip.setText(getString(R.string.copy_code, m.code));

            // status / time line under the last bubble of a run (Xiaomi style)
            SpannableStringBuilder st = new SpannableStringBuilder();
            int stColor = Ui.secondary(c);
            status.setContentDescription(null);
            if (!contNext) st.append(Util.time(m.date));
            if (m.out) {
                String s = null;
                if (failed) { s = getString(R.string.not_delivered); stColor = Ui.red(c); }
                else if (m.status == Repo.ST_SENDING) s = getString(R.string.sending);
                else if (m.status == Repo.ST_DELIVERED) {
                    // delivered: a double tick on every delivered message, not only the last one
                    if (st.length() > 0) st.append("  ");
                    int a = st.length();
                    st.append("\u2713\u2713");
                    st.setSpan(new android.text.style.ForegroundColorSpan(Ui.green(c)), a, st.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    st.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), a, st.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    status.setContentDescription(getString(R.string.delivered));
                }
                else if (m.key.equals(lastOutKey)) s = getString(R.string.sent);
                if (s != null) { if (st.length() > 0) st.append("  "); st.append(s); }
            }
            if (sims.size() >= 2 && !contNext && m.subId >= 0) {
                int slot = Util.simSlot(sims, m.subId);
                if (slot > 0) { if (st.length() > 0) st.append(" \u00B7 "); st.append(getString(R.string.sim_n, slot)); }
            }
            if (m.fav) { if (st.length() > 0) st.append("  "); st.append('\u2605'); }
            if (!m.reactions.isEmpty() && !hasText) {
                for (Repo.Reaction r : m.reactions) st.append(' ').append(r.emoji);
            }
            status.setVisibility(st.length() > 0 ? VISIBLE : GONE);
            status.setText(st);
            status.setTextColor(stColor);
        }

        private View imageView(final long pid, final Repo.Msg m) {
            final ImageView iv = new ImageView(getContext());
            iv.setAdjustViewBounds(true);
            iv.setMaxWidth(Ui.dp(getContext(), 240));
            iv.setMaxHeight(Ui.dp(getContext(), 320));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            roundClip(iv, Ui.dp(getContext(), 16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, Ui.dp(getContext(), 2), 0, Ui.dp(getContext(), 2));
            iv.setLayoutParams(lp);
            final String key = "part:" + pid;
            Bitmap b = Util.BITMAPS.get(key);
            if (b != null) iv.setImageBitmap(b);
            else {
                iv.setImageDrawable(new ColorDrawable(Ui.incoming(getContext())));
                iv.setMinimumWidth(Ui.dp(getContext(), 200));
                iv.setMinimumHeight(Ui.dp(getContext(), 150));
                final Context app = getApplicationContext();
                Util.IMG.execute(() -> {
                    final Bitmap bmp = ImageUtil.decode(app, Uri.parse("content://mms/part/" + pid), 900);
                    if (bmp == null) return;
                    Util.BITMAPS.put(key, bmp);
                    Util.MAIN.post(() -> {
                        if (iv.getParent() != null && msg == m) {
                            iv.setMinimumWidth(0);
                            iv.setMinimumHeight(0);
                            iv.setImageBitmap(bmp);
                        }
                    });
                });
            }
            iv.setOnClickListener(v -> {
                if (selecting) { toggleSelect(m); return; }
                startActivity(new Intent(ChatActivity.this, ImageViewerActivity.class).putExtra("uri", "content://mms/part/" + pid));
            });
            iv.setOnLongClickListener(v -> { if (!selecting) showMessageMenu(m); return true; });
            return iv;
        }
    }

    private static boolean sameDay(long a, long b) {
        java.util.Calendar x = java.util.Calendar.getInstance(), y = java.util.Calendar.getInstance();
        x.setTimeInMillis(a);
        y.setTimeInMillis(b);
        return x.get(java.util.Calendar.YEAR) == y.get(java.util.Calendar.YEAR) && x.get(java.util.Calendar.DAY_OF_YEAR) == y.get(java.util.Calendar.DAY_OF_YEAR);
    }

    class SchedRow extends LinearLayout {
        final TextView body, label;
        AppDb.Scheduled s;

        SchedRow() {
            super(ChatActivity.this);
            Context c = getContext();
            setOrientation(VERTICAL);
            setGravity(Gravity.END);
            setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 8));
            body = Ui.text(c, 16 * fs, Ui.label(c), false);
            body.setMaxWidth(bubbleMax);
            body.setPadding(Ui.dp(c, 14), Ui.dp(c, 9), Ui.dp(c, 14), Ui.dp(c, 9));
            body.setBackground(new BubbleDrawable(c, 0).set(Ui.accent(c), !Ui.rtl(c), false, false, true));
            addView(body);
            label = Ui.text(c, 11, Ui.blue(c), false);
            label.setCompoundDrawablesRelativeWithIntrinsicBounds(new Icon(c, Icon.CLOCK, Ui.blue(c), 12), null, null, null);
            label.setCompoundDrawablePadding(Ui.dp(c, 4));
            label.setPadding(Ui.dp(c, 4), Ui.dp(c, 3), Ui.dp(c, 4), 0);
            addView(label);
            setOnClickListener(v -> { if (s != null) scheduledMenu(s); });
            body.setOnClickListener(v -> { if (s != null) scheduledMenu(s); });
        }

        void bind(AppDb.Scheduled x) {
            s = x;
            String sim = "";
            if (sims.size() >= 2) { int slot = Util.simSlot(sims, x.subId); if (slot > 0) sim = " \u00B7 " + getString(R.string.sim_n, slot); }
            label.setText(getString(R.string.send_later_at, Util.scheduleDate(getContext(), x.at)) + sim);
            String t = x.body == null ? "" : x.body;
            if (x.image != null) t = "\uD83D\uDCF7 " + getString(R.string.photo) + (t.isEmpty() ? "" : "\n" + t);
            body.setText(t);
        }
    }

    // ====================================================================== contacts autocomplete

    class ContactAdapter extends BaseAdapter implements Filterable {
        private List<String[]> data = new ArrayList<>(); // {name, number}

        public int getCount() { return data.size(); }
        public String[] getItem(int i) { return data.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout l;
            if (convert instanceof LinearLayout) l = (LinearLayout) convert;
            else {
                l = new LinearLayout(ChatActivity.this);
                l.setOrientation(LinearLayout.VERTICAL);
                l.setPadding(Ui.dp(ChatActivity.this, 20), Ui.dp(ChatActivity.this, 10), Ui.dp(ChatActivity.this, 20), Ui.dp(ChatActivity.this, 10));
                l.addView(Ui.text(ChatActivity.this, 16, Ui.label(ChatActivity.this), true));
                l.addView(Ui.text(ChatActivity.this, 13, Ui.secondary(ChatActivity.this), false));
            }
            String[] e = data.get(pos);
            ((TextView) l.getChildAt(0)).setText(e[0]);
            ((TextView) l.getChildAt(1)).setText(Util.pretty(e[1]));
            return l;
        }

        public Filter getFilter() {
            return new Filter() {
                @Override protected FilterResults performFiltering(CharSequence q) {
                    // Runs on the Filter's worker thread, never the main thread.
                    FilterResults r = new FilterResults();
                    List<String[]> out = q == null || q.length() == 0 ? new ArrayList<>()
                            : Util.searchContacts(getApplicationContext(), q.toString(), 25);
                    r.values = out;
                    r.count = out.size();
                    return r;
                }

                @SuppressWarnings("unchecked")
                @Override protected void publishResults(CharSequence q, FilterResults r) {
                    data = r.values == null ? new ArrayList<>() : (List<String[]>) r.values;
                    notifyDataSetChanged();
                }

                @Override public CharSequence convertResultToString(Object o) { return ((String[]) o)[1]; }
            };
        }
    }
}
