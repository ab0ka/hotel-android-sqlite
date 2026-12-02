package com.example.hotel;

import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Общие помощники интерфейса: отступы под системные панели и анимации. */
public final class Ui {

    private Ui() {
    }

    /**
     * Верхний отступ отдаётся шапке (чтобы цвет шапки уходил под статус-бар),
     * нижний и боковые — корневому контейнеру.
     */
    public static void applyInsets(View root, View appbar) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            appbar.setPadding(0, bars.top, 0, 0);
            v.setPadding(bars.left, 0, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** Уважаем системную настройку «убрать анимации» (reduced motion). */
    public static boolean animationsOn(Context context) {
        try {
            return Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    /** Мультимедиа: сәтті әрекетте қысқа дыбыс сигналы (ToneGenerator). */
    public static void confirmTone() {
        try {
            android.media.ToneGenerator tone = new android.media.ToneGenerator(
                    android.media.AudioManager.STREAM_NOTIFICATION, 70);
            tone.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 150);
            new android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed(tone::release, 400);
        } catch (RuntimeException e) {
            android.util.Log.w("HOTEL_UI", "Дыбыс қосылмады: " + e.getMessage());
        }
    }

    /** Toolbar + «артқа» батырмасы: барлық ішкі экрандар үшін бір жол. */
    public static androidx.appcompat.widget.Toolbar setupToolbar(
            androidx.appcompat.app.AppCompatActivity a, String title) {
        applyInsets(a.findViewById(R.id.root), a.findViewById(R.id.appbar));
        androidx.appcompat.widget.Toolbar toolbar = a.findViewById(R.id.toolbar);
        toolbar.setTitle(title);
        a.setSupportActionBar(toolbar);
        if (a.getSupportActionBar() != null) {
            a.getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> a.finish());
        return toolbar;
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Шыны пилюля-белгі (чип): күй, санат және т.б. */
    public static TextView chip(Context c, String text, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(color);
        t.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 4));
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(dp(c, 99));
        g.setColor((color & 0x00FFFFFF) | 0x26000000);
        g.setStroke(dp(c, 1), (color & 0x00FFFFFF) | 0x66000000);
        t.setBackground(g);
        return t;
    }

    /** Мәтінді басқа қосымшамен бөлісу (WhatsApp, Telegram, пошта...). */
    public static void share(Context c, String subject, String text) {
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_SUBJECT, subject);
        send.putExtra(android.content.Intent.EXTRA_TEXT, text);
        c.startActivity(android.content.Intent.createChooser(send, subject));
    }

    /** Қонаққа қоңырау: нөмір теру экраны ашылады (рұқсат қажет емес). */
    public static void dial(Context c, String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            android.widget.Toast.makeText(c, "Телефон көрсетілмеген",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        c.startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL,
                android.net.Uri.parse("tel:" + phone.replace(" ", ""))));
    }

    public interface IntFormat {
        String format(int value);
    }

    /** Плавный «счётчик»: число набегает от нуля до значения (смысловая анимация). */
    public static void countUp(TextView view, int target, IntFormat format) {
        if (!animationsOn(view.getContext()) || target <= 0) {
            view.setText(format.format(target));
            return;
        }
        ValueAnimator a = ValueAnimator.ofInt(0, target);
        a.setDuration(750);
        a.setInterpolator(new DecelerateInterpolator(1.6f));
        a.addUpdateListener(v -> view.setText(format.format((int) v.getAnimatedValue())));
        a.start();
    }
}
