package com.example.hotel;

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

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

/**
 * Қызметкерлер мен аккаунттар (тек иесі): ресепшн, жинаушы, әкімші қосу,
 * рөлді ауыстыру, құпиясөзді қалпына келтіру, жою. Соңғы әкімшіні жоюға болмайды.
 */
public class StaffActivity extends AppCompatActivity {

    private static final String[] STAFF_ROLES = {User.RECEPTION, User.HOUSEKEEPER, User.ADMIN};

    private DbHelper db;
    private User me;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = Session.current(this);
        if (me == null || !me.isOwner()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_scroll);
        Ui.setupToolbar(this, "Қызметкерлер");
        db = new DbHelper(this);
        content = findViewById(R.id.content);
        findViewById(R.id.bottomBar).setVisibility(android.view.View.VISIBLE);
        TextView add = findViewById(R.id.btnBottom);
        add.setText("Қызметкер қосу");
        add.setOnClickListener(v -> addUser());
        render();
    }

    private void render() {
        content.removeAllViews();
        List<User> users = db.users();
        Screen.display(this, content, "Команда", 36);
        Screen.caption(this, content, "Әкімші — бәрі. Ресепшн — брондау, қоныстандыру, төлем "
                + "(қаржы мен баптауларсыз). Жинаушы — тек жинау тізімі.");
        String last = null;
        for (User u : users) {
            String group = u.getRole().equals(User.CLIENT) ? "Клиенттер" : "Қызметкерлер";
            if (!group.equals(last)) {
                Screen.section(this, content, group);
                last = group;
            }
            row(u);
        }
    }

    private void row(User u) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setBackgroundResource(R.drawable.sel_row);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setTextAppearance(R.style.Text_Hotel_Serif);
        name.setTextSize(17);
        name.setText(u.getFullName() + (u.getId() == me.getId() ? " (сіз)" : ""));
        TextView login = new TextView(this);
        login.setTextAppearance(R.style.Text_Hotel_Caption);
        login.setText("@" + u.getUsername());
        col.addView(name);
        col.addView(login);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int color = u.isOwner() ? R.color.accent : u.getRole().equals(User.RECEPTION)
                ? R.color.stain_4 : u.isHousekeeper() ? R.color.stain_2 : R.color.muted;
        row.addView(Ui.chip(this, u.roleTitle(), getColor(color)));
        row.setOnClickListener(v -> actions(u));
        content.addView(row, Screen.matchWrap());
        Screen.divider(this, content);
    }

    private void actions(User u) {
        String[] items = {"Рөлін өзгерту", "Құпиясөзді ауыстыру", "Жою"};
        new AlertDialog.Builder(this)
                .setTitle(u.getFullName())
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        changeRole(u);
                    } else if (which == 1) {
                        resetPassword(u);
                    } else {
                        delete(u);
                    }
                })
                .setNegativeButton("Жабу", null)
                .show();
    }

    private void changeRole(User u) {
        String[] titles = new String[User.ROLES.length];
        int checked = 0;
        for (int i = 0; i < User.ROLES.length; i++) {
            titles[i] = User.roleTitle(User.ROLES[i]);
            if (User.ROLES[i].equals(u.getRole())) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Рөлі")
                .setSingleChoiceItems(titles, checked, (d, which) -> {
                    String role = User.ROLES[which];
                    if (u.isOwner() && !role.equals(User.ADMIN) && db.ownerCount() <= 1) {
                        Toast.makeText(this, "Кемінде бір әкімші қалуы керек", Toast.LENGTH_LONG).show();
                    } else {
                        db.setRole(u, role);
                        render();
                    }
                    d.dismiss();
                })
                .show();
    }

    private void resetPassword(User u) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        TextInputEditText pass = input(box, "Жаңа құпиясөз (кемінде 6 таңба)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("@" + u.getUsername())
                .setView(box)
                .setPositiveButton("Сақтау", null)
                .setNegativeButton("Болдырмау", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String p = String.valueOf(pass.getText());
            if (p.length() < 6) {
                pass.setError("Кемінде 6 таңба");
                return;
            }
            db.setPassword(u, p);
            Toast.makeText(this, "Құпиясөз ауыстырылды", Toast.LENGTH_SHORT).show();
            d.dismiss();
        }));
        d.show();
    }

    private void delete(User u) {
        if (u.getId() == me.getId()) {
            Toast.makeText(this, "Өз аккаунтыңызды жоюға болмайды", Toast.LENGTH_SHORT).show();
            return;
        }
        if (u.isOwner() && db.ownerCount() <= 1) {
            Toast.makeText(this, "Соңғы әкімшіні жоюға болмайды", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Аккаунтты жою")
                .setMessage(u.getFullName() + " (@" + u.getUsername() + ") жүйеге кіре алмайды. "
                        + "Брондаулары сақталады.")
                .setPositiveButton("Жою", (d, w) -> {
                    db.deleteUser(u.getId());
                    render();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void addUser() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        TextInputEditText name = input(box, "Аты-жөні", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        TextInputEditText login = input(box, "Логин (латынша)", InputType.TYPE_CLASS_TEXT);
        TextInputEditText pass = input(box, "Құпиясөз (кемінде 6 таңба)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Spinner role = new Spinner(this);
        String[] titles = new String[STAFF_ROLES.length];
        for (int i = 0; i < STAFF_ROLES.length; i++) {
            titles[i] = User.roleTitle(STAFF_ROLES[i]);
        }
        role.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, titles));
        box.addView(role, Screen.matchWrap());

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Жаңа қызметкер")
                .setView(box)
                .setPositiveButton("Қосу", null)
                .setNegativeButton("Болдырмау", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = String.valueOf(name.getText()).trim();
            String l = String.valueOf(login.getText()).trim().toLowerCase(java.util.Locale.ROOT);
            String p = String.valueOf(pass.getText());
            if (n.length() < 2) {
                name.setError("Аты-жөнін жазыңыз");
                return;
            }
            if (!l.matches("[a-z0-9_.]{3,20}")) {
                login.setError("3–20 латын әрпі, сан, _ немесе .");
                return;
            }
            if (p.length() < 6) {
                pass.setError("Кемінде 6 таңба");
                return;
            }
            if (db.usernameExists(l)) {
                login.setError("Бұл логин бос емес");
                return;
            }
            db.createUser(l, p, STAFF_ROLES[role.getSelectedItemPosition()], n);
            Ui.confirmTone();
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
}
