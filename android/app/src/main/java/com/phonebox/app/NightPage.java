package com.phonebox.app;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Job 4: bedside clock. Dims the real screen at night, rings an alarm. */
final class NightPage extends Page {
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final TextView clock, date;
    private int lastNight = -1;
    private int firedKey = -1;
    private boolean ringing = false;

    NightPage(MainActivity h) {
        super(h);
        host = h;
        prefs = h.getSharedPreferences("pb", 0);

        clock = Ui.text(h, "--:--", 72, Theme.fg, true);
        clock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, Ui.dp(h, 30), 0, 0);
        col.addView(clock, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        date = Ui.text(h, "", 15, Theme.mut, false);
        date.setGravity(Gravity.CENTER);
        col.addView(date, Ui.lp(h, Ui.MATCH, Ui.WRAP, 20));

        LinearLayout card = Ui.card(h);
        card.addView(timeRow("Dim from", "dimFrom", 22 * 60));
        card.addView(timeRow("Back to day at", "dimTo", 7 * 60));
        card.addView(timeRow("Alarm time", "alarm", 7 * 60));

        LinearLayout sRow = new LinearLayout(h);
        sRow.setOrientation(LinearLayout.HORIZONTAL);
        sRow.setGravity(Gravity.CENTER_VERTICAL);
        sRow.setPadding(0, Ui.dp(h, 8), 0, 0);
        sRow.addView(Ui.text(h, "Alarm on", 16, Theme.fg, false), new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        Switch sw = new Switch(h);
        sw.setChecked(prefs.getBoolean("alarmOn", false));
        sw.setOnCheckedChangeListener((b, on) -> prefs.edit().putBoolean("alarmOn", on).apply());
        sRow.addView(sw);
        card.addView(sRow);
        col.addView(card, Ui.lp(h, Ui.MATCH, Ui.WRAP, 12));
        col.addView(Ui.text(h, "At night the app lowers the real screen brightness. The phone stays awake while the app is open.", 12, Theme.mut, false));
    }

    private static String fmt(int mins) {
        return String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60);
    }

    private LinearLayout timeRow(String label, final String key, int def) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(ctx, 4), 0, Ui.dp(ctx, 4));
        row.addView(Ui.text(ctx, label, 16, Theme.fg, false), new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        final Button b = Ui.button(ctx, fmt(prefs.getInt(key, def)), Theme.line, Theme.fg);
        b.setOnClickListener(v -> {
            int cur = prefs.getInt(key, def);
            new TimePickerDialog(ctx, (view, hh, mm) -> {
                prefs.edit().putInt(key, hh * 60 + mm).apply();
                b.setText(fmt(hh * 60 + mm));
            }, cur / 60, cur % 60, true).show();
        });
        row.addView(b);
        return row;
    }

    /** Called once a second by MainActivity, whichever screen is showing. */
    @Override
    void tick() {
        Calendar cal = Calendar.getInstance();
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        clock.setText(fmt(now));
        date.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(new Date()));

        int f = prefs.getInt("dimFrom", 22 * 60);
        int t = prefs.getInt("dimTo", 7 * 60);
        boolean night = f <= t ? (now >= f && now < t) : (now >= f || now < t);
        int n = night ? 1 : 0;
        if (n != lastNight && !ringing) {
            host.setBrightness(night ? 0.01f : -1f);
            lastNight = n;
        }

        int key = cal.get(Calendar.DAY_OF_YEAR) * 1440 + now;
        if (prefs.getBoolean("alarmOn", false) && now == prefs.getInt("alarm", 7 * 60) && key != firedKey) {
            firedKey = key;
            ring();
        }
    }

    private void ring() {
        if (ringing) return;
        ringing = true;
        host.setBrightness(1f);
        final Handler h = new Handler(Looper.getMainLooper());
        final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
        final Runnable beep = new Runnable() {
            @Override
            public void run() {
                if (!ringing) return;
                tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 500);
                Ui.buzz(ctx, 400);
                h.postDelayed(this, 1000);
            }
        };
        new AlertDialog.Builder(ctx)
                .setTitle("Wake up")
                .setMessage(fmt(prefs.getInt("alarm", 7 * 60)))
                .setCancelable(false)
                .setPositiveButton("Stop", (d, w) -> {
                    ringing = false;
                    tg.release();
                    lastNight = -1;
                })
                .show();
        beep.run();
    }
}
