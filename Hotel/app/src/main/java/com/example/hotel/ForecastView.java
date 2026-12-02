package com.example.hotel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Толымдылық болжамы: келесі күндер бойынша бағаналар (2D, Canvas).
 * 80 %-дан жоғары — жасыл (бағаны көтеруге болады), 40 %-дан төмен — сары
 * (жеңілдік керек), қалғаны — көк. Үзік сызық — 100 %.
 */
public class ForecastView extends View {

    private final float d;
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int[] values = new int[0];
    private String start = Dates.today();
    private float progress = 1f;

    public ForecastView(Context c) {
        this(c, null);
    }

    public ForecastView(Context c, AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        label.setColor(c.getColor(R.color.muted));
        label.setTextSize(10 * d);
        label.setTextAlign(Paint.Align.CENTER);
        guide.setColor(c.getColor(R.color.rule));
        guide.setStrokeWidth(d);
        guide.setPathEffect(new android.graphics.DashPathEffect(new float[]{4 * d, 4 * d}, 0));
    }

    public void setData(int[] values, String start) {
        this.values = values;
        this.start = start;
        StringBuilder sb = new StringBuilder("Толымдылық болжамы: ");
        for (int i = 0; i < values.length; i++) {
            sb.append(Dates.shortDate(Dates.addDays(start, i))).append(' ').append(values[i]).append(" %; ");
        }
        setContentDescription(sb.toString());
        if (Ui.animationsOn(getContext())) {
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(600);
            a.addUpdateListener(v -> {
                progress = (float) v.getAnimatedValue();
                invalidate();
            });
            a.start();
        } else {
            progress = 1f;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(150 * d));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (values.length == 0) {
            return;
        }
        float top = 8 * d;
        float bottom = getHeight() - 22 * d;
        float h = bottom - top;
        float slot = (float) getWidth() / values.length;
        canvas.drawLine(0, top, getWidth(), top, guide);
        for (int i = 0; i < values.length; i++) {
            int v = Math.max(0, Math.min(100, values[i]));
            float bh = Math.max(2 * d, h * v / 100f * progress);
            r.set(i * slot + slot * 0.18f, bottom - bh, (i + 1) * slot - slot * 0.18f, bottom);
            bar.setColor(getContext().getColor(v >= 80 ? R.color.stain_2
                    : v < 40 ? R.color.warm : R.color.accent));
            canvas.drawRoundRect(r, 4 * d, 4 * d, bar);
            if (i % 2 == 0 || values.length <= 10) {
                canvas.drawText(String.valueOf(Dates.dayOfMonth(Dates.addDays(start, i))),
                        r.centerX(), getHeight() - 6 * d, label);
            }
        }
    }
}
