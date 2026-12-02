package com.example.hotel;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ListView үшін нөмірлер тізімін көрсететін адаптер.
 * Әр жол item_room.xml макеті бойынша құрылады: журнал жолы, карточка емес.
 */
public class RoomAdapter extends ArrayAdapter<Room> {

    private Map<Integer, Booking> today = new HashMap<>();

    public RoomAdapter(Context context, List<Room> items) {
        super(context, 0, items);
    }

    /** Бүгінгі күй: нөмір -> тұрақ (тұрып жатыр немесе бүгін келеді). */
    public void setToday(Map<Integer, Booking> occupancy) {
        today = occupancy;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_room, parent, false);
        }

        Room r = getItem(position);
        if (r == null) {
            return row;
        }

        ((TextView) row.findViewById(R.id.txtNumber)).setText(r.getNumber());
        ((TextView) row.findViewById(R.id.txtCategory)).setText(r.getCategory());
        ((TextView) row.findViewById(R.id.txtInfo)).setText(r.getFloor() + "-қабат, "
                + r.getBeds() + " төсек, " + r.getArea() + " м²");
        ((TextView) row.findViewById(R.id.txtPrice)).setText(money(r.getPrice()) + " тг");

        // Бүгінгі күй сөзбен: тұр / келеді / бос / жөндеуде, қажет болса «жинау»
        TextView txtStatus = row.findViewById(R.id.txtStatus);
        Booking now = today.get(r.getId());
        String status;
        int color;
        if (r.isRepair()) {
            status = "жөндеуде";
            color = R.color.warn;
        } else if (now != null && now.isInHouse()) {
            status = "қонақ тұр";
            color = R.color.accent_2;
        } else if (now != null) {
            status = "бүгін келеді";
            color = R.color.accent_2;
        } else {
            status = "бүгін бос";
            color = R.color.stain_2;
        }
        if (r.isDirty()) {
            status += " · жинау";
        }
        txtStatus.setText(status);
        txtStatus.setTextColor(ContextCompat.getColor(getContext(), color));

        return row;
    }

    /** Категорияға тән түс: полоска-үлгідегі дақ түсі. */
    public static int categoryColor(Context context, String category) {
        int res;
        if ("Жартылай люкс".equals(category)) {
            res = R.color.stain_4;
        } else if ("Люкс".equals(category)) {
            res = R.color.stain_3;
        } else if ("Отбасылық".equals(category)) {
            res = R.color.stain_1;
        } else if ("Бизнес".equals(category)) {
            res = R.color.stain_2;
        } else {
            res = R.color.stain_neutral;
        }
        return ContextCompat.getColor(context, res);
    }

    /** Санды мыңдықтарға бөліп жазады: 24000 -> 24 000. */
    public static String money(int value) {
        String digits = String.valueOf(value);
        StringBuilder sb = new StringBuilder();
        int counter = 0;
        for (int i = digits.length() - 1; i >= 0; i--) {
            sb.append(digits.charAt(i));
            counter++;
            if (counter % 3 == 0 && i > 0) {
                sb.append(' ');
            }
        }
        return sb.reverse().toString();
    }

    /** Ондық бөлшекті қысқа жазу. */
    public static String decimal(double value) {
        return String.format(Locale.getDefault(), "%.1f", value);
    }
}
