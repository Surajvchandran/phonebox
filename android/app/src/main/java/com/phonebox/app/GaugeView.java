package com.phonebox.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** A round gauge: ring + big number + small label. */
final class GaugeView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final String label;
    private float pct = 0f;
    private String value = "--";
    private int color = Theme.OK;

    GaugeView(Context c, String label) {
        super(c);
        this.label = label;
        track.setStyle(Paint.Style.STROKE);
        track.setColor(Theme.line);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        num.setColor(Theme.fg);
        num.setTextAlign(Paint.Align.CENTER);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setColor(Theme.mut);
        cap.setTextAlign(Paint.Align.CENTER);
    }

    void set(float pct, String value) {
        this.pct = pct;
        this.value = value;
        this.color = pct > 85f ? Theme.BAD : (pct > 70f ? Theme.WARN : Theme.OK);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = resolveSize(Ui.dp(getContext(), 100), w);
        setMeasuredDimension(width, width + Ui.dp(getContext(), 26));
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        float sw = w * 0.09f;
        track.setStrokeWidth(sw);
        arc.setStrokeWidth(sw);
        arc.setColor(color);
        rect.set(sw, sw, w - sw, w - sw);
        c.drawArc(rect, 0f, 360f, false, track);
        float sweep = 360f * Math.max(0f, Math.min(100f, pct)) / 100f;
        c.drawArc(rect, -90f, sweep, false, arc);
        num.setTextSize(w * 0.22f);
        c.drawText(value, w / 2f, w / 2f + w * 0.08f, num);
        cap.setTextSize(Ui.dp(getContext(), 12));
        c.drawText(label.toUpperCase(), w / 2f, w + Ui.dp(getContext(), 18), cap);
    }
}
