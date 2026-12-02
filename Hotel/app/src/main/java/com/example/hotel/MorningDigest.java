package com.example.hotel;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.List;

/**
 * Таңертеңгі қысқаша есеп: күн сайын 08:00-де «бүгін N келеді, M кетеді,
 * K нөмір жинауды күтеді». AlarmManager арқылы жоспарланады, құрылғы қайта
 * қосылғанда (BOOT_COMPLETED) қайта жоспарланады.
 */
public class MorningDigest extends BroadcastReceiver {

    private static final String TAG = "HOTEL_DIGEST";
    private static final String CHANNEL = "daily";
    private static final int NOTIFY_ID = 801;
    public static final String ACTION = "com.example.hotel.MORNING_DIGEST";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            schedule(context);
            return;
        }
        if (Prefs.morningDigest(context)) {
            post(context);
        }
        OccupancyWidget.refresh(context);
    }

    /** Келесі 08:00-ге күнделікті қайталанатын ескерту (дәл емес, батареяны үнемдейді). */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = pending(c);
        if (!Prefs.morningDigest(c)) {
            am.cancel(pi);
            return;
        }
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, 8);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) {
            at.add(Calendar.DAY_OF_MONTH, 1);
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(),
                AlarmManager.INTERVAL_DAY, pi);
        Log.i(TAG, "Таңғы есеп жоспарланды: " + at.getTime());
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, MorningDigest.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Хабарландыруды қазір жібереді (баптаулардағы «тексеру» батырмасы да осыны шақырады). */
    public static boolean post(Context c) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Хабарландыруға рұқсат жоқ");
            return false;
        }
        createChannel(c);
        DbHelper db = new DbHelper(c);
        String today = Dates.today();
        List<Booking> arrivals = db.arrivals(today);
        int departures = db.departures(today).size();
        Integer dirty = db.housekeepingCounts().get(Room.HK_DIRTY);
        int occ = db.occupancyPct(today, Dates.addDays(today, 1));
        db.close();

        StringBuilder names = new StringBuilder();
        for (int i = 0; i < Math.min(3, arrivals.size()); i++) {
            Booking b = arrivals.get(i);
            names.append(i > 0 ? ", " : "").append(b.getGuest()).append(" (№").append(b.getRoomNumber())
                    .append(')');
        }
        String text = arrivals.size() + " келеді, " + departures + " кетеді, "
                + (dirty == null ? 0 : dirty) + " нөмір жинауды күтеді. Толымдылық " + occ + " %.";

        Intent open = new Intent(c, TodayActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder n = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stats)
                .setColor(c.getColor(R.color.accent))
                .setContentTitle(Prefs.hotelName(c) + " · " + Dates.pretty(today))
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text
                        + (names.length() > 0 ? "\nКелетіндер: " + names : "")))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(c).notify(NOTIFY_ID, n.build());
            Log.i(TAG, "Таңғы есеп жіберілді: " + text);
            return true;
        } catch (SecurityException e) {
            Log.w(TAG, "Хабарландыру жіберілмеді", e);
            return false;
        }
    }

    private static void createChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Таңғы есеп",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Күн сайын 08:00: келетіндер, кететіндер, жинау");
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
            }
        }
    }
}
