package com.phonebox.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Theme, accent colour, and (optional) a different PC address. */
final class SettingsPage extends Page {
    private final MainActivity host;
    private final SharedPreferences prefs;

    SettingsPage(MainActivity h) {
        super(h);
        host = h;
        prefs = h.getSharedPreferences("pb", 0);

        col.addView(Ui.title(h, "Theme"));
        LinearLayout themeCard = Ui.card(h);
        LinearLayout themes = new LinearLayout(h);
        themes.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < Theme.NAMES.length; i++) {
            final int idx = i;
            boolean sel = i == Theme.index;
            Button b = Ui.button(h, Theme.NAMES[i], sel ? Theme.accent : Theme.line, sel ? 0xFF111111 : Theme.fg);
            b.setOnClickListener(v -> {
                prefs.edit().putInt("theme", idx).apply();
                host.recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(h, 44), 1f);
            lp.rightMargin = Ui.dp(h, 4);
            themes.addView(b, lp);
        }
        themeCard.addView(themes);
        themeCard.addView(Ui.text(h, "Accent colour", 14, Theme.mut, false), Ui.lp(h, Ui.WRAP, Ui.WRAP, 0));

        LinearLayout swatches = new LinearLayout(h);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        swatches.setPadding(0, Ui.dp(h, 8), 0, 0);
        for (int i = 0; i < Theme.ACCENTS.length; i++) {
            final int idx = i;
            View s = new View(h);
            s.setBackground(Ui.box(h, Theme.ACCENTS[i], i == Theme.accentIndex ? Theme.fg : 0, 99));
            s.setOnClickListener(v -> {
                prefs.edit().putInt("accent", idx).apply();
                host.recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(h, 40), Ui.dp(h, 40));
            lp.rightMargin = Ui.dp(h, 10);
            swatches.addView(s, lp);
        }
        themeCard.addView(swatches);
        col.addView(themeCard, Ui.lp(h, Ui.MATCH, Ui.WRAP, 12));

        col.addView(Ui.title(h, "Connection"));
        LinearLayout conn = Ui.card(h);
        conn.addView(Ui.text(h, "With the USB cable you don't need to change anything here. Only use this for Wi-Fi.", 13, Theme.mut, false));
        final EditText addr = field(h, "PC address", prefs.getString("addr", "localhost:8765"), "localhost:8765");
        final EditText token = field(h, "Token (Wi-Fi only)", prefs.getString("token", ""), "leave empty for USB");
        conn.addView(addr);
        conn.addView(token);
        Button save = Ui.button(h, "Save", Theme.accent, 0xFF111111);
        save.setOnClickListener(v -> {
            String a = addr.getText().toString().trim();
            if (a.isEmpty()) a = "localhost:8765";
            String t = token.getText().toString().trim();
            prefs.edit().putString("addr", a).putString("token", t).apply();
            Api.base = "http://" + a;
            Api.token = t;
            Toast.makeText(h, "Saved", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams sp = Ui.lp(h, Ui.MATCH, Ui.dp(h, 48), 0);
        sp.topMargin = Ui.dp(h, 12);
        conn.addView(save, sp);
        col.addView(conn, Ui.lp(h, Ui.MATCH, Ui.WRAP, 12));

        col.addView(Ui.title(h, "Auto-start"));
        LinearLayout auto = Ui.card(h);
        auto.addView(Ui.text(h, "Lets PhoneBox open by itself when the phone restarts (needs \"Display over other apps\").", 13, Theme.mut, false));
        Button ob = Ui.button(h, "Allow auto-start", Theme.line, Theme.fg);
        ob.setOnClickListener(v -> h.startActivity(
                new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + h.getPackageName()))));
        LinearLayout.LayoutParams op = Ui.lp(h, Ui.MATCH, Ui.dp(h, 48), 0);
        op.topMargin = Ui.dp(h, 12);
        auto.addView(ob, op);
        col.addView(auto, Ui.lp(h, Ui.MATCH, Ui.WRAP, 12));

        android.widget.TextView ver = Ui.text(h, "PhoneBox 2.0", 12, Theme.mut, false);
        ver.setGravity(Gravity.CENTER);
        col.addView(ver, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
    }

    private EditText field(MainActivity h, String label, String value, String hint) {
        EditText e = new EditText(h);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        e.setTextColor(Theme.fg);
        e.setHintTextColor(Theme.mut);
        e.setTextSize(15);
        e.setBackground(Ui.box(h, Theme.bg, Theme.line, 10));
        int p = Ui.dp(h, 12);
        e.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
        lp.topMargin = Ui.dp(h, 10);
        e.setLayoutParams(lp);
        e.setContentDescription(label);
        return e;
    }
}
