package com.phonebox.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** One screen of the app. */
abstract class Page {
    final Context ctx;
    final ScrollView scroll;
    final LinearLayout col;

    Page(Context c) {
        ctx = c;
        scroll = new ScrollView(c);
        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(c, 16);
        col.setPadding(p, Ui.dp(c, 4), p, p);
        scroll.addView(col);
    }

    View view() {
        return scroll;
    }

    /** s is null when the PC can't be reached. */
    void onStats(JSONObject s) {
    }

    void onClaude(JSONObject st) {
    }

    void onProcs(JSONArray p) {
    }

    void onShow() {
    }

    void tick() {
    }
}
