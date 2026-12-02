package com.example.hotel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Брондау күнтізбесі (2D, Canvas): жолдар — нөмірлер, бағандар — күндер.
 *
 * Қонақүй дәстүрі бойынша тұрақ жолағы келу күнінің ортасынан басталып, кету
 * күнінің ортасында бітеді: бір күні біреу кетіп, екіншісі келе алатыны көрінеді.
 * Түсі күйге байланысты: брондалған — көк, тұрып жатыр — жасыл, шықты — сұр.
 * Төленбеген қалдығы бар тұрақтың соңында сары нүкте.
 *
 * Басу: жолақ — тұрақты ашу; бос ұяшық — сол күнге брондау.
 * Көлденең сырғыту — келесі/алдыңғы кезең.
 */
public class TimelineView extends View {

    public interface Listener {
        void onBookingClick(Booking b);

        void onEmptyClick(Room room, String day);

        void onSwipe(int direction);
    }

    private final float d;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textMuted = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final GestureDetector gestures;

    private List<Room> rooms = new ArrayList<>();
    private List<Booking> bookings = new ArrayList<>();
    private final List<RectF> barRects = new ArrayList<>();
    private final List<Booking> barBookings = new ArrayList<>();
    private String start = Dates.today();
    private int days = 14;
    private boolean showLabels = true;
    private Listener listener;

    private final float labelW;
    private final float headerH;
    private final float rowH;

    public TimelineView(Context context) {
        this(context, null);
    }

    public TimelineView(Context context, AttributeSet attrs) {
        super(context, attrs);
        d = getResources().getDisplayMetrics().density;
        labelW = 58 * d;
        headerH = 44 * d;
        rowH = 46 * d;

        text.setColor(context.getColor(R.color.ink));
        text.setTextSize(14 * d);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textMuted.setColor(context.getColor(R.color.muted));
        textMuted.setTextSize(10.5f * d);
        textMuted.setTextAlign(Paint.Align.CENTER);
        barText.setColor(context.getColor(R.color.white));
        barText.setTextSize(11.5f * d);
        barText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        line.setStrokeWidth(d);
        num.setTextSize(14 * d);
        num.setTextAlign(Paint.Align.CENTER);
        num.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                handleTap(e.getX(), e.getY());
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || listener == null) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dx) > 80 * d && Math.abs(dx) > Math.abs(e2.getY() - e1.getY())) {
                    listener.onSwipe(dx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });
        setContentDescription("Брондау күнтізбесі");
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setShowLabels(boolean show) {
        showLabels = show;
    }

    public void setData(List<Room> rooms, List<Booking> bookings, String start, int days) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.start = start;
        this.days = Math.max(1, days);
        requestLayout();
        invalidate();
    }

    private float left() {
        return showLabels ? labelW : 0;
    }

    private float cellW() {
        return (getWidth() - left()) / days;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = Math.round(headerH + rooms.size() * rowH + 4 * d);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cw = cellW();
        float x0 = left();
        String today = Dates.today();
        int ink2 = getContext().getColor(R.color.ink_2);

        // Бағандар: демалыс күндері бозғылт, бүгін көк
        for (int i = 0; i < days; i++) {
            String day = Dates.addDays(start, i);
            float x = x0 + i * cw;
            if (day.equals(today)) {
                fill.setColor(0x26C9A96E);
                canvas.drawRect(x, 0, x + cw, getHeight(), fill);
            } else if (Dates.isWeekend(day)) {
                fill.setColor(0x0FFFFFFF);
                canvas.drawRect(x, headerH, x + cw, getHeight(), fill);
            }
            textMuted.setColor(day.equals(today) ? getContext().getColor(R.color.accent_2)
                    : getContext().getColor(R.color.muted));
            canvas.drawText(Dates.weekday(day), x + cw / 2, 16 * d, textMuted);
            num.setColor(day.equals(today) ? getContext().getColor(R.color.accent_2) : ink2);
            canvas.drawText(String.valueOf(Dates.dayOfMonth(day)), x + cw / 2, 34 * d, num);
            line.setColor(0x14FFFFFF);
            canvas.drawLine(x, headerH, x, getHeight(), line);
        }

        // Жолдар: нөмір және жинау күйінің нүктесі
        for (int r = 0; r < rooms.size(); r++) {
            Room room = rooms.get(r);
            float y = headerH + r * rowH;
            line.setColor(0x1FFFFFFF);
            canvas.drawLine(0, y, getWidth(), y, line);
            if (showLabels) {
                text.setColor(room.isRepair() ? getContext().getColor(R.color.muted)
                        : getContext().getColor(R.color.ink));
                canvas.drawText(room.getNumber(), 8 * d, y + rowH / 2 + 5 * d, text);
                fill.setColor(getContext().getColor(Room.hkColor(room.getHk())));
                canvas.drawCircle(labelW - 10 * d, y + rowH / 2, 3.5f * d, fill);
            }
            if (room.isRepair()) {
                fill.setColor(0x22FF9A91);
                canvas.drawRect(x0, y + 2 * d, getWidth(), y + rowH - 2 * d, fill);
            }
        }

        // Тұрақ жолақтары
        barRects.clear();
        barBookings.clear();
        String end = Dates.addDays(start, days);
        for (Booking b : bookings) {
            int r = indexOfRoom(b.getRoomId());
            if (r < 0 || b.isCancelled()) {
                continue;
            }
            if (b.getCheckout().compareTo(start) <= 0 || b.getCheckin().compareTo(end) >= 0) {
                continue;
            }
            float from = Dates.daysBetween(start, b.getCheckin()) + 0.5f;
            float to = Dates.daysBetween(start, b.getCheckout()) + 0.5f;
            boolean cutL = from < 0;
            boolean cutR = to > days;
            from = Math.max(from, 0);
            to = Math.min(to, days);
            float y = headerH + r * rowH;
            rect.set(x0 + from * cw + 1.5f * d, y + 7 * d, x0 + to * cw - 1.5f * d,
                    y + rowH - 7 * d);
            if (rect.width() < 4 * d) {
                continue;
            }
            fill.setColor(getContext().getColor(b.isInHouse() ? R.color.bar_in
                    : b.isOut() ? R.color.bar_out : R.color.bar_booked));
            float rad = 9 * d;
            canvas.drawRoundRect(rect, rad, rad, fill);
            if (cutL) {
                canvas.drawRect(rect.left, rect.top, rect.left + rad, rect.bottom, fill);
            }
            if (cutR) {
                canvas.drawRect(rect.right - rad, rect.top, rect.right, rect.bottom, fill);
            }
            if (b.balance() > 0 && !b.isOut()) {
                fill.setColor(getContext().getColor(R.color.warm));
                canvas.drawCircle(rect.right - 7 * d, rect.top + 7 * d, 3 * d, fill);
            }
            // Аты жолаққа сыйса ғана жазылады (қысқартылып)
            float avail = rect.width() - 12 * d;
            if (avail > 18 * d) {
                String name = b.getGuest();
                int n = barText.breakText(name, true, avail, null);
                if (n < name.length()) {
                    name = n > 2 ? name.substring(0, n - 1) + "…" : "";
                }
                canvas.drawText(name, rect.left + 7 * d, rect.centerY() + 4 * d, barText);
            }
            barRects.add(new RectF(rect));
            barBookings.add(b);
        }

        // Бүгінгі сызық
        int ti = Dates.daysBetween(start, today);
        if (ti >= 0 && ti < days) {
            line.setColor(getContext().getColor(R.color.accent_2));
            float x = x0 + (ti + 0.5f) * cw;
            canvas.drawLine(x, headerH - 4 * d, x, getHeight(), line);
        }
    }

    private int indexOfRoom(int roomId) {
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).getId() == roomId) {
                return i;
            }
        }
        return -1;
    }

    private void handleTap(float x, float y) {
        if (listener == null) {
            return;
        }
        for (int i = barRects.size() - 1; i >= 0; i--) {
            RectF r = barRects.get(i);
            if (r.contains(x, y)) {
                performClick();
                listener.onBookingClick(barBookings.get(i));
                return;
            }
        }
        if (y < headerH || x < left()) {
            return;
        }
        int row = (int) ((y - headerH) / rowH);
        int col = (int) ((x - left()) / cellW());
        if (row >= 0 && row < rooms.size() && col >= 0 && col < days) {
            performClick();
            listener.onEmptyClick(rooms.get(row), Dates.addDays(start, col));
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (gestures.onTouchEvent(event)) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                // тік айналдыру ата-ScrollView-де қалады, көлденең сырғыту бізде
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
