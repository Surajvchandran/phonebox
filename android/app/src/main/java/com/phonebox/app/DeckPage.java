package com.phonebox.app;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Stream Deck style grid. The PC decides what each button does (deck.json on the PC);
 * this screen only draws the buttons and tells the PC which one was pressed.
 */
final class DeckPage extends Page {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LinearLayout pageBar, grid;
    private JSONArray pages;
    private String error = "";
    private int pageIdx = 0;

    DeckPage(Context c) {
        super(c);
        col.addView(Ui.title(c, "Deck"));
        pageBar = new LinearLayout(c);
        pageBar.setOrientation(LinearLayout.HORIZONTAL);
        col.addView(pageBar, Ui.lp(c, Ui.MATCH, Ui.WRAP, 10));
        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        col.addView(grid, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        render();
    }

    @Override
    void onShow() {
        load();
    }

    /** Ask the PC for the current buttons (so edits to deck.json show up whenever you open this tab). */
    private void load() {
        Api.async(() -> {
            try {
                Object r = Api.get("/api/deck");
                if (r instanceof JSONObject) {
                    final JSONObject o = (JSONObject) r;
                    main.post(() -> {
                        pages = o.optJSONArray("pages");
                        error = o.optString("error", "");
                        if (pages == null || pageIdx >= pages.length()) pageIdx = 0;
                        render();
                    });
                }
            } catch (Exception e) {
                main.post(() -> {
                    pages = null;
                    error = "Waiting for your PC...";
                    render();
                });
            }
        });
    }

    private static int parseColor(String s, int fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return Color.parseColor(s);
        } catch (Exception e) {
            return fallback;
        }
    }

    private void render() {
        pageBar.removeAllViews();
        grid.removeAllViews();
        if (pages == null || pages.length() == 0) {
            String msg = error.isEmpty() ? "No buttons yet." : error;
            grid.addView(Ui.text(ctx, msg, 14, Theme.mut, false));
            return;
        }
        if (pages.length() > 1) {
            for (int i = 0; i < pages.length(); i++) {
                final int idx = i;
                JSONObject pg = pages.optJSONObject(i);
                boolean sel = i == pageIdx;
                Button b = Ui.button(ctx, pg == null ? "Page" : pg.optString("name", "Page"),
                        sel ? Theme.accent : Theme.card, sel ? 0xFF111111 : Theme.fg);
                b.setOnClickListener(v -> {
                    pageIdx = idx;
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.WRAP, Ui.dp(ctx, 40));
                lp.rightMargin = Ui.dp(ctx, 8);
                pageBar.addView(b, lp);
            }
        }

        JSONObject page = pages.optJSONObject(pageIdx);
        JSONArray buttons = page == null ? null : page.optJSONArray("buttons");
        if (buttons == null || buttons.length() == 0) {
            grid.addView(Ui.text(ctx, "This page has no buttons.", 14, Theme.mut, false));
            return;
        }

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int cols = Math.max(2, Math.min(6, Math.round(screenW / (float) Ui.dp(ctx, 120))));
        int gap = Ui.dp(ctx, 8);
        int cell = (screenW - 2 * Ui.dp(ctx, 16) - gap * (cols - 1)) / cols;

        LinearLayout row = null;
        for (int i = 0; i < buttons.length(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row, Ui.lp(ctx, Ui.MATCH, Ui.WRAP, 8));
            }
            JSONObject b = buttons.optJSONObject(i);
            if (b == null) continue;
            row.addView(makeCell(b, pageIdx, i, cell), cellParams(cell, i % cols == cols - 1 ? 0 : gap));
        }
    }

    private LinearLayout.LayoutParams cellParams(int cell, int rightMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cell, (int) (cell * 0.92f));
        lp.rightMargin = rightMargin;
        return lp;
    }

    private LinearLayout makeCell(JSONObject b, final int page, final int index, int size) {
        int color = parseColor(b.optString("color", ""), Theme.card);
        boolean custom = !b.optString("color", "").isEmpty();
        LinearLayout cell = new LinearLayout(ctx);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setBackground(Ui.box(ctx, color, custom ? 0 : Theme.line, 16));
        int pad = Ui.dp(ctx, 6);
        cell.setPadding(pad, pad, pad, pad);

        int textColor = custom ? 0xFFFFFFFF : Theme.fg;
        TextView icon = Ui.text(ctx, b.optString("icon", ""), 30, textColor, false);
        icon.setGravity(Gravity.CENTER);
        TextView label = Ui.text(ctx, b.optString("label", ""), 12, textColor, true);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        cell.addView(icon);
        cell.addView(label);

        cell.setOnClickListener(v -> {
            Ui.buzz(ctx, 25);
            v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(70)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()).start();
            press(page, index);
        });
        return cell;
    }

    private void press(final int page, final int index) {
        Api.async(() -> {
            try {
                Object r = Api.post("/api/deck/press", new JSONObject().put("page", page).put("index", index));
                if (r instanceof JSONObject && !((JSONObject) r).optBoolean("ok", false)) {
                    toast(((JSONObject) r).optString("error", "Button failed"));
                }
            } catch (Exception e) {
                toast("PC not reachable");
            }
        });
    }

    private void toast(final String msg) {
        main.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show());
    }
}
