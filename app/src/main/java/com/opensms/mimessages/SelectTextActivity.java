package com.opensms.mimessages;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Full-screen text so part of a message can be selected and copied (selection handles work reliably in an Activity, unlike in a dialog). */
public class SelectTextActivity extends Activity {
    private TextView body;
    private String text;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        text = getIntent().getStringExtra("text");
        if (text == null) { finish(); return; }
        float fs = Ui.fontScale(this);
        Ui.systemBars(this, Ui.bg(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));
        root.setFitsSystemWindows(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        ImageView close = new ImageView(this);
        close.setImageDrawable(new Icon(this, Icon.CLOSE, Ui.label(this), 22));
        close.setScaleType(ImageView.ScaleType.CENTER);
        close.setContentDescription(getString(R.string.done));
        close.setOnClickListener(v -> finish());
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView title = Ui.text(this, 19, Ui.label(this), true);
        title.setText(R.string.select_text);
        title.setPadding(Ui.dp(this, 6), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView all = Ui.text(this, 16, Ui.accent(this), false);
        all.setText(R.string.select_all);
        all.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        all.setOnClickListener(v -> selectAll());
        bar.addView(all);
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = Ui.text(this, 13, Ui.secondary(this), false);
        hint.setText(R.string.select_text_hint);
        hint.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 8));
        root.addView(hint);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        body = Ui.text(this, 19 * fs, Ui.label(this), false);
        body.setText(text);
        body.setTextIsSelectable(true);
        body.setLineSpacing(Ui.dp(this, 5), 1f);
        body.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG);
        body.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 24));
        sv.addView(body, new ScrollView.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 14));
        TextView copyAll = button(getString(R.string.copy_all), false);
        copyAll.setOnClickListener(v -> copy(text));
        TextView copySel = button(getString(R.string.copy_selected), true);
        copySel.setOnClickListener(v -> {
            int s = Math.min(body.getSelectionStart(), body.getSelectionEnd());
            int e = Math.max(body.getSelectionStart(), body.getSelectionEnd());
            if (s < 0 || e <= s) { Toast.makeText(this, R.string.select_text_hint, Toast.LENGTH_SHORT).show(); return; }
            copy(text.substring(s, Math.min(e, text.length())));
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
        lp1.setMarginEnd(Ui.dp(this, 10));
        bottom.addView(copyAll, lp1);
        bottom.addView(copySel, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private TextView button(String label, boolean primary) {
        TextView t = Ui.text(this, 16, primary ? Ui.onAccent(this) : Ui.label(this), true);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.pressable(this, primary ? Ui.accent(this) : Ui.fill(this), Ui.dp(this, 24)));
        return t;
    }

    private void selectAll() {
        CharSequence cs = body.getText();
        if (cs instanceof android.text.Spannable) android.text.Selection.setSelection((android.text.Spannable) cs, 0, cs.length());
        body.requestFocus();
    }

    private void copy(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("message", s));
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        finish();
    }
}
