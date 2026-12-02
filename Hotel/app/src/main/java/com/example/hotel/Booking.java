package com.example.hotel;

import java.io.Serializable;

/**
 * Бір брондау (тұрақ) туралы мәлімет: bookings кестесінің бір жолы.
 *
 * Тұрақтың өмірлік циклі (status):
 *   booked -> in (қоныстандырылды) -> out (шықты)
 *   booked -> cancel (бас тартылды)
 * Тұрақ [checkin, checkout) аралығын алады: кету күні келесі қонаққа бос.
 */
public class Booking implements Serializable {

    public static final String ST_BOOKED = "booked";
    public static final String ST_IN = "in";
    public static final String ST_OUT = "out";
    public static final String ST_CANCEL = "cancel";

    private final int id;
    private final int roomId;
    private final String guest;
    private final int nights;
    private final int persons;
    private final int cost;
    private final String date;

    private int userId;
    private String checkin = "";
    private String arrival = "";
    private boolean breakfast;
    private boolean transfer;
    private String pay = "";
    private String roomNumber = "";

    private String phone = "";
    private String checkout = "";
    private String status = ST_BOOKED;
    private int paid;
    private int extras;
    private int discount;
    private String note = "";
    private String roomCategory = "";
    private String promo = "";

    public Booking(int id, int roomId, String guest, int nights,
                   int persons, int cost, String date) {
        this.id = id;
        this.roomId = roomId;
        this.guest = guest;
        this.nights = nights;
        this.persons = persons;
        this.cost = cost;
        this.date = date;
    }

    /** Қосымша өрістерді орнатады (Builder стилінде). */
    public Booking details(int userId, String checkin, String arrival,
                           boolean breakfast, boolean transfer, String pay) {
        this.userId = userId;
        this.checkin = checkin == null ? "" : checkin;
        this.arrival = arrival == null ? "" : arrival;
        this.breakfast = breakfast;
        this.transfer = transfer;
        this.pay = pay == null ? "" : pay;
        return this;
    }

    /** v3 өрістері: телефон, кету күні, күйі, төлем, қосымшалар, жеңілдік, ескертпе. */
    public Booking stay(String phone, String checkout, String status, int paid,
                        int extras, int discount, String note) {
        this.phone = phone == null ? "" : phone;
        this.checkout = checkout == null ? "" : checkout;
        this.status = status == null || status.isEmpty() ? ST_BOOKED : status;
        this.paid = paid;
        this.extras = extras;
        this.discount = discount;
        this.note = note == null ? "" : note;
        return this;
    }

    public Booking withRoomNumber(String number) {
        this.roomNumber = number == null ? "" : number;
        return this;
    }

    public Booking withPromo(String code) {
        this.promo = code == null ? "" : code;
        return this;
    }

    public String getPromo() {
        return promo;
    }

    public Booking withRoomCategory(String category) {
        this.roomCategory = category == null ? "" : category;
        return this;
    }

    public int getId() {
        return id;
    }

    public int getRoomId() {
        return roomId;
    }

    public String getGuest() {
        return guest;
    }

    public int getNights() {
        return nights;
    }

    public int getPersons() {
        return persons;
    }

    public int getCost() {
        return cost;
    }

    public String getDate() {
        return date;
    }

    public int getUserId() {
        return userId;
    }

    public String getCheckin() {
        return checkin.isEmpty() ? date : checkin;
    }

    public String getArrival() {
        return arrival;
    }

    public boolean hasBreakfast() {
        return breakfast;
    }

    public boolean hasTransfer() {
        return transfer;
    }

    public String getPay() {
        return pay;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public String getRoomCategory() {
        return roomCategory;
    }

    public String getPhone() {
        return phone;
    }

    public String getCheckout() {
        return checkout.isEmpty() ? Dates.addDays(getCheckin(), nights) : checkout;
    }

    public String getStatus() {
        return status;
    }

    public int getPaid() {
        return paid;
    }

    public int getExtras() {
        return extras;
    }

    public int getDiscount() {
        return discount;
    }

    public String getNote() {
        return note;
    }

    /** Төленбеген қалдық. */
    public int balance() {
        return isCancelled() ? 0 : Math.max(0, cost - paid);
    }

    public boolean isCancelled() {
        return ST_CANCEL.equals(status);
    }

    public boolean isInHouse() {
        return ST_IN.equals(status);
    }

    public boolean isBooked() {
        return ST_BOOKED.equals(status);
    }

    public boolean isOut() {
        return ST_OUT.equals(status);
    }

    /** Тұру мерзімі осы күнді қамти ма: checkin ≤ day < checkout. */
    public boolean covers(String day) {
        return getCheckin().compareTo(day) <= 0 && getCheckout().compareTo(day) > 0;
    }

    /** Брондаудың қысқа коды: шот пен ваучерде. */
    public String code() {
        return String.format(java.util.Locale.US, "QN-%05d", id);
    }

    public String statusTitle() {
        return statusTitle(status);
    }

    public static String statusTitle(String status) {
        if (ST_IN.equals(status)) {
            return "тұрып жатыр";
        } else if (ST_OUT.equals(status)) {
            return "шықты";
        } else if (ST_CANCEL.equals(status)) {
            return "бас тартылды";
        }
        return "брондалған";
    }

    /** Күйдің түсі (ресурс). */
    public int statusColor() {
        if (ST_IN.equals(status)) {
            return R.color.stain_2;
        } else if (ST_OUT.equals(status)) {
            return R.color.muted;
        } else if (ST_CANCEL.equals(status)) {
            return R.color.warn;
        }
        return R.color.accent_2;
    }

    /** Бір тәулікке түскен орташа сома. */
    public int costPerNight() {
        if (nights <= 0) {
            return cost;
        }
        return cost / nights;
    }

    /** Тек қызметтер: «таңғы ас, трансфер» (төлем түрінсіз). */
    public String servicesText() {
        if (breakfast && transfer) {
            return "таңғы ас, трансфер";
        }
        return breakfast ? "таңғы ас" : transfer ? "трансфер" : "";
    }

    /** Қосымша қызметтер бір жолда: таңғы ас, трансфер, төлем. */
    public String extrasText() {
        StringBuilder sb = new StringBuilder();
        if (breakfast) {
            sb.append("таңғы ас");
        }
        if (transfer) {
            sb.append(sb.length() > 0 ? ", " : "").append("трансфер");
        }
        if (!pay.isEmpty()) {
            sb.append(sb.length() > 0 ? ", " : "").append(pay);
        }
        return sb.toString();
    }
}
