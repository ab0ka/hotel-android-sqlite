package com.example.hotel;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.Calendar;
import java.util.List;

/**
 * Бос нөмір іздеу (клиент пен әкімшіге): келу және кету күні, қонақ саны.
 * Нәтиже — сол күндері ешкім алмаған, сыйымдылығы жететін нөмірлер, арзаны
 * жоғарыда, әрқайсысының бүкіл тұрақ құнымен. «Брондау» — диалог бірден ашылады.
 */
public class AvailabilityActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_AVAIL";

    private DbHelper db;
    private String checkin;
    private String checkout;
    private int persons = 2;

    private MaterialButton btnIn, btnOut;
    private TextView txtPersons, txtResult;
    private LinearLayout results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Session.current(this) == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        Ui.setupToolbar(this, "Бос нөмірлер");
        db = new DbHelper(this);

        checkin = savedInstanceState != null ? savedInstanceState.getString("in") : Dates.today();
        checkout = savedInstanceState != null ? savedInstanceState.getString("out")
                : Dates.addDays(checkin, 2);
        if (savedInstanceState != null) {
            persons = savedInstanceState.getInt("persons", 2);
        }

        LinearLayout content = findViewById(R.id.content);
        Screen.display(this, content, "Қашан келесіз?", 36);
        Screen.caption(this, content, "Күндер мен қонақ санын таңдаңыз: бос нөмірлер бірден шығады.");

        // Дайын кезеңдер
        LinearLayout presets = new LinearLayout(this);
        presets.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), 0);
        addPreset(presets, "Бүгін", () -> setRange(Dates.today(), 1));
        addPreset(presets, "Демалыс", () -> {
            String d = Dates.today();
            while (Dates.parse(d).get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
                d = Dates.addDays(d, 1);
            }
            setRange(d, 2);
        });
        addPreset(presets, "Апта", () -> setRange(Dates.today(), 7));
        content.addView(presets);

        LinearLayout dates = Screen.kpiRow(this, content);
        btnIn = dateButton(dates);
        btnOut = dateButton(dates);
        btnIn.setOnClickListener(v -> pick(true));
        btnOut.setOnClickListener(v -> pick(false));

        // Қонақ саны: − 2 +
        LinearLayout stepper = new LinearLayout(this);
        stepper.setGravity(Gravity.CENTER_VERTICAL);
        stepper.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0);
        TextView label = new TextView(this);
        label.setTextAppearance(R.style.Text_Hotel_Body);
        label.setText("Қонақ саны");
        stepper.addView(label, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stepper.addView(stepButton("−", v -> changePersons(-1)));
        txtPersons = new TextView(this);
        txtPersons.setTextAppearance(R.style.Text_Hotel_Display);
        txtPersons.setTextSize(26);
        txtPersons.setGravity(Gravity.CENTER);
        stepper.addView(txtPersons, new LinearLayout.LayoutParams(Ui.dp(this, 56),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        stepper.addView(stepButton("+", v -> changePersons(1)));
        content.addView(stepper);

        txtResult = Screen.section(this, content, "");
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        content.addView(results);

        search();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("in", checkin);
        outState.putString("out", checkout);
        outState.putInt("persons", persons);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (results != null) {
            search();
        }
    }

    private void addPreset(LinearLayout row, String text, Runnable r) {
        TextView chip = Ui.chip(this, text, getColor(R.color.accent_2));
        chip.setTextSize(14);
        chip.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        chip.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        row.addView(chip, lp);
    }

    private MaterialButton dateButton(LinearLayout row) {
        MaterialButton b = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setCornerRadius(Ui.dp(this, 18));
        b.setTextColor(getColor(R.color.ink));
        b.setStrokeColor(android.content.res.ColorStateList.valueOf(getColor(R.color.card_edge)));
        b.setMinHeight(Ui.dp(this, 64));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        row.addView(b, lp);
        return b;
    }

    private MaterialButton stepButton(String text, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setTextSize(20);
        b.setCornerRadius(Ui.dp(this, 99));
        b.setTextColor(getColor(R.color.ink));
        b.setStrokeColor(android.content.res.ColorStateList.valueOf(getColor(R.color.card_edge)));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setPadding(0, 0, 0, 0);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        return b;
    }

    private void setRange(String in, int nights) {
        checkin = in;
        checkout = Dates.addDays(in, nights);
        search();
    }

    private void changePersons(int delta) {
        persons = Math.max(1, Math.min(8, persons + delta));
        search();
    }

    private void pick(boolean in) {
        Calendar c = Dates.parse(in ? checkin : checkout);
        DatePickerDialog dp = new DatePickerDialog(this, (p, y, m, d) -> {
            String day = Dates.iso(y, m, d);
            if (in) {
                int nights = Math.max(1, Dates.daysBetween(checkin, checkout));
                checkin = day;
                if (checkout.compareTo(checkin) <= 0) {
                    checkout = Dates.addDays(checkin, nights);
                }
            } else {
                checkout = day.compareTo(checkin) <= 0 ? Dates.addDays(checkin, 1) : day;
            }
            search();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        String min = in ? Dates.today() : Dates.addDays(checkin, 1);
        dp.getDatePicker().setMinDate(Dates.parse(min).getTimeInMillis() - 43_200_000L);
        dp.show();
    }

    private void search() {
        int nights = Math.max(1, Dates.daysBetween(checkin, checkout));
        btnIn.setText("Келу\n" + Dates.shortDate(checkin) + ", " + Dates.weekday(checkin));
        btnOut.setText("Кету\n" + Dates.shortDate(checkout) + ", " + Dates.weekday(checkout));
        txtPersons.setText(String.valueOf(persons));

        List<Room> rooms = db.availableRooms(checkin, checkout, persons);
        txtResult.setText(rooms.isEmpty() ? "Бос нөмір жоқ"
                : rooms.size() + " бос нөмір · " + nights + " тәулік");
        results.removeAllViews();
        if (rooms.isEmpty()) {
            Screen.empty(this, results, "Бұл күндерге " + persons + " адамға бос нөмір табылмады. "
                    + "Басқа күндерді немесе аз қонақ санын көріңіз.");
        }
        for (Room r : rooms) {
            addResult(r, nights);
        }
        Log.i(TAG, checkin + " – " + checkout + ", " + persons + " адам: " + rooms.size() + " нөмір");
    }

    private void addResult(Room r, int nights) {
        Pricing p = Pricing.of(this, r.getPrice(), checkin, nights, persons, false, false, 0);
        LinearLayout card = Screen.panel(this, results);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        ((LinearLayout.LayoutParams) card.getLayoutParams()).topMargin = Ui.dp(this, 10);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView num = new TextView(this);
        num.setTextAppearance(R.style.Text_Hotel_Display);
        num.setTextSize(30);
        num.setText("№" + r.getNumber());
        top.addView(num, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView total = new TextView(this);
        total.setTextAppearance(R.style.Text_Hotel_Display);
        total.setTextSize(22);
        total.setTextColor(getColor(R.color.accent_2));
        total.setText(RoomAdapter.money(p.total) + " тг");
        top.addView(total);
        card.addView(top);

        TextView info = new TextView(this);
        info.setTextAppearance(R.style.Text_Hotel_Body);
        info.setTextSize(14);
        info.setText(r.getCategory() + " · " + r.getFloor() + "-қабат · " + r.getBeds() + " төсек · "
                + r.getArea() + " м²\n" + RoomAdapter.money(r.getPrice()) + " тг × " + nights
                + (p.discount > 0 ? ", жеңілдік −" + RoomAdapter.money(p.discount) + " тг" : ""));
        card.addView(info);

        MaterialButton book = new MaterialButton(this);
        book.setText("Брондау");
        book.setAllCaps(false);
        book.setCornerRadius(Ui.dp(this, 99));
        book.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.accent)));
        book.setTextColor(getColor(R.color.accent_ink));
        LinearLayout.LayoutParams lp = Screen.matchWrap();
        lp.topMargin = Ui.dp(this, 8);
        card.addView(book, lp);
        book.setOnClickListener(v -> {
            Intent i = new Intent(this, RoomActivity.class);
            i.putExtra(RoomActivity.EXTRA_ROOM, r);
            i.putExtra(RoomActivity.EXTRA_CHECKIN, checkin);
            i.putExtra(RoomActivity.EXTRA_NIGHTS, nights);
            i.putExtra(RoomActivity.EXTRA_PERSONS, persons);
            startActivity(i);
        });
        card.setOnClickListener(v -> book.performClick());
    }
}
