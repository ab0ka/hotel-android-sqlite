package com.example.hotel;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Жұмыс үстеліндегі виджет: бүгінгі толымдылық, келетіндер, кететіндер, жинау.
 * Жүйе 30 минут сайын жаңартады, қосымша деректер өзгергенде refresh() шақырады.
 */
public class OccupancyWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        RemoteViews views = build(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    /** Барлық орнатылған виджеттерді жаңарту. */
    public static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, OccupancyWidget.class));
        if (ids.length > 0) {
            m.updateAppWidget(ids, build(c));
        }
    }

    private static RemoteViews build(Context c) {
        DbHelper db = new DbHelper(c);
        String today = Dates.today();
        int occ = db.occupancyPct(today, Dates.addDays(today, 1));
        int arrivals = db.arrivals(today).size();
        int departures = db.departures(today).size();
        Integer dirty = db.housekeepingCounts().get(Room.HK_DIRTY);
        int free = db.availableRooms(today, Dates.addDays(today, 1), 1).size();
        db.close();

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_today);
        v.setTextViewText(R.id.wTitle, Prefs.hotelName(c) + " · " + Dates.pretty(today));
        v.setTextViewText(R.id.wOcc, occ + " %");
        v.setTextViewText(R.id.wFree, free + " бос нөмір");
        v.setTextViewText(R.id.wLine, arrivals + " келеді · " + departures + " кетеді · "
                + (dirty == null ? 0 : dirty) + " жинау");
        v.setProgressBar(R.id.wBar, 100, occ, false);
        Intent open = new Intent(c, LoginActivity.class);
        v.setOnClickPendingIntent(R.id.wRoot, PendingIntent.getActivity(c, 2, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
