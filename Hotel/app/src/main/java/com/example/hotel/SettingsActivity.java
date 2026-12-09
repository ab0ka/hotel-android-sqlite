package com.example.hotel;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Баптаулар (тек әкімші): қонақүй деректері, қызмет бағалары, жеңілдік,
 * маусымдық баға өзгерісі, есеп экспорты, сақтық көшірме және қалпына келтіру.
 */
public class SettingsActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_SETTINGS";
    private static final String BACKUP = "hotel_backup.db";

    private final Map<String, EditText> text = new LinkedHashMap<>();
    private final Map<String, EditText> numbers = new LinkedHashMap<>();
    private DbHelper db;
    private LinearLayout content;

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
        Ui.setupToolbar(this, "Баптаулар");
        db = new DbHelper(this);
        content = findViewById(R.id.content);

        Screen.display(this, content, "Қонақүй", 36);
        field(Prefs.HOTEL_NAME, "Атауы", Prefs.hotelName(this), false);
        field(Prefs.HOTEL_PHONE, "Телефон", Prefs.hotelPhone(this), false);
        field(Prefs.HOTEL_ADDRESS, "Мекенжайы", Prefs.hotelAddress(this), false);
        field(Prefs.HOTEL_LAT, "Ендік (latitude), карта үшін", Prefs.hotelLat(this), false);
        field(Prefs.HOTEL_LNG, "Бойлық (longitude)", Prefs.hotelLng(this), false);
        Screen.caption(this, content, "Координатты Google Maps-тан алыңыз: нүктені ұзақ басып, санды көшіріңіз.");
        field(Prefs.CHECKIN_TIME, "Қоныстану уақыты", Prefs.checkinTime(this), false);
        field(Prefs.CHECKOUT_TIME, "Шығу уақыты", Prefs.checkoutTime(this), false);

        Screen.section(this, content, "Қызметтер мен жеңілдік");
        field(Prefs.BREAKFAST, "Таңғы ас, тг (адам/тәулік)", String.valueOf(Prefs.breakfastPrice(this)), true);
        field(Prefs.TRANSFER, "Трансфер, тг", String.valueOf(Prefs.transferPrice(this)), true);
        field(Prefs.DISCOUNT_NIGHTS, "Жеңілдік неше тәуліктен", String.valueOf(Prefs.discountNights(this)), true);
        field(Prefs.DISCOUNT_PCT, "Жеңілдік, %", String.valueOf(Prefs.discountPct(this)), true);
        field(Prefs.WEEKEND_PCT, "Демалыс түндері (жм, сб) үстеме, %", String.valueOf(Prefs.weekendPct(this)), true);
        Screen.caption(this, content, "Жаңа бағалар тек жаңа брондауларға қолданылады.");

        findViewById(R.id.bottomBar).setVisibility(android.view.View.VISIBLE);
        android.widget.TextView save = findViewById(R.id.btnBottom);
        save.setText("Сақтау");
        save.setOnClickListener(v -> save());

        Screen.section(this, content, "Маусымдық баға");
        Screen.caption(this, content, "Барлық нөмірдің бағасын бірден өзгерту (500 тг-ге дейін дөңгелектеледі).");
        Screen.outlineButton(this, content, "Бағаларды +10 % (жоғары маусым)", v -> prices(10));
        Screen.outlineButton(this, content, "Бағаларды −10 % (төмен маусым)", v -> prices(-10));
        Screen.outlineButton(this, content, "Өз пайызым…", v -> customPrices());

        Screen.section(this, content, "Промокодтар");
        promoBox = new LinearLayout(this);
        promoBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(promoBox);
        renderPromos();
        Screen.outlineButton(this, content, "+ Жаңа промокод", v -> addPromo());

        Screen.section(this, content, "Хабарландырулар");
        com.google.android.material.materialswitch.MaterialSwitch digest =
                new com.google.android.material.materialswitch.MaterialSwitch(this);
        digest.setText("Таңғы есеп 08:00 (келетіндер, кететіндер, жинау)");
        digest.setTextColor(getColor(R.color.ink));
        digest.setChecked(Prefs.morningDigest(this));
        digest.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
        digest.setOnCheckedChangeListener((b, on) -> {
            Prefs.putBool(this, Prefs.MORNING_DIGEST, on);
            MorningDigest.schedule(this);
        });
        content.addView(digest, Screen.matchWrap());
        Screen.outlineButton(this, content, "Есепті қазір жіберу", v -> {
            if (!MorningDigest.post(this)) {
                Toast.makeText(this, "Хабарландыруға рұқсат беріңіз (жүйе баптаулары)",
                        Toast.LENGTH_LONG).show();
            }
        });

        Screen.section(this, content, "Деректер");
        Screen.outlineButton(this, content, "Есепті жіберу (CSV)", v -> Ui.share(this,
                Prefs.hotelName(this) + ": есеп " + Dates.today(), db.reportCsv()));
        Screen.outlineButton(this, content, "Сақтық көшірме жасау", v -> backup());
        Screen.outlineButton(this, content, "Көшірмеден қалпына келтіру", v -> restore());
        File f = backupFile();
        Screen.caption(this, content, f.exists() ? "Соңғы көшірме: " + DateFormat.getDateTimeInstance()
                .format(new Date(f.lastModified())) + ", " + f.length() / 1024 + " КБ"
                : "Көшірме әлі жасалмаған.");

        Screen.section(this, content, "Қосымша туралы");
        Screen.body(this, content, "Қонақүй Pro · нұсқа " + BuildConfigInfo.version(this)
                + "\nДеректер тек осы құрылғыда сақталады (SQLite), интернет қажет емес.");
    }

    private LinearLayout promoBox;

    private void renderPromos() {
        promoBox.removeAllViews();
        LinearLayout panel = Screen.panel(this, promoBox);
        java.util.List<DbHelper.Promo> list = db.promos();
        if (list.isEmpty()) {
            StatsViews.addPair(this, panel, "Промокод жоқ", "—");
        }
        for (DbHelper.Promo p : list) {
            int before = panel.getChildCount();
            StatsViews.addPair(this, panel, p.code + "\n" + p.uses + (p.maxUses > 0 ? " / " + p.maxUses : "")
                    + " рет қолданылды" + (p.active ? "" : " · өшірулі"), "−" + p.pct + " %");
            android.view.View row = panel.getChildAt(before);
            row.setAlpha(p.usable() ? 1f : 0.5f);
            row.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle(p.code)
                    .setItems(new String[]{p.active ? "Өшіру" : "Қосу", "Жою",
                            "Қонақтарға жіберу"}, (d, w) -> {
                        if (w == 0) {
                            db.setPromoActive(p.code, !p.active);
                        } else if (w == 1) {
                            db.deletePromo(p.code);
                        } else {
                            Ui.share(this, "Промокод", Prefs.hotelName(this) + ": " + p.code
                                    + " промокодымен брондауға −" + p.pct + " % жеңілдік! "
                                    + Prefs.hotelPhone(this));
                        }
                        renderPromos();
                    })
                    .show());
        }
    }

    private void addPromo() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        EditText code = new EditText(this);
        code.setHint("Код, мысалы SUMMER25");
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        EditText pct = new EditText(this);
        pct.setHint("Жеңілдік, % (1–50)");
        pct.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText max = new EditText(this);
        max.setHint("Ең көп қолдану (0 — шексіз)");
        max.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(code, Screen.matchWrap());
        box.addView(pct, Screen.matchWrap());
        box.addView(max, Screen.matchWrap());
        new AlertDialog.Builder(this)
                .setTitle("Жаңа промокод")
                .setView(box)
                .setPositiveButton("Сақтау", (d, w) -> {
                    String c = code.getText().toString().trim();
                    int p;
                    int m;
                    try {
                        p = Integer.parseInt(pct.getText().toString().trim());
                        String ms = max.getText().toString().trim();
                        m = ms.isEmpty() ? 0 : Integer.parseInt(ms);
                    } catch (NumberFormatException e) {
                        p = 0;
                        m = 0;
                    }
                    if (!c.matches("[A-Za-z0-9]{3,16}") || p < 1 || p > 50) {
                        Toast.makeText(this, "Код: 3–16 латын әрпі/сан, жеңілдік 1–50 %",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    db.savePromo(c, p, m);
                    renderPromos();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void field(String key, String hint, String value, boolean number) {
        TextInputLayout til = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint(hint);
        til.setBoxCornerRadii(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        TextInputEditText e = new TextInputEditText(til.getContext());
        e.setText(value);
        e.setSingleLine(true);
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        til.addView(e);
        LinearLayout.LayoutParams lp = Screen.matchWrap();
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        content.addView(til, lp);
        (number ? numbers : text).put(key, e);
    }

    private void save() {
        for (Map.Entry<String, EditText> e : numbers.entrySet()) {
            int v;
            try {
                v = Integer.parseInt(e.getValue().getText().toString().trim());
            } catch (NumberFormatException ex) {
                e.getValue().setError("Сан жазыңыз");
                return;
            }
            if (v < 0 || (e.getKey().equals(Prefs.DISCOUNT_PCT) && v > 90)
                    || (e.getKey().equals(Prefs.WEEKEND_PCT) && v > 200)
                    || (e.getKey().equals(Prefs.DISCOUNT_NIGHTS) && v < 1)) {
                e.getValue().setError("Мән дұрыс емес");
                return;
            }
        }
        for (Map.Entry<String, EditText> e : text.entrySet()) {
            String v = e.getValue().getText().toString().trim();
            if (v.isEmpty()) {
                e.getValue().setError("Толтырыңыз");
                return;
            }
            if ((e.getKey().equals(Prefs.HOTEL_LAT) || e.getKey().equals(Prefs.HOTEL_LNG))
                    && !v.matches("-?\\d{1,3}\\.\\d{3,8}")) {
                e.getValue().setError("Мысалы: 51.129995");
                return;
            }
            if ((e.getKey().equals(Prefs.CHECKIN_TIME) || e.getKey().equals(Prefs.CHECKOUT_TIME))
                    && !v.matches("([01]\\d|2[0-3]):[0-5]\\d")) {
                e.getValue().setError("Уақыт пішімі: 14:00");
                return;
            }
        }
        for (Map.Entry<String, EditText> e : numbers.entrySet()) {
            Prefs.putInt(this, e.getKey(), Integer.parseInt(e.getValue().getText().toString().trim()));
        }
        for (Map.Entry<String, EditText> e : text.entrySet()) {
            Prefs.putString(this, e.getKey(), e.getValue().getText().toString().trim());
        }
        Ui.confirmTone();
        Toast.makeText(this, "Баптаулар сақталды", Toast.LENGTH_SHORT).show();
        Log.i(TAG, "Баптаулар сақталды");
        finish();
    }

    private void prices(int pct) {
        new AlertDialog.Builder(this)
                .setTitle("Бағаларды өзгерту")
                .setMessage("Барлық нөмірдің бағасы " + (pct > 0 ? "+" : "") + pct + " % өзгереді. "
                        + "Бұрынғы брондаулардың құны өзгермейді.")
                .setPositiveButton("Өзгерту", (d, w) -> {
                    int rows = db.changeAllPrices(pct, null);
                    Toast.makeText(this, rows + " нөмірдің бағасы жаңарды", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void customPrices() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setHint("мысалы, 15 немесе -20");
        LinearLayout box = new LinearLayout(this);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        box.addView(input, Screen.matchWrap());
        new AlertDialog.Builder(this)
                .setTitle("Пайыз")
                .setView(box)
                .setPositiveButton("Жалғастыру", (d, w) -> {
                    try {
                        int pct = Integer.parseInt(input.getText().toString().trim());
                        if (pct <= -90 || pct > 300 || pct == 0) {
                            throw new NumberFormatException();
                        }
                        prices(pct);
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "−89 мен 300 арасындағы сан жазыңыз",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private File backupFile() {
        File dir = getExternalFilesDir(null);
        return new File(dir == null ? getFilesDir() : dir, BACKUP);
    }

    private void backup() {
        File src = getDatabasePath(DbHelper.dbName());
        File dst = backupFile();
        try {
            copy(src, dst);
            Log.i(TAG, "Сақтық көшірме: " + dst.getAbsolutePath() + ", " + dst.length() + " байт");
            new AlertDialog.Builder(this)
                    .setTitle("Көшірме сақталды")
                    .setMessage(dst.getName() + ", " + dst.length() / 1024 + " КБ\n\n"
                            + dst.getAbsolutePath())
                    .setPositiveButton("Жақсы", (d, w) -> recreate())
                    .show();
        } catch (IOException e) {
            Log.e(TAG, "Көшірме қатесі", e);
            Toast.makeText(this, "Көшірме жасалмады: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void restore() {
        File src = backupFile();
        if (!src.exists() || !isSqlite(src)) {
            Toast.makeText(this, "Сақтық көшірме табылмады", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Қалпына келтіру")
                .setMessage("Қазіргі деректер " + DateFormat.getDateTimeInstance()
                        .format(new Date(src.lastModified())) + " көшірмесімен ауыстырылады.")
                .setPositiveButton("Қалпына келтіру", (d, w) -> {
                    db.close();
                    try {
                        copy(src, getDatabasePath(DbHelper.dbName()));
                        Log.w(TAG, "База көшірмеден қалпына келтірілді");
                        Toast.makeText(this, "Деректер қалпына келтірілді", Toast.LENGTH_LONG).show();
                        Intent i = new Intent(this, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                        finish();
                    } catch (IOException e) {
                        Log.e(TAG, "Қалпына келтіру қатесі", e);
                        Toast.makeText(this, "Қате: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    /** Файлдың басы «SQLite format 3» болуы керек: кез келген файлды базаға жазбаймыз. */
    private static boolean isSqlite(File f) {
        byte[] head = new byte[15];
        try (InputStream in = new FileInputStream(f)) {
            return in.read(head) == 15 && new String(head, "US-ASCII").equals("SQLite format 3");
        } catch (IOException e) {
            return false;
        }
    }

    private static void copy(File from, File to) throws IOException {
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }
    }

    /** versionName манифесттен (BuildConfig генерациясыз). */
    static final class BuildConfigInfo {
        static String version(android.content.Context c) {
            try {
                return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "?";
            }
        }
    }
}
