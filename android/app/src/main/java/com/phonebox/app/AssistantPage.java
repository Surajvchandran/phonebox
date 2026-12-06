package com.phonebox.app;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/** Job 3: what Claude Code is doing, and Allow / Deny from the phone. */
final class AssistantPage extends Page {
    private final LinearLayout pendingBox, sessBox;
    private final Set<String> seen = new HashSet<>();
    private String sig = "";

    AssistantPage(Context c) {
        super(c);
        col.addView(Ui.title(c, "Claude Code"));
        pendingBox = new LinearLayout(c);
        pendingBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(pendingBox, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        sessBox = Ui.card(c);
        col.addView(sessBox, Ui.lp(c, Ui.MATCH, Ui.WRAP, 12));
        sessBox.addView(Ui.text(c, "No Claude Code sessions yet.\nSet up the hooks (see README) and they show up here.", 14, Theme.mut, false));
    }

    @Override
    void onClaude(JSONObject st) {
        if (st == null) return;
        JSONArray pend = st.optJSONArray("pending");
        if (pend != null) {
            for (int i = 0; i < pend.length(); i++) {
                JSONObject r = pend.optJSONObject(i);
                if (r != null && seen.add(r.optString("id"))) {
                    Ui.buzz(ctx, 300);
                    Ui.beep();
                }
            }
        }
        String s = st.toString();
        if (s.equals(sig)) return;
        sig = s;
        render(st);
    }

    private static String summary(JSONObject r) {
        JSONObject in = r.optJSONObject("input");
        if (in == null) return "";
        String t = in.optString("command", "");
        if (t.isEmpty()) t = in.optString("file_path", "");
        if (t.isEmpty()) t = in.optString("url", "");
        if (t.isEmpty()) t = in.toString();
        return t.length() > 600 ? t.substring(0, 600) : t;
    }

    private void render(JSONObject st) {
        pendingBox.removeAllViews();
        JSONArray pend = st.optJSONArray("pending");
        for (int i = 0; pend != null && i < pend.length(); i++) {
            final JSONObject r = pend.optJSONObject(i);
            if (r == null) continue;
            LinearLayout card = Ui.card(ctx);
            card.addView(Ui.text(ctx, "Claude needs a yes", 17, Theme.accent, true));
            card.addView(Ui.text(ctx, r.optString("tool") + " · " + Ui.shortPath(r.optString("cwd")), 13, Theme.mut, false));
            TextView cmd = Ui.text(ctx, summary(r), 12, Theme.fg, false);
            cmd.setTypeface(Typeface.MONOSPACE);
            cmd.setBackground(Ui.box(ctx, Theme.bg, 0, 10));
            int p = Ui.dp(ctx, 10);
            cmd.setPadding(p, p, p, p);
            card.addView(cmd, Ui.lp(ctx, Ui.MATCH, Ui.WRAP, 10));

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            Button deny = Ui.button(ctx, "Deny", 0xFF2A1A1A, Theme.BAD);
            Button allow = Ui.button(ctx, "Allow", Theme.OK, 0xFF06210F);
            final String id = r.optString("id");
            deny.setOnClickListener(v -> decide(id, "deny"));
            allow.setOnClickListener(v -> decide(id, "allow"));
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 52), 1f);
            a.rightMargin = Ui.dp(ctx, 5);
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, Ui.dp(ctx, 52), 1f);
            b.leftMargin = Ui.dp(ctx, 5);
            btns.addView(deny, a);
            btns.addView(allow, b);
            card.addView(btns);
            pendingBox.addView(card, Ui.lp(ctx, Ui.MATCH, Ui.WRAP, 12));
        }

        sessBox.removeAllViews();
        JSONArray ss = st.optJSONArray("sessions");
        if (ss == null || ss.length() == 0) {
            sessBox.addView(Ui.text(ctx, "No Claude Code sessions yet.\nSet up the hooks (see README) and they show up here.", 14, Theme.mut, false));
            return;
        }
        for (int i = 0; i < ss.length(); i++) {
            JSONObject s = ss.optJSONObject(i);
            if (s == null) continue;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(ctx, 8), 0, Ui.dp(ctx, 8));
            LinearLayout left = new LinearLayout(ctx);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(Ui.text(ctx, Ui.shortPath(s.optString("cwd")), 16, Theme.fg, true));
            left.addView(Ui.text(ctx, s.optString("detail", ""), 12, Theme.mut, false));
            row.addView(left, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            String status = s.optString("status", "idle");
            int color = "running".equals(status) ? Theme.OK : ("waiting".equals(status) ? Theme.WARN : ("done".equals(status) ? 0xFF6CB6FF : Theme.mut));
            row.addView(Ui.text(ctx, status.toUpperCase(), 11, color, true));
            sessBox.addView(row);
        }
    }

    private void decide(final String id, final String decision) {
        Ui.buzz(ctx, 40);
        Api.async(() -> {
            try {
                Api.post("/api/permission/decide", new JSONObject().put("id", id).put("decision", decision));
            } catch (Exception e) {
                // PC unreachable, ignore
            }
        });
    }
}
