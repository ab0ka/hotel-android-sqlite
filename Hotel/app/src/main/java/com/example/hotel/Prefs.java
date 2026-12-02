package com.example.hotel;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Қонақүй баптаулары (SharedPreferences): атауы, мекенжайы, қосымша қызметтердің
 * бағасы және ұзақ тұрғанға жеңілдік. Баптаулар экранынан өзгертіледі.
 */
public final class Prefs {

    private static final String FILE = "hotel_settings";

    public static final String HOTEL_NAME = "hotel_name";
    public static final String HOTEL_PHONE = "hotel_phone";
    public static final String HOTEL_ADDRESS = "hotel_address";
    public static final String BREAKFAST = "breakfast_price";
    public static final String TRANSFER = "transfer_price";
    public static final String DISCOUNT_NIGHTS = "discount_nights";
    public static final String DISCOUNT_PCT = "discount_pct";
    public static final String CHECKIN_TIME = "checkin_time";
    public static final String CHECKOUT_TIME = "checkout_time";
    public static final String WEEKEND_PCT = "weekend_pct";
    public static final String HOTEL_LAT = "hotel_lat";
    public static final String HOTEL_LNG = "hotel_lng";
    public static final String MORNING_DIGEST = "morning_digest";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String hotelName(Context c) {
        return sp(c).getString(HOTEL_NAME, "Қонақүй");
    }

    public static String hotelPhone(Context c) {
        return sp(c).getString(HOTEL_PHONE, "+7 700 000 00 00");
    }

    public static String hotelAddress(Context c) {
        return sp(c).getString(HOTEL_ADDRESS, "Астана, Нұржол бульвары");
    }

    /** Қонақүйдің координаттары (Google карта үшін), әдепкі — Астана орталығы. */
    public static String hotelLat(Context c) {
        return sp(c).getString(HOTEL_LAT, "51.128207");
    }

    public static String hotelLng(Context c) {
        return sp(c).getString(HOTEL_LNG, "71.430411");
    }

    /** Таңғы ас: бір адамға бір тәулікке, тг. */
    public static int breakfastPrice(Context c) {
        return sp(c).getInt(BREAKFAST, 3500);
    }

    /** Әуежайдан трансфер: бір рет, тг. */
    public static int transferPrice(Context c) {
        return sp(c).getInt(TRANSFER, 9000);
    }

    /** Осы тәуліктен бастап жеңілдік қолданылады. */
    public static int discountNights(Context c) {
        return sp(c).getInt(DISCOUNT_NIGHTS, 7);
    }

    public static int discountPct(Context c) {
        return sp(c).getInt(DISCOUNT_PCT, 10);
    }

    /** Жұма мен сенбі түндеріне үстеме баға, %. */
    public static int weekendPct(Context c) {
        return sp(c).getInt(WEEKEND_PCT, 15);
    }

    /** Таңертеңгі хабарландыру (бүгін келетіндер/кететіндер) қосулы ма. */
    public static boolean morningDigest(Context c) {
        return sp(c).getBoolean(MORNING_DIGEST, true);
    }

    public static void putBool(Context c, String key, boolean value) {
        sp(c).edit().putBoolean(key, value).apply();
    }

    public static String checkinTime(Context c) {
        return sp(c).getString(CHECKIN_TIME, "14:00");
    }

    public static String checkoutTime(Context c) {
        return sp(c).getString(CHECKOUT_TIME, "12:00");
    }

    public static void putString(Context c, String key, String value) {
        sp(c).edit().putString(key, value).apply();
    }

    public static void putInt(Context c, String key, int value) {
        sp(c).edit().putInt(key, value).apply();
    }
}
