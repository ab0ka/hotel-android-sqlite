package com.example.hotel;

import android.content.Context;

import java.util.Calendar;

/**
 * Брондау құнын есептеу (динамикалық баға):
 *
 *   room      = Σ түндер: price, жұма мен сенбі түндері + weekendPct %
 *   breakfast = nights × persons × breakfastPrice  (таңдалса)
 *   transfer  = transferPrice                      (таңдалса)
 *   discount  = room × (ұзақ тұру % + промокод %) / 100, ең көбі 50 %
 *   total     = room + breakfast + transfer − discount
 */
public final class Pricing {

    public final int nights;
    public final int price;
    public final int room;
    public final int weekendNights;
    public final int weekendPct;
    public final int breakfast;
    public final int transfer;
    public final int discount;
    public final int discountPct;
    public final int longStayPct;
    public final int promoPct;
    public final int total;

    private Pricing(int nights, int price, int room, int weekendNights, int weekendPct,
                    int breakfast, int transfer, int longStayPct, int promoPct) {
        this.nights = nights;
        this.price = price;
        this.room = room;
        this.weekendNights = weekendNights;
        this.weekendPct = weekendPct;
        this.breakfast = breakfast;
        this.transfer = transfer;
        this.longStayPct = longStayPct;
        this.promoPct = promoPct;
        this.discountPct = Math.min(50, longStayPct + promoPct);
        this.discount = room * discountPct / 100;
        this.total = room + breakfast + transfer - discount;
    }

    /** Толық есеп: келу күніне қарай демалыс үстемесі, промокод жеңілдігі. */
    public static Pricing of(Context c, int price, String checkin, int nights, int persons,
                             boolean withBreakfast, boolean withTransfer, int promoPct) {
        int wPct = Prefs.weekendPct(c);
        int weekend = checkin == null ? 0 : weekendNights(checkin, nights);
        int room = nights * price + weekend * price * wPct / 100;
        int bf = withBreakfast ? nights * Math.max(1, persons) * Prefs.breakfastPrice(c) : 0;
        int tr = withTransfer ? Prefs.transferPrice(c) : 0;
        int pct = nights >= Prefs.discountNights(c) ? Prefs.discountPct(c) : 0;
        return new Pricing(nights, price, room, weekend, wPct, bf, tr, pct, promoPct);
    }

    /** Күнсіз есеп (демалыс үстемесінсіз): тізімдердегі «бастап» бағасы үшін. */
    public static Pricing of(Context c, int price, int nights, int persons,
                             boolean withBreakfast, boolean withTransfer) {
        return of(c, price, null, nights, persons, withBreakfast, withTransfer, 0);
    }

    /** Жұма және сенбі түндерінің саны (сол түні қонақ келесі күнге дейін тұрады). */
    public static int weekendNights(String checkin, int nights) {
        Calendar cal = Dates.parse(checkin);
        int n = 0;
        for (int i = 0; i < nights; i++) {
            int dow = cal.get(Calendar.DAY_OF_WEEK);
            if (dow == Calendar.FRIDAY || dow == Calendar.SATURDAY) {
                n++;
            }
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return n;
    }

    public int extras() {
        return breakfast + transfer;
    }

    /** Көп жолды есеп: шот пен диалог үшін. */
    public String breakdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("Тұру: ").append(nights).append(" × ").append(RoomAdapter.money(price));
        if (weekendNights > 0) {
            sb.append(" + демалыс ").append(weekendNights).append(" түн +").append(weekendPct)
                    .append(" %");
        }
        sb.append(" = ").append(RoomAdapter.money(room)).append(" тг");
        if (breakfast > 0) {
            sb.append("\nТаңғы ас: ").append(RoomAdapter.money(breakfast)).append(" тг");
        }
        if (transfer > 0) {
            sb.append("\nТрансфер: ").append(RoomAdapter.money(transfer)).append(" тг");
        }
        if (discount > 0) {
            sb.append("\nЖеңілдік ").append(discountPct).append(" %");
            if (promoPct > 0 && longStayPct > 0) {
                sb.append(" (ұзақ тұру + промокод)");
            } else if (promoPct > 0) {
                sb.append(" (промокод)");
            }
            sb.append(": −").append(RoomAdapter.money(discount)).append(" тг");
        }
        return sb.toString();
    }
}
