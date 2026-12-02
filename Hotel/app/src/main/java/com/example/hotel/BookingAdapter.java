package com.example.hotel;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * Брондаулар тізімінің адаптері: қонақ, нөмір, күндер, құны, күйі және қарызы.
 */
public class BookingAdapter extends ArrayAdapter<Booking> {

    public BookingAdapter(Context context, List<Booking> items) {
        super(context, 0, items);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_booking, parent, false);
        }

        Booking b = getItem(position);
        if (b == null) {
            return row;
        }

        ((TextView) row.findViewById(R.id.txtGuest)).setText(b.getGuest());
        String line = (b.getRoomNumber().isEmpty() ? "" : "№" + b.getRoomNumber() + " · ")
                + Dates.range(b.getCheckin(), b.getCheckout()) + " · " + b.getNights()
                + " тәулік, " + b.getPersons() + " адам";
        String extras = b.extrasText();
        ((TextView) row.findViewById(R.id.txtInfo)).setText(
                extras.isEmpty() ? line : line + "\n" + extras);
        TextView cost = row.findViewById(R.id.txtCost);
        cost.setText(RoomAdapter.money(b.getCost()) + " тг");
        cost.setAlpha(b.isCancelled() ? 0.45f : 1f);

        TextView status = row.findViewById(R.id.txtStatus);
        String st = b.statusTitle();
        if (b.balance() > 0 && !b.isCancelled()) {
            st += " · қарыз " + RoomAdapter.money(b.balance());
        }
        status.setText(st);
        status.setTextColor(ContextCompat.getColor(getContext(),
                b.balance() > 0 && !b.isCancelled() && !b.isBooked() ? R.color.warm
                        : b.statusColor()));
        return row;
    }
}
