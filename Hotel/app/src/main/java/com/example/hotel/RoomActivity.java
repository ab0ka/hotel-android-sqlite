package com.example.hotel;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.IntentCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Бір нөмір туралы толық мәлімет: сипаттамасы, жинау күйі, келесі 14 күннің
 * күнтізбесі, брондаулар тізімі және жаңа брондау. Room объектісі Intent арқылы
 * Serializable түрінде келеді. Әкімші барлық брондауды көреді, клиент тек өзінікін.
 *
 * Бос нөмір іздеуден ашылса, EXTRA_CHECKIN / EXTRA_NIGHTS / EXTRA_PERSONS келеді
 * де, брондау диалогы сол күндермен бірден ашылады.
 */
public class RoomActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_ROOM";

    public static final String EXTRA_ID = "room_id";
    public static final String EXTRA_ROOM = "room";
    public static final String EXTRA_CHECKIN = "checkin";
    public static final String EXTRA_NIGHTS = "nights";
    public static final String EXTRA_PERSONS = "persons";

    private DbHelper db;
    private User me;
    private int roomId;
    private Room room;

    private TextView txtTitle, txtCategory, txtPrice, txtPerBed, txtFloor, txtBeds,
            txtArea, txtRepair, txtRepairAge, txtTotal, txtEmptyBookings, txtNextFree;
    private LinearLayout rowChips;
    private TimelineView timeline;
    private BookingAdapter adapter;
    private final List<Booking> data = new ArrayList<>();
    private boolean firstResume = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate()");
        setContentView(R.layout.activity_room);
        Ui.setupToolbar(this, "Нөмір туралы");

        db = new DbHelper(this);
        me = Session.current(this);
        if (me == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Serializable: бүкіл Room объектісі Intent арқылы берілді
        Room passed = IntentCompat.getSerializableExtra(getIntent(), EXTRA_ROOM, Room.class);
        roomId = passed != null ? passed.getId() : getIntent().getIntExtra(EXTRA_ID, -1);
        Log.i(TAG, "Ашылған нөмірдің _id = " + roomId
                + (passed != null ? " (Serializable: №" + passed.getNumber() + ")" : ""));

        ListView listBookings = findViewById(R.id.listBookings);
        View header = getLayoutInflater().inflate(R.layout.header_room, listBookings, false);
        listBookings.addHeaderView(header, null, false);

        txtTitle = header.findViewById(R.id.txtTitle);
        txtCategory = header.findViewById(R.id.txtCategory);
        txtPrice = header.findViewById(R.id.txtPrice);
        txtPerBed = header.findViewById(R.id.txtPerBed);
        txtFloor = header.findViewById(R.id.txtFloor);
        txtBeds = header.findViewById(R.id.txtBeds);
        txtArea = header.findViewById(R.id.txtArea);
        txtRepair = header.findViewById(R.id.txtRepair);
        txtRepairAge = header.findViewById(R.id.txtRepairAge);
        txtEmptyBookings = header.findViewById(R.id.txtEmptyBookings);
        txtTotal = header.findViewById(R.id.txtTotal);
        txtNextFree = header.findViewById(R.id.txtNextFree);
        rowChips = header.findViewById(R.id.rowChips);
        timeline = header.findViewById(R.id.timeline);
        timeline.setShowLabels(false);
        Button btnBook = findViewById(R.id.btnBook);

        adapter = new BookingAdapter(this, data);
        listBookings.setAdapter(adapter);

        listBookings.setOnItemClickListener((parent, view, position, id) -> {
            Booking b = (Booking) parent.getItemAtPosition(position);
            if (b != null) {
                BookingActivity.open(this, b.getId());
            }
        });

        timeline.setListener(new TimelineView.Listener() {
            @Override
            public void onBookingClick(Booking b) {
                if (me.isAdmin() || b.getUserId() == me.getId()) {
                    BookingActivity.open(RoomActivity.this, b.getId());
                } else {
                    Toast.makeText(RoomActivity.this, "Бұл күндер брондалған",
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onEmptyClick(Room r, String day) {
                book(day, 1, 1);
            }

            @Override
            public void onSwipe(int direction) {
            }
        });

        btnBook.setOnClickListener(v -> book(Dates.today(), 1, 1));
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume()");
        if (firstResume) {
            firstResume = false;
            String checkin = getIntent().getStringExtra(EXTRA_CHECKIN);
            if (checkin != null && room != null) {
                book(checkin, getIntent().getIntExtra(EXTRA_NIGHTS, 1),
                        getIntent().getIntExtra(EXTRA_PERSONS, 1));
            }
        } else if (db != null) {
            load();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Log.d(TAG, "onStart()");
    }

    @Override
    protected void onPause() {
        super.onPause();
        Log.d(TAG, "onPause()");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "onDestroy()");
    }

    private void book(String date, int nights, int persons) {
        if (room == null) {
            return;
        }
        BookingDialog.show(this, db, me, room, date, nights, persons, id -> load());
    }

    /** Нөмір мен оның брондауларын базадан қайта оқиды (рөлге қарай сүзіледі). */
    private void load() {
        room = db.roomById(roomId);
        if (room == null) {
            Toast.makeText(this, "Нөмір табылмады", Toast.LENGTH_LONG).show();
            Log.e(TAG, "roomById(" + roomId + ") = null");
            finish();
            return;
        }

        txtTitle.setText("№" + room.getNumber());
        txtCategory.setText(room.getCategory());
        Ui.countUp(txtPrice, room.getPrice(), v -> RoomAdapter.money(v) + " тг");
        txtPerBed.setText("тәулігіне, бір төсекке " + RoomAdapter.money(room.pricePerBed()) + " тг");
        txtFloor.setText(String.valueOf(room.getFloor()));
        txtBeds.setText(String.valueOf(room.getBeds()));
        txtArea.setText(room.getArea() + " м²");
        txtRepair.setText(String.valueOf(room.getYearRepair()));
        txtRepairAge.setText("жөндеу, " + room.repairAge(DbHelper.currentYear()) + " жыл");

        String today = Dates.today();
        Booking now = db.occupancyOn(today).get(roomId);
        rowChips.removeAllViews();
        addChip(now == null ? "бүгін бос" : now.isInHouse() ? "қонақ тұр" : "бүгін келеді",
                getColor(now == null ? R.color.stain_2 : R.color.accent_2));
        TextView hk = addChip(Room.hkTitle(room.getHk()), getColor(Room.hkColor(room.getHk())));
        if (me.isAdmin()) {
            hk.setOnClickListener(v -> HousekeepingActivity.chooseStatus(this, db, room,
                    this::load));
        }

        String next = db.nextFreeDate(roomId, today, 1);
        txtNextFree.setText(room.isRepair() ? "Нөмір жөндеуде, брондауға жабық."
                : next == null ? "Алдағы жарты жылда бос күн жоқ."
                : next.equals(today) ? "Бүгіннен бос." : "Ең жақын бос күн: " + Dates.pretty(next) + ".");
        List<Booking> all = db.bookingsOf(roomId);
        timeline.setData(Collections.singletonList(room), all, Dates.addDays(today, -1), 14);

        data.clear();
        for (Booking b : all) {
            if (me.isAdmin() || b.getUserId() == me.getId()) {
                data.add(b);
            }
        }
        adapter.notifyDataSetChanged();
        txtEmptyBookings.setText(me.isAdmin() ? "Брондаулар әлі жоқ."
                : "Бұл нөмірде сіздің брондауыңыз жоқ.");
        txtEmptyBookings.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);

        int nights = 0;
        int sum = 0;
        for (Booking b : data) {
            if (!b.isCancelled()) {
                nights += b.getNights();
                sum += b.getCost();
            }
        }
        txtTotal.setText(data.size() + " брондау, " + nights
                + " тәулік, барлығы " + RoomAdapter.money(sum) + " тг. Басу: толығырақ.");
        Log.i(TAG, "№" + room.getNumber() + ": " + data.size() + " брондау, "
                + nights + " тәулік, " + sum + " тг, рөлі " + me.getRole());
    }

    private TextView addChip(String text, int color) {
        TextView chip = Ui.chip(this, text, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        rowChips.addView(chip, lp);
        return chip;
    }
}
