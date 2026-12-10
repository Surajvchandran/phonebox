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
import android.widget.SeekBar;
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
    private float lastB = -2f;   // last brightness we set (-2 = none yet), so we only change it when needed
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

        // ---- brightness: your own sliders, so the phone's auto brightness no longer decides
        LinearLayout bcard = Ui.card(h);
        LinearLayout aRow = new LinearLayout(h);
        aRow.setOrientation(LinearLayout.HORIZONTAL);
        aRow.setGravity(Gravity.CENTER_VERTICAL);
        aRow.addView(Ui.text(h, "Use the phone's auto brightness by day", 15, Theme.fg, false),
                new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        Switch autoSw = new Switch(h);
        autoSw.setChecked(prefs.getBoolean("dayAuto", false));
        autoSw.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean("dayAuto", on).apply();
            applyBrightness(isNightNow());
        });
        aRow.addView(autoSw);
        bcard.addView(aRow);
        bcard.addView(sliderRow("Day brightness", "dayB", 70));
        bcard.addView(sliderRow("Night brightness", "nightB", 2));
        col.addView(bcard, Ui.lp(h, Ui.MATCH, Ui.WRAP, 12));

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

    private LinearLayout sliderRow(final String label, final String key, int def) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, Ui.dp(ctx, 10), 0, Ui.dp(ctx, 2));
        final TextView t = Ui.text(ctx, label + "  " + prefs.getInt(key, def) + "%", 16, Theme.fg, false);
        SeekBar bar = new SeekBar(ctx);
        bar.setMax(100);
        bar.setProgress(prefs.getInt(key, def));
        try {
            bar.getProgressDrawable().setTint(Theme.accent);
            bar.getThumb().setTint(Theme.accent);
        } catch (Exception e) {
            // old phones: keep the default colours
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = Math.max(1, p);              // never 0: some phones turn the screen off at 0
                prefs.edit().putInt(key, v).apply();
                t.setText(label + "  " + v + "%");
                if (fromUser) host.setBrightness(v / 100f);   // live preview while you drag
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                lastB = -2f;                          // go back to the right brightness for this time of day
                applyBrightness(isNightNow());
            }
        });
        row.addView(t);
        row.addView(bar);
        return row;
    }

    private boolean isNight(int now) {
        int f = prefs.getInt("dimFrom", 22 * 60);
        int t = prefs.getInt("dimTo", 7 * 60);
        return f <= t ? (now >= f && now < t) : (now >= f || now < t);
    }

    private boolean isNightNow() {
        Calendar c = Calendar.getInstance();
        return isNight(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE));
    }

    /** Sets the real screen brightness for day or night (only when it changed). -1 means "let the phone decide". */
    private void applyBrightness(boolean night) {
        if (ringing) return;
        float want;
        if (night) want = prefs.getInt("nightB", 2) / 100f;
        else if (prefs.getBoolean("dayAuto", false)) want = -1f;
        else want = prefs.getInt("dayB", 70) / 100f;
        if (want != lastB) {
            host.setBrightness(want);
            lastB = want;
        }
    }

    /** Called once a second by MainActivity, whichever screen is showing. */
    @Override
    void tick() {
        Calendar cal = Calendar.getInstance();
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        clock.setText(fmt(now));
        date.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(new Date()));

        applyBrightness(isNight(now));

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
                    lastB = -2f;
                })
                .show();
        beep.run();
    }
}
