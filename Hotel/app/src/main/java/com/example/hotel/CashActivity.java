package com.example.hotel;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * Касса (тек иесі): кезең бойынша түсім, шығын және пайда.
 *   • түсім тәсілі бойынша: қолма-қол, карта, Kaspi — ауысымды жабу үшін;
 *   • шығындар санат бойынша, жаңа шығын қосу;
 *   • 6 айдың пайдасы;
 *   • Z-есепті мессенджерге жіберу.
 */
public class CashActivity extends AppCompatActivity {

    private static final String[] PERIODS = {"Бүгін", "7 күн", "Осы ай", "30 күн"};

    private DbHelper db;
    private LinearLayout content;
    private int period = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User me = Session.current(this);
        if (me == null || !me.isOwner()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        Ui.setupToolbar(this, "Касса");
        db = new DbHelper(this);
        content = findViewById(R.id.content);
        if (savedInstanceState != null) {
            period = savedInstanceState.getInt("period", 0);
        }

        findViewById(R.id.bottomBar).setVisibility(android.view.View.VISIBLE);
        TextView add = findViewById(R.id.btnBottom);
        add.setText("Шығын қосу");
        add.setOnClickListener(v -> addExpense());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("period", period);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            render();
        }
    }

    private String from() {
        String today = Dates.today();
        switch (period) {
            case 1:
                return Dates.addDays(today, -6);
            case 2:
                return today.substring(0, 8) + "01";
            case 3:
                return Dates.addDays(today, -29);
            default:
                return today;
        }
    }

    private String to() {
        return Dates.addDays(Dates.today(), 1);
    }

    private void render() {
        content.removeAllViews();
        String from = from();
        String to = to();

        TabLayout tabs = new TabLayout(new android.view.ContextThemeWrapper(this,
                R.style.Theme_Hotel));
        tabs.setTabMode(TabLayout.MODE_FIXED);
        tabs.setSelectedTabIndicatorColor(getColor(R.color.accent));
        tabs.setTabTextColors(getColor(R.color.muted), getColor(R.color.ink));
        tabs.setBackgroundColor(0);
        for (String p : PERIODS) {
            tabs.addTab(tabs.newTab().setText(p), false);
        }
        TabLayout.Tab sel = tabs.getTabAt(period);
        if (sel != null) {
            sel.select();
        }
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                period = tab.getPosition();
                content.post(CashActivity.this::render);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        content.addView(tabs, Screen.matchWrap());

        long in = db.receiptsTotal(from, to);
        long out = db.expensesTotal(from, to);
        long profit = in - out;

        Screen.section(this, content, "Пайда · " + Dates.range(from, Dates.addDays(to, -1)));
        TextView big = Screen.display(this, content, (profit < 0 ? "−" : "")
                + RoomAdapter.money((int) Math.abs(profit)) + " тг", 44);
        big.setPadding(big.getPaddingLeft(), 0, big.getPaddingRight(), 0);
        big.setTextColor(getColor(profit < 0 ? R.color.warn : R.color.accent_2));

        LinearLayout r1 = Screen.kpiRow(this, content);
        Screen.kpi(this, r1, RoomAdapter.money((int) in), "түсім, тг", getColor(R.color.stain_2));
        Screen.kpi(this, r1, RoomAdapter.money((int) out), "шығын, тг", getColor(R.color.warm));

        Screen.section(this, content, "Түсім тәсілі бойынша");
        LinearLayout byMethod = Screen.panel(this, content);
        Map<String, Long> methods = db.receiptsByMethod(from, to);
        for (Map.Entry<String, Long> e : methods.entrySet()) {
            StatsViews.addPair(this, byMethod, cap(e.getKey()),
                    RoomAdapter.money(e.getValue().intValue()) + " тг");
        }
        Screen.outlineButton(this, content, "Z-есепті жіберу", v -> Ui.share(this,
                "Z-есеп " + Dates.today(), zReport(from, to, methods, in, out)));

        Screen.section(this, content, "Шығындар санат бойынша");
        LinearLayout cats = Screen.barPanel(this, content);
        StatsViews.fillBars(this, cats, db.expensesByCategory(from, to), false);

        Screen.section(this, content, "Пайда, соңғы 6 ай");
        LinearLayout months = Screen.panel(this, content);
        for (DbHelper.StatRow row : db.monthlyProfit(6)) {
            StatsViews.addPair(this, months, row.label + "\n" + row.sub,
                    (row.value < 0 ? "−" : "") + RoomAdapter.money((int) Math.abs(row.value)));
        }

        List<DbHelper.Money> payments = db.paymentsBetween(from, to);
        Screen.section(this, content, "Түсімдер · " + payments.size());
        if (payments.isEmpty()) {
            Screen.empty(this, content, "Бұл кезеңде төлем болған жоқ.");
        }
        for (DbHelper.Money m : payments) {
            moneyRow(m, true);
        }

        List<DbHelper.Money> expenses = db.expensesBetween(from, to);
        Screen.section(this, content, "Шығындар · " + expenses.size());
        if (expenses.isEmpty()) {
            Screen.empty(this, content, "Шығын жоқ.");
        }
        for (DbHelper.Money m : expenses) {
            moneyRow(m, false);
        }
    }

    private void moneyRow(DbHelper.Money m, boolean income) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        row.setBackgroundResource(R.drawable.sel_row);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setTextAppearance(R.style.Text_Hotel_Body);
        t.setText(m.title);
        TextView s = new TextView(this);
        s.setTextAppearance(R.style.Text_Hotel_Caption);
        s.setText(Dates.shortDate(m.date) + " · " + m.sub);
        col.addView(t);
        col.addView(s);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView a = new TextView(this);
        a.setTextAppearance(R.style.Text_Hotel_Serif);
        a.setTextSize(17);
        a.setTextColor(getColor(income ? R.color.stain_2 : R.color.warm));
        a.setText((income ? "+" : "−") + RoomAdapter.money(m.amount));
        row.addView(a);
        if (income) {
            row.setOnClickListener(v -> BookingActivity.open(this, m.bookingId));
        } else {
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Шығынды жою")
                        .setMessage(m.title + ", " + RoomAdapter.money(m.amount) + " тг")
                        .setPositiveButton("Жою", (d, w) -> {
                            db.deleteExpense(m.id);
                            render();
                        })
                        .setNegativeButton("Болдырмау", null)
                        .show();
                return true;
            });
        }
        content.addView(row, Screen.matchWrap());
        Screen.divider(this, content);
    }

    private void addExpense() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        TextInputEditText title = input(box, "Атауы", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputEditText amount = input(box, "Сомасы, тг", InputType.TYPE_CLASS_NUMBER);
        Spinner cat = new Spinner(this);
        cat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                DbHelper.EXPENSE_CATEGORIES));
        box.addView(cat, Screen.matchWrap());
        final String[] date = {Dates.today()};
        TextView btnDate = Screen.outlineButton(this, box, "Күні: " + Dates.pretty(date[0]), null);
        btnDate.setOnClickListener(v -> {
            Calendar c = Dates.parse(date[0]);
            new DatePickerDialog(this, (p, y, m, d) -> {
                date[0] = Dates.iso(y, m, d);
                btnDate.setText("Күні: " + Dates.pretty(date[0]));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Жаңа шығын")
                .setView(box)
                .setPositiveButton("Қосу", null)
                .setNegativeButton("Болдырмау", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String t = String.valueOf(title.getText()).trim();
            int a;
            try {
                a = Integer.parseInt(String.valueOf(amount.getText()).trim());
            } catch (NumberFormatException e) {
                a = 0;
            }
            if (t.isEmpty() || a <= 0) {
                Toast.makeText(this, "Атауы мен сомасын жазыңыз", Toast.LENGTH_SHORT).show();
                return;
            }
            db.addExpense(t, (String) cat.getSelectedItem(), a, date[0]);
            d.dismiss();
            render();
        }));
        d.show();
    }

    private TextInputEditText input(LinearLayout box, String hint, int type) {
        TextInputLayout til = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint(hint);
        TextInputEditText e = new TextInputEditText(til.getContext());
        e.setInputType(type);
        e.setSingleLine(true);
        til.addView(e);
        LinearLayout.LayoutParams lp = Screen.matchWrap();
        lp.topMargin = Ui.dp(this, 8);
        box.addView(til, lp);
        return e;
    }

    private String zReport(String from, String to, Map<String, Long> methods, long in, long out) {
        StringBuilder sb = new StringBuilder();
        sb.append(Prefs.hotelName(this)).append("\nZ-ЕСЕП: ")
                .append(Dates.range(from, Dates.addDays(to, -1))).append("\n\n");
        for (Map.Entry<String, Long> e : methods.entrySet()) {
            sb.append(cap(e.getKey())).append(": ").append(RoomAdapter.money(e.getValue().intValue()))
                    .append(" тг\n");
        }
        sb.append("\nТүсім барлығы: ").append(RoomAdapter.money((int) in)).append(" тг\n")
                .append("Шығын: ").append(RoomAdapter.money((int) out)).append(" тг\n")
                .append("Пайда: ").append(RoomAdapter.money((int) (in - out))).append(" тг\n")
                .append("Төленбеген қалдық: ").append(RoomAdapter.money(db.outstanding())).append(" тг");
        return sb.toString();
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
