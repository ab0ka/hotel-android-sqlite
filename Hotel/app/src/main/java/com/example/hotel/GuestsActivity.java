package com.example.hotel;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

/**
 * Қонақтар базасы (CRM): әр қонақтың келу саны, тәуліктері, жұмсаған сомасы,
 * соңғы келуі. Тұрақты қонақтар «VIP» белгісімен. Аты немесе телефоны бойынша іздеу.
 * Басу — қонақтың барлық тұрақтары, қоңырау және жеке ұсыныс жіберу.
 */
public class GuestsActivity extends AppCompatActivity {

    private DbHelper db;
    private LinearLayout list;
    private TextView txtCount;
    private String query = "";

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
        Ui.setupToolbar(this, "Қонақтар");
        db = new DbHelper(this);

        LinearLayout content = findViewById(R.id.content);
        Screen.display(this, content, "Қонақтар базасы", 36);
        Screen.caption(this, content, "Қайта келген қонақтар: " + db.repeatGuests()
                + ". Тұрақты қонақтарға жеке ұсыныс жіберіңіз.");

        TextInputLayout til = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint("Аты немесе телефоны");
        til.setBoxCornerRadii(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        TextInputEditText edit = new TextInputEditText(til.getContext());
        edit.setSingleLine(true);
        til.addView(edit);
        LinearLayout.LayoutParams lp = Screen.matchWrap();
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0);
        content.addView(til, lp);
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString();
                render();
            }
        });

        txtCount = Screen.section(this, content, "");
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        content.addView(list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            render();
        }
    }

    private void render() {
        List<DbHelper.GuestRow> guests = db.guests(query);
        txtCount.setText(guests.size() + " қонақ");
        list.removeAllViews();
        if (guests.isEmpty()) {
            Screen.empty(this, list, "Қонақ табылмады.");
        }
        int rank = 0;
        for (DbHelper.GuestRow g : guests) {
            rank++;
            addRow(g, rank);
        }
    }

    private void addRow(DbHelper.GuestRow g, int rank) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setBackgroundResource(R.drawable.sel_row);

        // Аватар: аты-жөнінің бас әрпі
        TextView avatar = new TextView(this);
        avatar.setText(g.name.isEmpty() ? "?" : g.name.substring(0, 1).toUpperCase());
        avatar.setGravity(Gravity.CENTER);
        avatar.setTextSize(18);
        avatar.setTextColor(getColor(R.color.accent_ink));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        int[] palette = {R.color.stain_1, R.color.stain_2, R.color.stain_3, R.color.stain_4,
                R.color.accent};
        bg.setColor(getColor(palette[Math.abs(g.name.hashCode()) % palette.length]));
        avatar.setBackground(bg);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        alp.setMarginEnd(Ui.dp(this, 12));
        row.addView(avatar, alp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setTextAppearance(R.style.Text_Hotel_Serif);
        name.setTextSize(17);
        name.setText(g.name);
        nameRow.addView(name);
        if (g.isVip()) {
            TextView vip = Ui.chip(this, "VIP", getColor(R.color.warm));
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.setMarginStart(Ui.dp(this, 8));
            nameRow.addView(vip, vlp);
        }
        col.addView(nameRow);
        TextView info = new TextView(this);
        info.setTextAppearance(R.style.Text_Hotel_Caption);
        info.setText((g.phone.isEmpty() ? "телефонсыз" : g.phone) + "\n" + g.visits + " келу · "
                + g.nights + " тәулік · соңғысы " + Dates.pretty(g.last));
        col.addView(info);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView spent = new TextView(this);
        spent.setTextAppearance(R.style.Text_Hotel_Serif);
        spent.setTextSize(16);
        spent.setGravity(Gravity.END);
        spent.setText(RoomAdapter.money((int) g.spent) + "\nтг");
        row.addView(spent);

        row.setOnClickListener(v -> openGuest(g));
        list.addView(row, Screen.matchWrap());
        Screen.divider(this, list);
    }

    private void openGuest(DbHelper.GuestRow g) {
        List<Booking> stays = db.bookingsOfGuest(g.name, g.phone);
        String[] items = new String[stays.size()];
        for (int i = 0; i < stays.size(); i++) {
            Booking b = stays.get(i);
            items[i] = "№" + b.getRoomNumber() + " · " + Dates.range(b.getCheckin(), b.getCheckout())
                    + " · " + RoomAdapter.money(b.getCost()) + " тг · " + b.statusTitle();
        }
        new AlertDialog.Builder(this)
                .setTitle(g.name + (g.isVip() ? " · VIP" : ""))
                .setItems(items, (d, which) -> BookingActivity.open(this, stays.get(which).getId()))
                .setPositiveButton("Қоңырау", (d, w) -> Ui.dial(this, g.phone))
                .setNeutralButton("Ұсыныс жіберу", (d, w) -> Ui.share(this, "Жеке ұсыныс",
                        "Сәлеметсіз бе, " + g.name + "!\n\n" + Prefs.hotelName(this)
                                + " сізді қайта күтеді. Тұрақты қонақ ретінде келесі брондауға "
                                + "10 % жеңілдік береміз.\nБрондау: " + Prefs.hotelPhone(this)))
                .setNegativeButton("Жабу", null)
                .show();
    }
}
