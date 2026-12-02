package com.example.hotel;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Map;

/**
 * Жинау (housekeeping): әр нөмірдің тазалық күйі. Қонақ шыққанда нөмір өздігінен
 * «жинау керек» болады; жинаушы басып «таза» деп белгілейді. «Жөндеуде» нөмір
 * брондауға және бос нөмір іздеуге шықпайды.
 */
public class HousekeepingActivity extends AppCompatActivity {

    private static final String[] HK = {Room.HK_CLEAN, Room.HK_DIRTY, Room.HK_REPAIR};

    private DbHelper db;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User me = Session.current(this);
        if (me == null || !(me.isAdmin() || me.isHousekeeper())) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        androidx.appcompat.widget.Toolbar toolbar = Ui.setupToolbar(this, "Жинау");
        if (me.isHousekeeper()) {
            // Жинаушы үшін бұл — басты экран: артқа батырмасы жоқ, «Шығу» бар
            toolbar.setNavigationIcon(null);
            toolbar.setSubtitle(me.getFullName());
            housekeeper = true;
        }
        db = new DbHelper(this);
        content = findViewById(R.id.content);
        findViewById(R.id.bottomBar).setVisibility(android.view.View.VISIBLE);
        TextView bottom = findViewById(R.id.btnBottom);
        bottom.setText("Барлық жиналғанын белгілеу");
        bottom.setOnClickListener(v -> {
            for (Room r : db.allUnsorted()) {
                if (r.isDirty()) {
                    db.setHousekeeping(r.getId(), Room.HK_CLEAN);
                }
            }
            Ui.confirmTone();
            render();
        });
    }

    private boolean housekeeper;

    /** Жинаушыда басты экран осы болғандықтан, мәзірде «Шығу» бар. */
    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        if (housekeeper) {
            menu.add("Шығу").setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (housekeeper && "Шығу".contentEquals(item.getTitle())) {
            Session.clear(this);
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            render();
        }
    }

    /** Күй таңдау диалогы: нөмір экранынан да шақырылады. */
    static void chooseStatus(Activity a, DbHelper db, Room r, Runnable done) {
        String[] titles = new String[HK.length];
        int checked = 0;
        for (int i = 0; i < HK.length; i++) {
            titles[i] = Room.hkTitle(HK[i]);
            if (HK[i].equals(r.getHk())) {
                checked = i;
            }
        }
        new AlertDialog.Builder(a)
                .setTitle("№" + r.getNumber() + ": жинау күйі")
                .setSingleChoiceItems(titles, checked, (d, which) -> {
                    db.setHousekeeping(r.getId(), HK[which]);
                    d.dismiss();
                    if (done != null) {
                        done.run();
                    }
                })
                .setNegativeButton("Жабу", null)
                .show();
    }

    private void render() {
        content.removeAllViews();
        Map<String, Integer> counts = db.housekeepingCounts();
        Map<Integer, Booking> occ = db.occupancyOn(Dates.today());

        Screen.display(this, content, "Нөмірлер күйі", 36);
        LinearLayout row = Screen.kpiRow(this, content);
        for (String hk : HK) {
            Integer n = counts.get(hk);
            Screen.kpi(this, row, String.valueOf(n == null ? 0 : n), Room.hkTitle(hk),
                    getColor(Room.hkColor(hk)));
        }
        Screen.caption(this, content, "Басу: күйін өзгерту. Алдымен бүгін келетін қонақтардың "
                + "нөмірлерін жинаңыз — олар белгіленген.");

        List<Room> rooms = db.allUnsorted();
        // Алдымен жинау керектер, бүгін келетіндердікі бірінші
        rooms.sort((x, y) -> {
            int px = priority(x, occ.get(x.getId()));
            int py = priority(y, occ.get(y.getId()));
            return px != py ? Integer.compare(px, py) : x.getNumber().compareTo(y.getNumber());
        });

        LinearLayout panel = Screen.panel(this, content);
        ((LinearLayout.LayoutParams) panel.getLayoutParams()).topMargin = Ui.dp(this, 12);
        for (Room r : rooms) {
            Booking b = occ.get(r.getId());
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            line.setBackgroundResource(R.drawable.sel_row);

            TextView num = new TextView(this);
            num.setTextAppearance(R.style.Text_Hotel_Display);
            num.setTextSize(22);
            num.setText(r.getNumber());
            num.setMinWidth(Ui.dp(this, 60));
            line.addView(num);

            TextView info = new TextView(this);
            info.setTextAppearance(R.style.Text_Hotel_Caption);
            String guest = b == null ? "бос" : b.isInHouse() ? "қонақ тұр" : "бүгін келеді";
            info.setText(r.getCategory() + "\n" + guest);
            if (b != null && b.isBooked() && r.isDirty()) {
                info.setTextColor(getColor(R.color.warm));
                info.setText(r.getCategory() + "\nбүгін келеді — алдымен жинаңыз");
            }
            line.addView(info, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            line.addView(Ui.chip(this, Room.hkTitle(r.getHk()), getColor(Room.hkColor(r.getHk()))));
            line.setOnClickListener(v -> chooseStatus(this, db, r, this::render));
            panel.addView(line, Screen.matchWrap());
        }
    }

    private static int priority(Room r, Booking b) {
        if (r.isDirty() && b != null && b.isBooked()) {
            return 0;
        }
        if (r.isDirty()) {
            return 1;
        }
        if (r.isRepair()) {
            return 3;
        }
        return 2;
    }
}
