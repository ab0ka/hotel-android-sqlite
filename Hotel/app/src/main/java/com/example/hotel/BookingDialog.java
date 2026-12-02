package com.example.hotel;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.ToggleButton;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Брондау диалогы: нөмір экранынан да, күнтізбеден де, бос нөмір іздеуден де ашылады.
 *
 * Виджеттер: DatePicker, TimePicker, SeekBar, CheckBox, ToggleButton, RadioButton.
 * Әр өзгерісте екі нәрсе қайта есептеледі:
 *   1) құны (Pricing: тұру + таңғы ас + трансфер − жеңілдік);
 *   2) нөмірдің бос-бос еместігі (DbHelper.conflicts) — бос болмаса «Қосу» сөнеді
 *      және ең жақын бос күнге ауысу ұсынылады.
 */
public final class BookingDialog {

    private static final String TAG = "HOTEL_BOOK";

    public interface Done {
        void onBooked(long bookingId);
    }

    private BookingDialog() {
    }

    public static void show(Activity a, DbHelper db, User me, Room room,
                            String presetDate, int presetNights, int presetPersons, Done done) {
        View view = a.getLayoutInflater().inflate(R.layout.dialog_booking, null);
        EditText editGuest = view.findViewById(R.id.editGuest);
        EditText editPhone = view.findViewById(R.id.editPhone);
        EditText editPersons = view.findViewById(R.id.editPersons);
        EditText editNote = view.findViewById(R.id.editNote);
        EditText editPromo = view.findViewById(R.id.editPromo);
        com.google.android.material.textfield.TextInputLayout tilPromo =
                view.findViewById(R.id.tilPromo);
        Button btnDate = view.findViewById(R.id.btnDate);
        Button btnTime = view.findViewById(R.id.btnTime);
        Button btnNextFree = view.findViewById(R.id.btnNextFree);
        SeekBar seek = view.findViewById(R.id.seekNights);
        TextView txtNights = view.findViewById(R.id.txtNights);
        TextView txtAvail = view.findViewById(R.id.txtAvailability);
        CheckBox chkBreakfast = view.findViewById(R.id.chkBreakfast);
        CheckBox chkPaid = view.findViewById(R.id.chkPaid);
        ToggleButton tglTransfer = view.findViewById(R.id.tglTransfer);
        RadioGroup radioPay = view.findViewById(R.id.radioPay);
        TextView txtPreview = view.findViewById(R.id.txtCostPreview);
        TextView txtPriceInfo = view.findViewById(R.id.txtPriceInfo);

        txtPriceInfo.setText("№" + room.getNumber() + " · " + room.getCategory() + ", "
                + RoomAdapter.money(room.getPrice()) + " тг тәулігіне, " + room.getBeds()
                + " төсек. Таңғы ас " + RoomAdapter.money(Prefs.breakfastPrice(a))
                + " тг/адам, трансфер " + RoomAdapter.money(Prefs.transferPrice(a)) + " тг.");
        if (!me.isAdmin()) {
            editGuest.setText(me.getFullName());
            editPhone.setText(db.lastPhoneOfUser(me.getId()));
            chkPaid.setText("Картамен алдын ала толық төлеймін");
        }
        editPersons.setText(String.valueOf(Math.max(1, Math.min(room.getBeds(),
                presetPersons > 0 ? presetPersons : 1))));

        final String today = Dates.today();
        final String[] date = {presetDate == null || presetDate.compareTo(today) < 0
                ? today : presetDate};
        final String[] time = {Prefs.checkinTime(a)};
        seek.setProgress(Math.max(0, Math.min(29, presetNights - 1)));
        btnTime.setText("Уақыт: " + time[0]);

        final AlertDialog[] holder = new AlertDialog[1];
        final String[] nextFree = {null};

        Runnable update = () -> {
            int n = seek.getProgress() + 1;
            int persons = parse(editPersons.getText().toString());
            String out = Dates.addDays(date[0], n);
            btnDate.setText(Dates.shortDate(date[0]) + ", " + Dates.weekday(date[0]));
            txtNights.setText(n + " тәулік · кету " + Dates.pretty(out) + ", "
                    + Prefs.checkoutTime(a));

            String code = editPromo.getText().toString().trim();
            int promoPct = db.promoPct(code);
            if (code.isEmpty()) {
                tilPromo.setHelperText(null);
                tilPromo.setError(null);
            } else if (promoPct > 0) {
                tilPromo.setError(null);
                tilPromo.setHelperText("✓ " + code.toUpperCase(Locale.ROOT) + ": −" + promoPct + " %");
            } else {
                tilPromo.setHelperText(null);
                tilPromo.setError("Промокод жарамсыз");
            }
            Pricing p = Pricing.of(a, room.getPrice(), date[0], n, persons, chkBreakfast.isChecked(),
                    tglTransfer.isChecked(), promoPct);
            String hint = p.discount == 0 && n < Prefs.discountNights(a)
                    ? "\n" + Prefs.discountNights(a) + " тәуліктен бастап "
                    + Prefs.discountPct(a) + " % жеңілдік" : "";
            txtPreview.setText(p.breakdown() + "\nБарлығы: " + RoomAdapter.money(p.total)
                    + " тг" + hint);

            List<Booking> busy = db.conflicts(room.getId(), date[0], out, -1);
            boolean free = busy.isEmpty() && !room.isRepair();
            if (room.isRepair()) {
                txtAvail.setText("✕ Нөмір жөндеуде, брондауға жабық");
                txtAvail.setTextColor(a.getColor(R.color.warn));
                btnNextFree.setVisibility(View.GONE);
            } else if (free) {
                txtAvail.setText("✓ Нөмір " + Dates.range(date[0], out) + " бос");
                txtAvail.setTextColor(a.getColor(R.color.stain_2));
                btnNextFree.setVisibility(View.GONE);
            } else {
                Booking b = busy.get(0);
                txtAvail.setText("✕ Бос емес: " + Dates.range(b.getCheckin(), b.getCheckout())
                        + (me.isAdmin() ? " — " + b.getGuest() : " брондалған"));
                txtAvail.setTextColor(a.getColor(R.color.warn));
                nextFree[0] = db.nextFreeDate(room.getId(), date[0], n);
                if (nextFree[0] != null) {
                    btnNextFree.setText("Ең жақын бос күн: " + Dates.pretty(nextFree[0])
                            + " → таңдау");
                    btnNextFree.setVisibility(View.VISIBLE);
                } else {
                    btnNextFree.setVisibility(View.GONE);
                }
            }
            if (holder[0] != null && holder[0].getButton(AlertDialog.BUTTON_POSITIVE) != null) {
                holder[0].getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(free);
            }
        };

        btnDate.setOnClickListener(v -> {
            Calendar c = Dates.parse(date[0]);
            DatePickerDialog dp = new DatePickerDialog(a, (picker, y, m, d) -> {
                date[0] = Dates.iso(y, m, d);
                update.run();
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            dp.getDatePicker().setMinDate(Dates.parse(today).getTimeInMillis() - 43_200_000L);
            dp.show();
        });

        btnTime.setOnClickListener(v -> new TimePickerDialog(a, (tp, h, mi) -> {
            time[0] = String.format(Locale.US, "%02d:%02d", h, mi);
            btnTime.setText("Уақыт: " + time[0]);
        }, 14, 0, true).show());

        btnNextFree.setOnClickListener(v -> {
            if (nextFree[0] != null) {
                date[0] = nextFree[0];
                update.run();
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                update.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        chkBreakfast.setOnCheckedChangeListener((b, c) -> update.run());
        editPromo.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                update.run();
            }
        });
        tglTransfer.setOnCheckedChangeListener((b, c) -> update.run());
        editPersons.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                update.run();
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("Брондау: №" + room.getNumber())
                .setView(view)
                .setPositiveButton("Брондау", null)
                .setNegativeButton("Болдырмау", null)
                .create();
        holder[0] = dialog;

        // Қате болса диалог жабылмайды, енгізілген мәліметтер жоғалмайды
        dialog.setOnShowListener(d -> {
            update.run();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String guest = editGuest.getText().toString().trim();
                String phone = editPhone.getText().toString().trim();
                if (guest.length() < 2) {
                    warn(a, "Қонақтың аты-жөнін жазыңыз");
                    return;
                }
                if (!phone.isEmpty() && phone.replaceAll("[^0-9]", "").length() < 10) {
                    warn(a, "Телефон нөмірі толық емес (кемінде 10 сан)");
                    return;
                }
                int persons = parse(editPersons.getText().toString());
                if (persons <= 0 || persons > room.getBeds()) {
                    Log.w(TAG, "Адам саны артық: " + persons + " > төсек " + room.getBeds());
                    warn(a, "Адам саны 1-ден " + room.getBeds() + "-ге дейін болуы керек");
                    return;
                }
                if (date[0].compareTo(Dates.today()) < 0) {
                    warn(a, "Келу күні өткен күн болмауы керек");
                    return;
                }
                int nights = seek.getProgress() + 1;
                int checked = radioPay.getCheckedRadioButtonId();
                String pay = checked == R.id.radioCard ? "карта"
                        : checked == R.id.radioKaspi ? "Kaspi" : "қолма-қол";
                String promo = editPromo.getText().toString().trim();
                Pricing p = Pricing.of(a, room.getPrice(), date[0], nights, persons,
                        chkBreakfast.isChecked(), tglTransfer.isChecked(), db.promoPct(promo));
                long id = db.createBooking(room.getId(), guest, phone, date[0], nights, persons,
                        me.getId(), time[0], chkBreakfast.isChecked(), tglTransfer.isChecked(),
                        pay, chkPaid.isChecked() ? p.total : 0,
                        editNote.getText().toString().trim(), promo);
                if (id == DbHelper.CONFLICT) {
                    warn(a, "Нөмір осы күндері бос емес");
                    update.run();
                    return;
                }
                if (id < 0) {
                    warn(a, "Брондау қосылмады");
                    return;
                }
                dialog.dismiss();
                Ui.confirmTone();
                Toast.makeText(a, "Брондалды: " + Dates.range(date[0],
                                Dates.addDays(date[0], nights)) + ", "
                                + RoomAdapter.money(p.total) + " тг",
                        Toast.LENGTH_LONG).show();
                if (done != null) {
                    done.onBooked(id);
                }
            });
        });
        dialog.show();
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void warn(Activity a, String message) {
        Toast.makeText(a, message, Toast.LENGTH_SHORT).show();
    }
}
