package com.opensms.mimessages;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

/** "Common phrases" (quick-reply templates), editable; inserted from the composer's "+" panel. */
public class TemplatesActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyTheme(this);
        render();
    }

    private void render() {
        final List<String> l = Util.templates(this);
        Grouped g = new Grouped(this, getString(R.string.common_phrases));
        ImageView add = new ImageView(this);
        add.setImageDrawable(new Icon(this, Icon.PLUS, Ui.label(this), 24));
        add.setScaleType(ImageView.ScaleType.CENTER);
        add.setBackground(Ui.pressable(this, Color.TRANSPARENT, Ui.dp(this, 22)));
        add.setContentDescription(getString(R.string.add_phrase));
        add.setOnClickListener(v -> Sheet.input(this, getString(R.string.add_phrase), getString(R.string.phrase_hint), null, true, t -> {
            l.add(t);
            Util.saveTemplates(this, l);
            render();
        }));
        g.barAction(add);
        g.section(null);
        if (l.isEmpty()) {
            TextView t = Ui.text(this, 15, Ui.secondary(this), false);
            t.setText(R.string.no_phrases);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
            g.custom(t);
        }
        for (int i = 0; i < l.size(); i++) {
            final int idx = i;
            TextView t = Ui.text(this, 16, Ui.label(this), false);
            t.setText(l.get(i));
            t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            Ui.ellipsize(t, 3);
            g.custom(t).setBackground(Ui.pressable(this, Color.TRANSPARENT, 0));
            ((View) t.getParent()).setOnClickListener(v -> new Sheet(this, null)
                    .item(getString(R.string.edit), Icon.COMPOSE, false, () -> Sheet.input(this, getString(R.string.edit), null, l.get(idx), true, s -> {
                        l.set(idx, s);
                        Util.saveTemplates(this, l);
                        render();
                    }))
                    .item(getString(R.string.move_up), Icon.ARROW_UP, false, () -> {
                        if (idx == 0) return;
                        String x = l.remove(idx);
                        l.add(idx - 1, x);
                        Util.saveTemplates(this, l);
                        render();
                    })
                    .item(getString(R.string.delete), Icon.TRASH, true, () -> {
                        l.remove(idx);
                        Util.saveTemplates(this, l);
                        render();
                    }).show());
        }
        g.footer(getString(R.string.phrases_info));
        setContentView(g.root);
    }
}
