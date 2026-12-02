package com.example.hotel;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Map;

/**
 * «Бүгін» — қабылдаушының (ресепшн) жұмыс үстелі:
 *   • толымдылық, келетіндер, кететіндер, тұрғандар, жинау;
 *   • бүгін келетіндер — бір басумен қоныстандыру;
 *   • бүгін кететіндер — бір басумен шығару (нөмір жинауға кетеді);
 *   • келмей қалғандар (no-show) және қарыздар.
 */
public class TodayActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_TODAY";

    private DbHelper db;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User me = Session.current(this);
        if (me == null || !me.isAdmin()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        Ui.setupToolbar(this, "Бүгін");
        db = new DbHelper(this);
        content = findViewById(R.id.content);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            render();
        }
    }

    private void render() {
        content.removeAllViews();
        String today = Dates.today();
        List<Booking> arrivals = db.arrivals(today);
        List<Booking> departures = db.departures(today);
        List<Booking> inHouse = db.inHouse();
        List<Booking> noShows = db.noShows(today);
        Map<String, Integer> hk = db.housekeepingCounts();
        int dirty = hk.containsKey(Room.HK_DIRTY) ? hk.get(Room.HK_DIRTY) : 0;
        int rooms = db.count();
        int occ = db.occupancyPct(today, Dates.addDays(today, 1));

        Screen.display(this, content, Dates.pretty(today) + ", " + Dates.weekday(today), 40);
        Screen.caption(this, content, Prefs.hotelName(this) + " · " + rooms + " нөмір");

        LinearLayout r1 = Screen.kpiRow(this, content);
        Screen.kpi(this, r1, occ + " %", "бүгінгі толымдылық", getColor(R.color.accent_2));
        Screen.kpi(this, r1, String.valueOf(inHouse.size()), "тұрып жатыр", getColor(R.color.stain_2));
        LinearLayout r2 = Screen.kpiRow(this, content);
        Screen.kpi(this, r2, String.valueOf(arrivals.size()), "келеді", getColor(R.color.ink));
        Screen.kpi(this, r2, String.valueOf(departures.size()), "кетеді", getColor(R.color.ink));
        Screen.kpi(this, r2, String.valueOf(dirty), "жинау керек",
                getColor(dirty > 0 ? R.color.warm : R.color.ink))
                .setOnClickListener(v -> startActivity(new Intent(this, HousekeepingActivity.class)));

        // Келетіндер
        Screen.section(this, content, "Келетіндер · " + arrivals.size());
        if (arrivals.isEmpty()) {
            Screen.empty(this, content, "Бүгін ешкім келмейді.");
        }
        for (Booking b : arrivals) {
            String late = b.getCheckin().compareTo(today) < 0
                    ? " · кешікті " + Dates.daysBetween(b.getCheckin(), today) + " күн" : "";
            Screen.bookingRow(this, content, b, (b.getArrival().isEmpty() ? "" : b.getArrival()
                            + " · ") + b.getNights() + " тәулік, " + b.getPersons() + " адам"
                            + (b.balance() > 0 ? " · қарыз " + RoomAdapter.money(b.balance()) : "")
                            + late,
                    "Қоныстандыру", v -> checkIn(b), v -> BookingActivity.open(this, b.getId()));
        }

        // Кететіндер
        Screen.section(this, content, "Кететіндер · " + departures.size());
        if (departures.isEmpty()) {
            Screen.empty(this, content, "Бүгін ешкім кетпейді.");
        }
        for (Booking b : departures) {
            String late = b.getCheckout().compareTo(today) < 0 ? " · мерзімі өтті" : "";
            Screen.bookingRow(this, content, b, Prefs.checkoutTime(this) + " дейін"
                            + (b.balance() > 0 ? " · қарыз " + RoomAdapter.money(b.balance())
                            : " · төленді") + late,
                    "Шығару", v -> checkOut(b), v -> BookingActivity.open(this, b.getId()));
        }

        // Тұрғандар
        Screen.section(this, content, "Қонақүйде · " + inHouse.size());
        if (inHouse.isEmpty()) {
            Screen.empty(this, content, "Қазір қонақ жоқ.");
        }
        for (Booking b : inHouse) {
            Screen.bookingRow(this, content, b, "кетеді " + Dates.pretty(b.getCheckout())
                            + (b.balance() > 0 ? " · қарыз " + RoomAdapter.money(b.balance()) : ""),
                    null, null, v -> BookingActivity.open(this, b.getId()));
        }

        if (!noShows.isEmpty()) {
            Screen.section(this, content, "Келмей қалғандар · " + noShows.size());
            Screen.caption(this, content, "Мерзімі өтті, бірақ қонақ келмеді. Бас тартып, нөмірді босатыңыз.");
            for (Booking b : noShows) {
                Screen.bookingRow(this, content, b, Dates.range(b.getCheckin(), b.getCheckout()),
                        "Бас тарту", v -> {
                            db.cancel(b.getId());
                            render();
                        }, v -> BookingActivity.open(this, b.getId()));
            }
        }

        int debt = db.outstanding();
        Screen.section(this, content, "Төленбеген қалдық");
        Screen.body(this, content, debt == 0 ? "Барлық тұрақ толық төленген."
                : RoomAdapter.money(debt) + " тг, " + db.unpaid().size() + " тұрақ бойынша.");
        Log.i(TAG, "Бүгін: келеді " + arrivals.size() + ", кетеді " + departures.size()
                + ", тұр " + inHouse.size() + ", жинау " + dirty + ", толымдылық " + occ + " %");
    }

    private void checkIn(Booking b) {
        Room r = db.roomById(b.getRoomId());
        if (r != null && r.isDirty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Нөмір жиналмаған")
                    .setMessage("№" + r.getNumber() + " әлі жиналмаған. Жиналды деп белгілеп, "
                            + "қонақты қоныстандырамыз ба?")
                    .setPositiveButton("Иә", (d, w) -> {
                        db.setHousekeeping(r.getId(), Room.HK_CLEAN);
                        doCheckIn(b);
                    })
                    .setNegativeButton("Болдырмау", null)
                    .show();
        } else {
            doCheckIn(b);
        }
    }

    private void doCheckIn(Booking b) {
        if (db.checkIn(b.getId())) {
            Ui.confirmTone();
            Toast.makeText(this, b.getGuest() + " → №" + b.getRoomNumber(), Toast.LENGTH_SHORT).show();
        }
        render();
    }

    private void checkOut(Booking b) {
        if (b.balance() > 0) {
            new AlertDialog.Builder(this)
                    .setTitle("Қалдық " + RoomAdapter.money(b.balance()) + " тг")
                    .setMessage("Қонақ қалдықты төледі ме?")
                    .setPositiveButton("Төледі, шығару", (d, w) -> {
                        db.addPayment(b.getId(), b.balance());
                        doCheckOut(b);
                    })
                    .setNeutralButton("Қарызбен", (d, w) -> doCheckOut(b))
                    .setNegativeButton("Болдырмау", null)
                    .show();
        } else {
            doCheckOut(b);
        }
    }

    private void doCheckOut(Booking b) {
        if (db.checkOut(b.getId())) {
            Ui.confirmTone();
            Toast.makeText(this, "№" + b.getRoomNumber() + " босады, жинауға жіберілді",
                    Toast.LENGTH_SHORT).show();
        }
        render();
    }
}
