package com.phonebox.app;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

/** Job 2: running apps. Tap End twice to close one (e.g. a frozen app). */
final class BouncerPage extends Page {
    private final LinearLayout list;
    private JSONArray last;
    private String armed;

    BouncerPage(Context c) {
        super(c);
        col.addView(Ui.title(c, "Running apps"));
        list = Ui.card(c);
        col.addView(list, Ui.lp(c, Ui.MATCH, Ui.WRAP, 12));
        render();
    }

    @Override
    void onProcs(JSONArray p) {
        last = p;
        render();
    }

    private void render() {
        list.removeAllViews();
        if (last == null || last.length() == 0) {
            list.addView(Ui.text(ctx, "Loading apps from your PC...", 14, Theme.mut, false));
            return;
        }
        for (int i = 0; i < last.length(); i++) {
            final JSONObject g = last.optJSONObject(i);
            if (g == null) continue;
            final String name = g.optString("name");
            boolean frozen = g.optBoolean("frozen");
            boolean prot = g.optBoolean("protected");
            JSONArray pids = g.optJSONArray("pids");
            int n = pids == null ? 1 : pids.length();

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(ctx, 10), 0, Ui.dp(ctx, 10));

            LinearLayout left = new LinearLayout(ctx);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(Ui.text(ctx, name + (n > 1 ? "  ×" + n : ""), 16, frozen ? Theme.BAD : Theme.fg, true));
            String sub = g.optInt("mem_mb") + " MB · " + g.optDouble("cpu") + "% CPU" + (frozen ? " · not responding" : "");
            left.addView(Ui.text(ctx, sub, 12, Theme.mut, false));
            row.addView(left, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

            if (prot) {
                row.addView(Ui.text(ctx, "system", 12, Theme.mut, false));
            } else {
                final boolean isArmed = name.equals(armed);
                Button b = Ui.button(ctx, isArmed ? "Tap again to END" : "End",
                        isArmed ? Theme.BAD : Theme.line, isArmed ? 0xFF2A0606 : Theme.fg);
                b.setOnClickListener(v -> {
                    if (!isArmed) {
                        armed = name;
                        render();
                        list.postDelayed(() -> {
                            if (name.equals(armed)) {
                                armed = null;
                                render();
                            }
                        }, 4000);
                    } else {
                        armed = null;
                        render();
                        Ui.buzz(ctx, 50);
                        Api.async(() -> {
                            try {
                                Api.post("/api/kill", new JSONObject().put("name", name));
                            } catch (Exception e) {
                                // PC unreachable, ignore
                            }
                        });
                    }
                });
                row.addView(b);
            }
            list.addView(row);
            View line = new View(ctx);
            line.setBackgroundColor(Theme.line);
            list.addView(line, new LinearLayout.LayoutParams(Ui.MATCH, 1));
        }
    }
}
