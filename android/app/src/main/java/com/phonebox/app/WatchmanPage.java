package com.phonebox.app;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** Job 1: live heat, memory and graphics of the PC. */
final class WatchmanPage extends Page {
    private final GaugeView heat, mem, gpu;
    private final TextView detail, host;
    private boolean warned = false;

    WatchmanPage(Context c) {
        super(c);
        col.addView(Ui.title(c, "My PC"));

        LinearLayout card = Ui.card(c);
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        heat = new GaugeView(c, "Heat °C");
        mem = new GaugeView(c, "Memory");
        gpu = new GaugeView(c, "Graphics");
        for (GaugeView g : new GaugeView[]{heat, mem, gpu}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
            lp.leftMargin = Ui.dp(c, 4);
            lp.rightMargin = Ui.dp(c, 4);
            row.addView(g, lp);
        }
        card.addView(row);
        col.addView(card, Ui.lp(c, Ui.MATCH, Ui.WRAP, 12));

        LinearLayout card2 = Ui.card(c);
        detail = Ui.text(c, "Waiting for your PC...", 14, Theme.fg, false);
        detail.setGravity(Gravity.CENTER);
        card2.addView(detail, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        col.addView(card2, Ui.lp(c, Ui.MATCH, Ui.WRAP, 12));

        host = Ui.text(c, "", 13, Theme.mut, false);
        host.setGravity(Gravity.CENTER);
        col.addView(host, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
    }

    @Override
    void onStats(JSONObject s) {
        if (s == null) {
            heat.set(0f, "--");
            mem.set(0f, "--");
            gpu.set(0f, "--");
            detail.setText("Waiting for your PC...\nPlug in the USB cable and start PhoneBox on the PC.");
            host.setText("");
            return;
        }
        double h = s.isNull("heat") ? Double.NaN : s.optDouble("heat", Double.NaN);
        if (Double.isNaN(h)) heat.set(0f, "n/a");
        else heat.set((float) h, Math.round(h) + "°");

        JSONObject m = s.optJSONObject("memory");
        double memPct = m == null ? 0 : m.optDouble("percent", 0);
        mem.set((float) memPct, Math.round(memPct) + "%");

        JSONObject g = s.optJSONObject("gpu");
        if (g == null) gpu.set(0f, "n/a");
        else gpu.set((float) g.optDouble("load", 0), Math.round(g.optDouble("load", 0)) + "%");

        StringBuilder sb = new StringBuilder();
        if (m != null) sb.append("Memory ").append(m.optDouble("used_gb")).append(" / ").append(m.optDouble("total_gb")).append(" GB");
        sb.append("  ·  CPU ").append(Math.round(s.optDouble("cpu", 0))).append("%");
        if (g != null) sb.append("\nGPU ").append(Math.round(g.optDouble("temp", 0))).append("°C");
        JSONObject b = s.optJSONObject("battery");
        if (b != null) sb.append("  ·  Battery ").append(Math.round(b.optDouble("percent", 0))).append("%");
        detail.setText(sb.toString());
        host.setText(s.optString("host", ""));

        boolean hot = (!Double.isNaN(h) && h > 90) || memPct > 95;
        if (hot && !warned) Ui.buzz(ctx, 400);
        warned = hot;
    }
}
