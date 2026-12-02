package com.example.hotel;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Бір тұрақтың картасы: қонақ, күндер, есеп, төлем және әрекеттер.
 *
 * Әкімші: қоныстандыру → шығару, төлем қабылдау, ұзарту, бас тарту, жою, ескертпе.
 * Клиент: ваучерді бөлісу, қонақүйге қоңырау, қоныстанғанға дейін бас тарту.
 */
public class BookingActivity extends AppCompatActivity {

    private static final String TAG = "HOTEL_BOOKING";
    public static final String EXTRA_BOOKING = "booking_id";

    private DbHelper db;
    private User me;
    private int bookingId;
    private Booking b;

    public static void open(Context c, int bookingId) {
        Intent i = new Intent(c, BookingActivity.class);
        i.putExtra(EXTRA_BOOKING, bookingId);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = Session.current(this);
        if (me == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_booking);
        Ui.setupToolbar(this, "Тұрақ");
        db = new DbHelper(this);
        bookingId = getIntent().getIntExtra(EXTRA_BOOKING, -1);
        load();
    }

    private void load() {
        b = db.bookingById(bookingId);
        if (b == null || (!me.isAdmin() && b.getUserId() != me.getId())) {
            Toast.makeText(this, "Брондау табылмады", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        Log.i(TAG, "Тұрақ " + b.code() + ": " + b.getStatus() + ", қалдық " + b.balance());

        ((TextView) findViewById(R.id.txtGuest)).setText(b.getGuest());
        LinearLayout chips = findViewById(R.id.rowChips);
        chips.removeAllViews();
        addChip(chips, b.code(), getColor(R.color.muted));
        addChip(chips, b.statusTitle(), getColor(b.statusColor()));
        if (b.balance() > 0) {
            addChip(chips, "қарыз " + RoomAdapter.money(b.balance()) + " тг", getColor(R.color.warm));
        } else if (!b.isCancelled()) {
            addChip(chips, "толық төленді", getColor(R.color.stain_2));
        }

        ((TextView) findViewById(R.id.txtDates)).setText(Dates.range(b.getCheckin(),
                b.getCheckout()) + " · " + b.getNights() + " тәулік");

        LinearLayout stay = findViewById(R.id.boxStay);
        stay.removeAllViews();
        StatsViews.addPair(this, stay, "Нөмір", "№" + b.getRoomNumber() + " · " + b.getRoomCategory());
        StatsViews.addPair(this, stay, "Келу", Dates.pretty(b.getCheckin()) + ", "
                + (b.getArrival().isEmpty() ? Prefs.checkinTime(this) : b.getArrival()));
        StatsViews.addPair(this, stay, "Кету", Dates.pretty(b.getCheckout()) + ", "
                + Prefs.checkoutTime(this));
        StatsViews.addPair(this, stay, "Адам саны", String.valueOf(b.getPersons()));
        StatsViews.addPair(this, stay, "Телефон", b.getPhone().isEmpty() ? "—" : b.getPhone());
        StatsViews.addPair(this, stay, "Төлем түрі", b.getPay().isEmpty() ? "—" : b.getPay());
        if (b.hasBreakfast() || b.hasTransfer()) {
            StatsViews.addPair(this, stay, "Қызметтер", b.servicesText());
        }
        StatsViews.addPair(this, stay, "Брондалған күні", Dates.pretty(b.getDate()));

        LinearLayout money = findViewById(R.id.boxMoney);
        money.removeAllViews();
        int roomPart = b.getCost() - b.getExtras() + b.getDiscount();
        StatsViews.addPair(this, money, "Тұру", RoomAdapter.money(roomPart) + " тг");
        if (b.getExtras() > 0) {
            StatsViews.addPair(this, money, "Қосымша қызметтер",
                    RoomAdapter.money(b.getExtras()) + " тг");
        }
        if (b.getDiscount() > 0) {
            StatsViews.addPair(this, money, "Жеңілдік", "−" + RoomAdapter.money(b.getDiscount()) + " тг");
        }
        StatsViews.addPair(this, money, "Барлығы", RoomAdapter.money(b.getCost()) + " тг");
        StatsViews.addPair(this, money, "Төленді", RoomAdapter.money(b.getPaid()) + " тг");
        StatsViews.addPair(this, money, "Қалдық", RoomAdapter.money(b.balance()) + " тг");

        LinearProgressIndicator bar = findViewById(R.id.barPaid);
        bar.setProgressCompat(b.getCost() == 0 ? 1000 : (int) (b.getPaid() * 1000L / b.getCost()),
                Ui.animationsOn(this));

        TextView note = findViewById(R.id.txtNote);
        note.setText(b.getNote().isEmpty() ? "Ескертпе жоқ." : b.getNote());
        note.setAlpha(b.getNote().isEmpty() ? 0.6f : 1f);

        renderCharges();
        android.graphics.Bitmap qr = Documents.qr(Documents.qrText(this, b), 360,
                0xFF141210, 0xFFF5EFE4);
        ((android.widget.ImageView) findViewById(R.id.imgQr)).setImageBitmap(qr);
        ((TextView) findViewById(R.id.txtQr)).setText("Ваучер " + b.code() + "\nҚонақ келгенде "
                + "QR кодты ресепшнге көрсетеді. Кодта нөмір мен күндер бар."
                + (b.getPromo().isEmpty() ? "" : "\nПромокод: " + b.getPromo()));

        setupActions();
    }

    /** Шоттағы қызметтер тізімі: ұзақ басу — жою (тек қызметкер). */
    private void renderCharges() {
        LinearLayout box = findViewById(R.id.boxCharges);
        box.removeAllViews();
        java.util.List<DbHelper.Charge> list = db.chargesOf(b.getId());
        if (list.isEmpty()) {
            StatsViews.addPair(this, box, "Қосымша қызмет жоқ", "—");
        }
        for (DbHelper.Charge ch : list) {
            int before = box.getChildCount();
            StatsViews.addPair(this, box, ch.title + " · " + Dates.shortDate(ch.date),
                    RoomAdapter.money(ch.amount) + " тг");
            View row = box.getChildAt(before);
            if (me.isAdmin() && !b.isOut()) {
                row.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Қызметті алып тастау")
                            .setMessage(ch.title + ", " + RoomAdapter.money(ch.amount) + " тг")
                            .setPositiveButton("Алып тастау", (d, w) -> {
                                db.deleteCharge(ch);
                                load();
                            })
                            .setNegativeButton("Болдырмау", null)
                            .show();
                    return true;
                });
            }
        }
    }

    /** Қызмет қосу: дайын тізім (минибар, SPA...) немесе өз атауы мен бағасы. */
    private void addCharge() {
        String[] items = new String[DbHelper.SERVICE_NAMES.length + 1];
        for (int i = 0; i < DbHelper.SERVICE_NAMES.length; i++) {
            items[i] = DbHelper.SERVICE_NAMES[i] + " — " + RoomAdapter.money(DbHelper.SERVICE_PRICES[i]) + " тг";
        }
        items[items.length - 1] = "Басқа қызмет…";
        new AlertDialog.Builder(this)
                .setTitle("Шотқа қосу")
                .setItems(items, (d, which) -> {
                    if (which < DbHelper.SERVICE_NAMES.length) {
                        db.addCharge(b.getId(), DbHelper.SERVICE_NAMES[which], DbHelper.SERVICE_PRICES[which]);
                        Ui.confirmTone();
                        load();
                    } else {
                        customCharge();
                    }
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void customCharge() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        EditText title = new EditText(this);
        title.setHint("Атауы");
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText amount = new EditText(this);
        amount.setHint("Бағасы, тг");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);
        box.addView(title, Screen.matchWrap());
        box.addView(amount, Screen.matchWrap());
        new AlertDialog.Builder(this)
                .setTitle("Басқа қызмет")
                .setView(box)
                .setPositiveButton("Қосу", (d, w) -> {
                    String t = title.getText().toString().trim();
                    int a;
                    try {
                        a = Integer.parseInt(amount.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        a = 0;
                    }
                    if (t.isEmpty() || a <= 0) {
                        Toast.makeText(this, "Атауы мен бағасын жазыңыз", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    db.addCharge(b.getId(), t, a);
                    load();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void addChip(LinearLayout row, String text, int color) {
        TextView chip = Ui.chip(this, text, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(this, 8));
        row.addView(chip, lp);
    }

    private void setupActions() {
        boolean admin = me.isAdmin();
        MaterialButton primary = findViewById(R.id.btnPrimary);
        View pay = findViewById(R.id.btnPay);
        View extend = findViewById(R.id.btnExtend);
        View cancel = findViewById(R.id.btnCancel);
        View delete = findViewById(R.id.btnDelete);
        View noteBtn = findViewById(R.id.btnNote);
        MaterialButton call = findViewById(R.id.btnCall);
        MaterialButton share = findViewById(R.id.btnShare);
        View charge = findViewById(R.id.btnCharge);
        charge.setVisibility(admin && (b.isBooked() || b.isInHouse()) ? View.VISIBLE : View.GONE);
        charge.setOnClickListener(v -> addCharge());
        findViewById(R.id.btnPdf).setOnClickListener(v -> Documents.shareInvoicePdf(this, db, b));

        primary.setVisibility(View.GONE);
        if (admin && b.isBooked()) {
            primary.setVisibility(View.VISIBLE);
            primary.setText("Қоныстандыру");
            primary.setOnClickListener(v -> checkIn());
        } else if (admin && b.isInHouse()) {
            primary.setVisibility(View.VISIBLE);
            primary.setText(b.balance() > 0 ? "Есеп айырысып, шығару" : "Шығару");
            primary.setOnClickListener(v -> checkOut());
        }

        pay.setVisibility(admin && b.balance() > 0 ? View.VISIBLE : View.GONE);
        pay.setOnClickListener(v -> takePayment());
        extend.setVisibility(admin && (b.isBooked() || b.isInHouse()) ? View.VISIBLE : View.GONE);
        extend.setOnClickListener(v -> extend());
        cancel.setVisibility(b.isBooked() ? View.VISIBLE : View.GONE);
        cancel.setOnClickListener(v -> cancel());
        delete.setVisibility(me.isOwner() ? View.VISIBLE : View.GONE);
        delete.setOnClickListener(v -> delete());
        noteBtn.setVisibility(admin ? View.VISIBLE : View.GONE);
        noteBtn.setOnClickListener(v -> editNote());

        share.setText(admin ? "Шотты жіберу" : "Ваучерді бөлісу");
        share.setOnClickListener(v -> Ui.share(this, Prefs.hotelName(this) + ": " + b.code(),
                invoice(this, b)));
        call.setText(admin ? "Қонаққа қоңырау" : "Қонақүйге қоңырау");
        call.setOnClickListener(v -> Ui.dial(this, admin ? b.getPhone() : Prefs.hotelPhone(this)));
    }

    private void checkIn() {
        Room r = db.roomById(b.getRoomId());
        String msg = "№" + b.getRoomNumber() + " нөміріне " + b.getGuest() + " қоныстандырылады.";
        if (r != null && r.isDirty()) {
            msg += "\n\nНазар аударыңыз: нөмір әлі жиналмаған.";
        }
        if (b.getCheckin().compareTo(Dates.today()) > 0) {
            msg += "\n\nКелу күні " + Dates.pretty(b.getCheckin()) + ", ерте қоныстандыру.";
        }
        new AlertDialog.Builder(this)
                .setTitle("Қоныстандыру")
                .setMessage(msg)
                .setPositiveButton("Қоныстандыру", (d, w) -> {
                    if (db.checkIn(b.getId())) {
                        Ui.confirmTone();
                        Toast.makeText(this, b.getGuest() + " қоныстандырылды",
                                Toast.LENGTH_SHORT).show();
                    }
                    load();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void checkOut() {
        if (b.balance() > 0) {
            new AlertDialog.Builder(this)
                    .setTitle("Төленбеген қалдық")
                    .setMessage("Қалдық " + RoomAdapter.money(b.balance())
                            + " тг. Толық төлемді қабылдап, қонақты шығарамыз ба?")
                    .setPositiveButton("Төлеп, шығару", (d, w) -> takePayment(true))
                    .setNeutralButton("Қарызбен шығару", (d, w) -> doCheckOut())
                    .setNegativeButton("Болдырмау", null)
                    .show();
        } else {
            doCheckOut();
        }
    }

    private void doCheckOut() {
        if (db.checkOut(b.getId())) {
            Ui.confirmTone();
            Toast.makeText(this, "Қонақ шықты. №" + b.getRoomNumber() + " жинауға жіберілді",
                    Toast.LENGTH_LONG).show();
        }
        load();
    }

    private void takePayment() {
        takePayment(false);
    }

    /** Төлем: сомасы және тәсілі (қолма-қол / карта / Kaspi); thenCheckOut — сосын шығару. */
    private void takePayment(boolean thenCheckOut) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(b.balance()));
        input.setSelectAllOnFocus(true);
        android.widget.RadioGroup methods = new android.widget.RadioGroup(this);
        methods.setOrientation(android.widget.RadioGroup.HORIZONTAL);
        for (int i = 0; i < DbHelper.PAY_METHODS.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setId(View.generateViewId());
            rb.setText(DbHelper.PAY_METHODS[i]);
            rb.setTag(DbHelper.PAY_METHODS[i]);
            rb.setButtonTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.accent)));
            methods.addView(rb, new android.widget.RadioGroup.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (DbHelper.PAY_METHODS[i].equals(b.getPay()) || i == 0) {
                methods.check(rb.getId());
            }
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        box.addView(methods, Screen.matchWrap());
        new AlertDialog.Builder(this)
                .setTitle("Төлем, тг")
                .setMessage("Қалдық: " + RoomAdapter.money(b.balance()) + " тг")
                .setView(box)
                .setPositiveButton("Қабылдау", (d, w) -> {
                    int amount;
                    try {
                        amount = Integer.parseInt(input.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        amount = 0;
                    }
                    if (amount <= 0) {
                        Toast.makeText(this, "Соманы дұрыс жазыңыз", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    View sel = methods.findViewById(methods.getCheckedRadioButtonId());
                    String method = sel == null ? DbHelper.PAY_METHODS[0] : (String) sel.getTag();
                    db.addPayment(b.getId(), Math.min(amount, b.balance()), method);
                    Ui.confirmTone();
                    if (thenCheckOut) {
                        doCheckOut();
                    } else {
                        load();
                    }
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void extend() {
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(1);
        picker.setMaxValue(14);
        picker.setValue(1);
        new AlertDialog.Builder(this)
                .setTitle("Неше тәулікке ұзартамыз?")
                .setView(picker)
                .setPositiveButton("Ұзарту", (d, w) -> {
                    int n = picker.getValue();
                    if (db.extendStay(b.getId(), n)) {
                        Toast.makeText(this, "Тұрақ " + n + " тәулікке ұзартылды",
                                Toast.LENGTH_SHORT).show();
                    } else {
                        String next = Dates.pretty(b.getCheckout());
                        Toast.makeText(this, "Ұзарту мүмкін емес: " + next
                                + " бастап нөмір басқа қонаққа брондалған", Toast.LENGTH_LONG).show();
                    }
                    load();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void cancel() {
        new AlertDialog.Builder(this)
                .setTitle("Брондаудан бас тарту")
                .setMessage(Dates.range(b.getCheckin(), b.getCheckout()) + ", №"
                        + b.getRoomNumber() + ". Нөмір басқа қонақтарға босатылады.")
                .setPositiveButton("Бас тарту", (d, w) -> {
                    db.cancel(b.getId());
                    Toast.makeText(this, "Брондау жойылды", Toast.LENGTH_SHORT).show();
                    load();
                })
                .setNegativeButton("Жабу", null)
                .show();
    }

    private void delete() {
        new AlertDialog.Builder(this)
                .setTitle("Жазбаны жою")
                .setMessage("«" + b.getGuest() + "» тұрағы базадан толық жойылады. Бұл әрекетті "
                        + "қайтаруға болмайды.")
                .setPositiveButton("Жою", (d, w) -> {
                    db.deleteBooking(b.getId());
                    Toast.makeText(this, "Жазба жойылды", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    private void editNote() {
        EditText input = new EditText(this);
        input.setText(b.getNote());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Ескертпе")
                .setView(box)
                .setPositiveButton("Сақтау", (d, w) -> {
                    db.updateNote(b.getId(), input.getText().toString().trim());
                    load();
                })
                .setNegativeButton("Болдырмау", null)
                .show();
    }

    /** Шот / ваучер мәтіні: мессенджер не пошта арқылы жіберіледі. */
    static String invoice(Context c, Booking b) {
        int roomPart = b.getCost() - b.getExtras() + b.getDiscount();
        StringBuilder sb = new StringBuilder();
        sb.append(Prefs.hotelName(c)).append('\n')
                .append(Prefs.hotelAddress(c)).append(" · ").append(Prefs.hotelPhone(c))
                .append("\n\n")
                .append("ШОТ / ВАУЧЕР ").append(b.code()).append('\n')
                .append("Қонақ: ").append(b.getGuest()).append('\n');
        if (!b.getPhone().isEmpty()) {
            sb.append("Телефон: ").append(b.getPhone()).append('\n');
        }
        sb.append("Нөмір: №").append(b.getRoomNumber()).append(" · ").append(b.getRoomCategory())
                .append('\n')
                .append("Келу: ").append(Dates.pretty(b.getCheckin())).append(", ")
                .append(b.getArrival().isEmpty() ? Prefs.checkinTime(c) : b.getArrival()).append('\n')
                .append("Кету: ").append(Dates.pretty(b.getCheckout())).append(", ")
                .append(Prefs.checkoutTime(c)).append('\n')
                .append("Тәулік: ").append(b.getNights()).append(" · Адам: ")
                .append(b.getPersons()).append("\n\n")
                .append("Тұру: ").append(RoomAdapter.money(roomPart)).append(" тг\n");
        if (b.getExtras() > 0) {
            sb.append("Қосымша (").append(b.servicesText()).append("): ")
                    .append(RoomAdapter.money(b.getExtras())).append(" тг\n");
        }
        if (b.getDiscount() > 0) {
            sb.append("Жеңілдік: −").append(RoomAdapter.money(b.getDiscount())).append(" тг\n");
        }
        sb.append("БАРЛЫҒЫ: ").append(RoomAdapter.money(b.getCost())).append(" тг\n")
                .append("Төленді: ").append(RoomAdapter.money(b.getPaid())).append(" тг\n")
                .append("Қалдық: ").append(RoomAdapter.money(b.balance())).append(" тг\n")
                .append("Күйі: ").append(b.statusTitle()).append("\n")
                .append("Карта: ").append(HotelMapActivity.mapLink(c)).append("\n\n")
                .append("Рақмет! Сізді күтеміз.");
        return sb.toString();
    }
}
