package com.phonebox.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** PhoneBox: a desk companion that shows your PC's vitals. */
public class MainActivity extends Activity {
    private static final String[] TITLES = {"Watchman", "Deck", "Bouncer", "Assistant", "Night", "Settings"};
    private static final String[] ICONS = {"📟", "🎮", "🚪", "✅", "🌙", "🎨"};
    // positions in the lists above and in the pages array below
    private static final int DECK = 1, BOUNCER = 2, ASSISTANT = 3;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private Page[] pages;
    private NightPage night;
    private TextView status;
    private TextView[] tabs;
    private FrameLayout content;
    private volatile int current = 0;
    private volatile boolean running = false;

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("pb", 0);
        Theme.load(prefs);
        Api.base = "http://" + prefs.getString("addr", "localhost:8765");
        Api.token = prefs.getString("token", "");

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.bg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 6));
        TextView title = Ui.text(this, "PhoneBox", 20, Theme.accent, true);
        header.addView(title, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        status = Ui.text(this, "waiting for PC", 12, Theme.BAD, false);
        status.setBackground(Ui.box(this, Theme.card, 0, 99));
        status.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        header.addView(status);
        root.addView(header);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Theme.card);
        tabs = new TextView[TITLES.length];
        for (int i = 0; i < TITLES.length; i++) {
            final int idx = i;
            TextView t = Ui.text(this, ICONS[i] + "\n" + TITLES[i], 11, Theme.mut, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            t.setOnClickListener(v -> show(idx));
            tabs[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        }
        root.addView(bar);
        setContentView(root);

        night = new NightPage(this);
        pages = new Page[]{new WatchmanPage(this), new DeckPage(this), new BouncerPage(this), new AssistantPage(this), night, new SettingsPage(this)};
        show(Math.min(prefs.getInt("tab", 0), pages.length - 1));

        startPolling();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                night.tick();
                ui.postDelayed(this, 1000);
            }
        }, 300);
    }

    private void show(int i) {
        current = i;
        content.removeAllViews();
        content.addView(pages[i].view());
        for (int k = 0; k < tabs.length; k++) tabs[k].setTextColor(k == i ? Theme.accent : Theme.mut);
        prefs.edit().putInt("tab", i).apply();
        pages[i].onShow();
        if (i == BOUNCER) fetchProcs();
    }

    private void fetchProcs() {
        Api.async(() -> {
            try {
                Object r = Api.get("/api/procs");
                if (r instanceof JSONArray) {
                    final JSONArray a = (JSONArray) r;
                    ui.post(() -> pages[BOUNCER].onProcs(a));
                }
            } catch (Exception e) {
                // PC unreachable, try again on the next round
            }
        });
    }

    private void startPolling() {
        running = true;
        Thread t = new Thread(() -> {
            long n = 0;
            while (running) {
                if (n % 4 == 0) {
                    Object r = null;
                    try {
                        r = Api.get("/api/stats");
                    } catch (Exception e) {
                        // offline
                    }
                    final JSONObject s = (r instanceof JSONObject) ? (JSONObject) r : null;
                    ui.post(() -> gotStats(s));
                }
                if (n % 3 == 0) {
                    try {
                        Object r = Api.get("/api/claude");
                        if (r instanceof JSONObject) {
                            final JSONObject c = (JSONObject) r;
                            ui.post(() -> pages[ASSISTANT].onClaude(c));
                        }
                    } catch (Exception e) {
                        // offline
                    }
                }
                if (n % 8 == 5 && current == BOUNCER) fetchProcs();
                n++;
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void gotStats(JSONObject s) {
        boolean ok = s != null;
        status.setText(ok ? "live" : "waiting for PC");
        status.setTextColor(ok ? Theme.OK : Theme.BAD);
        for (Page p : pages) p.onStats(s);
    }

    /** 0.0 to 1.0, or -1 for the phone's normal brightness. */
    void setBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v;
        getWindow().setAttributes(lp);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    protected void onDestroy() {
        running = false;
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
