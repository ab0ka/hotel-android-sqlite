package com.example.hotel;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

/**
 * Брондау күнтізбесі (шахматка уақыт бойынша): барлық нөмір × 14 күн.
 * Сырғыту немесе ‹ › батырмалары — 7 күнге жылжу. Бос ұяшықты басу — сол
 * нөмірге сол күнге брондау; жолақты басу — тұрақ картасы.
 */
public class CalendarActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_CAL";
    private static final int DAYS = 14;
    private static final String KEY_START = "start";

    private DbHelper db;
    private User me;
    private TimelineView timeline;
    private TextView txtRange, txtSummary;
    private String start;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = Session.current(this);
        if (me == null || !me.isAdmin()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_calendar);
        Ui.setupToolbar(this, "Күнтізбе");
        db = new DbHelper(this);

        start = savedInstanceState != null ? savedInstanceState.getString(KEY_START)
                : Dates.addDays(Dates.today(), -2);
        timeline = findViewById(R.id.timeline);
        txtRange = findViewById(R.id.txtRange);
        txtSummary = findViewById(R.id.txtSummary);

        findViewById(R.id.btnPrev).setOnClickListener(v -> shift(-7));
        findViewById(R.id.btnNext).setOnClickListener(v -> shift(7));
        findViewById(R.id.btnToday).setOnClickListener(v -> {
            start = Dates.addDays(Dates.today(), -2);
            render();
        });

        timeline.setListener(new TimelineView.Listener() {
            @Override
            public void onBookingClick(Booking b) {
                BookingActivity.open(CalendarActivity.this, b.getId());
            }

            @Override
            public void onEmptyClick(Room room, String day) {
                if (day.compareTo(Dates.today()) < 0) {
                    Toast.makeText(CalendarActivity.this, "Өткен күнге брондауға болмайды",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                if (room.isRepair()) {
                    Toast.makeText(CalendarActivity.this, "№" + room.getNumber() + " жөндеуде",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                BookingDialog.show(CalendarActivity.this, db, me, room, day, 1, 1,
                        id -> render());
            }

            @Override
            public void onSwipe(int direction) {
                shift(direction * 7);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            render();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_START, start);
    }

    private void shift(int days) {
        start = Dates.addDays(start, days);
        render();
        if (Ui.animationsOn(this)) {
            timeline.setAlpha(0.3f);
            timeline.setTranslationX(days > 0 ? 40 : -40);
            timeline.animate().alpha(1f).translationX(0).setDuration(220).start();
        }
    }

    private void render() {
        String end = Dates.addDays(start, DAYS);
        List<Room> rooms = db.allUnsorted();
        List<Booking> list = db.bookingsBetween(start, end);
        timeline.setData(rooms, list, start, DAYS);
        txtRange.setText(Dates.range(start, Dates.addDays(end, -1)));
        int occ = db.occupancyPct(start, end);
        long revenue = db.revenueBetween(start, end);
        txtSummary.setText("Толымдылық " + occ + " % · " + list.size() + " тұрақ · келулер бойынша табыс "
                + RoomAdapter.money((int) revenue) + " тг");
        Log.i(TAG, "Күнтізбе " + start + " – " + end + ": " + list.size() + " тұрақ, " + occ + " %");
    }
}
