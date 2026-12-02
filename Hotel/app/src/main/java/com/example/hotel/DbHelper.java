package com.example.hotel;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * SQLite деректер базасымен жұмыс істейтін негізгі класс.
 *
 * Базада үш кесте бар:
 *   rooms    — қонақүй нөмірлері (жинау күйі hk бағанында);
 *   bookings — тұрақтар: [checkin, checkout) аралығы, күйі, төлемі;
 *   users    — әкімші мен клиенттер.
 *
 * Барлық SQL сұраныстары осы класта жинақталған, сондықтан Activity кластары
 * SQL тілімен тікелей жұмыс істемейді — тек осы кластың әдістерін шақырады.
 *
 * Негізгі ереже — қайта брондауға тыйым: бір нөмірдегі белсенді (booked, in)
 * екі тұрақтың аралықтары қиылыспауы керек:
 *   a.checkin < b.checkout AND a.checkout > b.checkin  => қақтығыс.
 */
public class DbHelper extends SQLiteOpenHelper {

    private static final String TAG = "HOTEL_DB";

    private static final String DB_NAME = "hotel.db";
    private static final int DB_VERSION = 4;

    public static final String T_ROOMS = "rooms";
    public static final String T_BOOKINGS = "bookings";
    public static final String T_USERS = "users";

    public static final String R_ID = "_id";
    public static final String R_NUMBER = "number";
    public static final String R_CATEGORY = "category";
    public static final String R_FLOOR = "floor";
    public static final String R_BEDS = "beds";
    public static final String R_PRICE = "price";
    public static final String R_AREA = "area";
    public static final String R_YEAR = "year_repair";
    public static final String R_HK = "hk";

    public static final String B_ID = "_id";
    public static final String B_ROOM = "room_id";
    public static final String B_GUEST = "guest";
    public static final String B_NIGHTS = "nights";
    public static final String B_PERSONS = "persons";
    public static final String B_COST = "cost";
    public static final String B_DATE = "date";
    public static final String B_USER = "user_id";
    public static final String B_CHECKIN = "checkin";
    public static final String B_ARRIVAL = "arrival";
    public static final String B_BREAKFAST = "breakfast";
    public static final String B_TRANSFER = "transfer";
    public static final String B_PAY = "pay";
    public static final String B_PHONE = "phone";
    public static final String B_CHECKOUT = "checkout";
    public static final String B_STATUS = "status";
    public static final String B_PAID = "paid";
    public static final String B_EXTRAS = "extras";
    public static final String B_DISCOUNT = "discount";
    public static final String B_NOTE = "note";
    public static final String B_PROMO = "promo";

    public static final String T_CHARGES = "charges";
    public static final String T_PAYMENTS = "payments";
    public static final String T_EXPENSES = "expenses";
    public static final String T_PROMOS = "promos";

    /** Төлем тәсілдері: қолма-қол, карта, Kaspi. */
    public static final String[] PAY_METHODS = {"қолма-қол", "карта", "Kaspi"};

    /** Шығын санаттары (касса). */
    public static final String[] EXPENSE_CATEGORIES = {
            "Жалақы", "Коммуналдық", "Тазалық құралдары", "Азық-түлік", "Жөндеу",
            "Жарнама", "Салық", "Басқа"
    };

    /** Шотқа қосылатын қызметтер: атауы және бағасы, тг. */
    public static final String[] SERVICE_NAMES = {
            "Минибар", "Кір жуу", "SPA", "Кеш шығу (18:00 дейін)", "Ерте кіру",
            "Мейрамхана", "Такси", "Қосымша төсек"
    };
    public static final int[] SERVICE_PRICES = {
            2500, 4000, 15000, 10000, 8000, 7000, 3500, 6000
    };

    private static final String[] ROOM_COLUMNS = {
            R_ID, R_NUMBER, R_CATEGORY, R_FLOOR, R_BEDS, R_PRICE, R_AREA, R_YEAR, R_HK
    };

    /** Барлық брондау сұраныстарының ортақ басы: нөмір мен санаты JOIN арқылы. */
    private static final String BOOKING_SELECT = "SELECT b._id, b.room_id, b.guest, b.nights, "
            + "b.persons, b.cost, b.date, b.user_id, b.checkin, b.arrival, b.breakfast, "
            + "b.transfer, b.pay, b.phone, b.checkout, b.status, b.paid, b.extras, "
            + "b.discount, b.note, r.number, r.category, b.promo "
            + "FROM bookings b JOIN rooms r ON r._id = b.room_id ";

    /** Нөмірді алып тұрған тұрақтар: бас тартылмаған және әлі шықпаған. */
    private static final String HOLDS_ROOM = "b.status IN ('booked','in')";
    /** Есептерге кіретін тұрақтар (бас тартылғандар есепке кірмейді). */
    private static final String COUNTED = "status <> 'cancel'";

    /** Қонақүйде қолданылатын нөмір санаттары. */
    public static final String[] CATEGORIES = {
            "Стандарт", "Жартылай люкс", "Люкс", "Отбасылық", "Бизнес"
    };

    /** Сұрыптау нұсқаларының экранда көрінетін атаулары. */
    public static final String[] SORT_NAMES = {
            "Нөмірі бойынша",
            "Бағасы (өсуі бойынша)",
            "Бағасы (кемуі бойынша)",
            "Санаты бойынша"
    };

    /** SORT_NAMES-тегі нұсқаларға сәйкес ORDER BY бөліктері. */
    private static final String[] SORT_SQL = {
            R_NUMBER + " ASC",
            R_PRICE + " ASC",
            R_PRICE + " DESC",
            R_CATEGORY + " ASC, " + R_NUMBER + " ASC"
    };

    /** createBooking() нәтижесі: нөмір бұл күндері бос емес. */
    public static final long CONFLICT = -2;

    private final Context ctx;
    private int sort = 0;

    public DbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        ctx = context.getApplicationContext();
    }

    public static String dbName() {
        return DB_NAME;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
        // Журнал режимі DELETE: база бір файлда, сақтық көшірме = файлды көшіру
        db.disableWriteAheadLogging();
    }

    // ------------------------------------------------------------------
    // Базаны құру, көшіру (миграция) және бастапқы мәліметтер
    // ------------------------------------------------------------------

    @Override
    public void onCreate(SQLiteDatabase db) {
        Log.i(TAG, "onCreate(): " + DB_NAME + " базасы құрылады");

        db.execSQL("CREATE TABLE " + T_ROOMS + " ("
                + R_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + R_NUMBER + " TEXT NOT NULL UNIQUE, "
                + R_CATEGORY + " TEXT NOT NULL, "
                + R_FLOOR + " INTEGER NOT NULL, "
                + R_BEDS + " INTEGER NOT NULL, "
                + R_PRICE + " INTEGER NOT NULL, "
                + R_AREA + " INTEGER NOT NULL, "
                + R_YEAR + " INTEGER NOT NULL, "
                + R_HK + " TEXT NOT NULL DEFAULT 'clean')");

        db.execSQL("CREATE TABLE " + T_BOOKINGS + " ("
                + B_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + B_ROOM + " INTEGER NOT NULL, "
                + B_GUEST + " TEXT NOT NULL, "
                + B_NIGHTS + " INTEGER NOT NULL, "
                + B_PERSONS + " INTEGER NOT NULL, "
                + B_COST + " INTEGER NOT NULL, "
                + B_DATE + " TEXT NOT NULL, "
                + B_USER + " INTEGER NOT NULL DEFAULT 0, "
                + B_CHECKIN + " TEXT NOT NULL DEFAULT '', "
                + B_ARRIVAL + " TEXT NOT NULL DEFAULT '', "
                + B_BREAKFAST + " INTEGER NOT NULL DEFAULT 0, "
                + B_TRANSFER + " INTEGER NOT NULL DEFAULT 0, "
                + B_PAY + " TEXT NOT NULL DEFAULT '', "
                + B_PHONE + " TEXT NOT NULL DEFAULT '', "
                + B_CHECKOUT + " TEXT NOT NULL DEFAULT '', "
                + B_STATUS + " TEXT NOT NULL DEFAULT 'booked', "
                + B_PAID + " INTEGER NOT NULL DEFAULT 0, "
                + B_EXTRAS + " INTEGER NOT NULL DEFAULT 0, "
                + B_DISCOUNT + " INTEGER NOT NULL DEFAULT 0, "
                + B_NOTE + " TEXT NOT NULL DEFAULT '', "
                + B_PROMO + " TEXT NOT NULL DEFAULT '', "
                + "FOREIGN KEY(" + B_ROOM + ") REFERENCES "
                + T_ROOMS + "(" + R_ID + "))");
        createIndexes(db);
        createV4Tables(db);

        createUsers(db);
        addStaff(db);

        Log.i(TAG, "Үш кесте құрылды: " + T_ROOMS + ", " + T_BOOKINGS + ", " + T_USERS);
        fillRooms(db);
        fillBookings(db);
    }

    /** Күнтізбе мен қақтығыс тексеруі үшін индекс: нөмір + күндер. */
    private void createIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookings_room_dates ON " + T_BOOKINGS
                + "(" + B_ROOM + ", " + B_CHECKIN + ", " + B_CHECKOUT + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bookings_status ON " + T_BOOKINGS
                + "(" + B_STATUS + ")");
    }

    /**
     * v4 кестелері:
     *   charges  — тұрақ шотына қосылған қызметтер (минибар, SPA...);
     *   payments — әр төлем жеке жол (касса есебі, тәсілі бойынша);
     *   expenses — қонақүй шығындары (пайданы есептеу үшін);
     *   promos   — промокодтар (жеңілдік %, қолданылу саны).
     */
    private void createV4Tables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_CHARGES + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "booking_id INTEGER NOT NULL, "
                + "title TEXT NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "date TEXT NOT NULL, "
                + "FOREIGN KEY(booking_id) REFERENCES " + T_BOOKINGS + "(_id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_PAYMENTS + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "booking_id INTEGER NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "method TEXT NOT NULL, "
                + "date TEXT NOT NULL, "
                + "FOREIGN KEY(booking_id) REFERENCES " + T_BOOKINGS + "(_id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_EXPENSES + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "category TEXT NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "date TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + T_PROMOS + " ("
                + "code TEXT PRIMARY KEY, "
                + "pct INTEGER NOT NULL, "
                + "uses INTEGER NOT NULL DEFAULT 0, "
                + "max_uses INTEGER NOT NULL DEFAULT 0, "
                + "active INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_payments_date ON " + T_PAYMENTS + "(date)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_expenses_date ON " + T_EXPENSES + "(date)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_charges_booking ON " + T_CHARGES + "(booking_id)");
    }

    /** Қызметкерлер: ресепшн және жинаушы (демо). */
    private void addStaff(SQLiteDatabase db) {
        insertUser(db, "reception", "reception123", User.RECEPTION, "Айгерім (ресепшн)");
        insertUser(db, "maid", "maid123", User.HOUSEKEEPER, "Гүлнар (жинаушы)");
    }

    /** users кестесі және екі демо-аккаунт: әкімші мен клиент. */
    private void createUsers(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_USERS + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username TEXT NOT NULL UNIQUE, "
                + "pass TEXT NOT NULL, "
                + "role TEXT NOT NULL, "
                + "full_name TEXT NOT NULL)");
        insertUser(db, "admin", "admin123", User.ADMIN, "Әкімші");
        insertUser(db, "client", "client123", User.CLIENT, "Қонақ Клиентов");
        Log.i(TAG, "users кестесі құрылды: admin және client демо-аккаунттары");
    }

    private void insertUser(SQLiteDatabase db, String username, String password,
                            String role, String fullName) {
        ContentValues v = new ContentValues();
        v.put("username", username);
        v.put("pass", hash(username, password));
        v.put("role", role);
        v.put("full_name", fullName);
        db.insert(T_USERS, null, v);
    }

    /** Құпиясөз ашық күйде сақталмайды: SHA-256(логин + ":" + құпиясөз). */
    static String hash(String username, String password) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((username + ":" + password).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format(Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Нұсқадан нұсқаға біртіндеп көшіру: мәліметтер жоғалмайды.
     *   1 -> 2: клиент өрістері және users кестесі;
     *   2 -> 3: кету күні, күйі, төлем, телефон, жинау күйі.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            Log.w(TAG, "onUpgrade(): 1 -> 2, bookings кестесіне бағандар және users қосылады");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_USER + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_CHECKIN + " TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_ARRIVAL + " TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_BREAKFAST + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_TRANSFER + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_PAY + " TEXT NOT NULL DEFAULT ''");
            createUsers(db);
        }
        if (oldVersion < 3) {
            Log.w(TAG, "onUpgrade(): 2 -> 3, тұрақ күндері, күйі және төлемі қосылады");
            db.execSQL("ALTER TABLE " + T_ROOMS + " ADD COLUMN " + R_HK + " TEXT NOT NULL DEFAULT 'clean'");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_PHONE + " TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_CHECKOUT + " TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_STATUS + " TEXT NOT NULL DEFAULT 'booked'");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_PAID + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_EXTRAS + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_DISCOUNT + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_NOTE + " TEXT NOT NULL DEFAULT ''");
            // Ескі жолдар: келу күні жоқ болса брондау күні алынады, кету күні есептеледі
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_CHECKIN + " = " + B_DATE
                    + " WHERE " + B_CHECKIN + " = ''");
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_CHECKOUT + " = date(" + B_CHECKIN
                    + ", '+' || " + B_NIGHTS + " || ' days')");
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_STATUS + " = CASE "
                    + "WHEN " + B_CHECKOUT + " <= date('now','localtime') THEN 'out' "
                    + "WHEN " + B_CHECKIN + " <= date('now','localtime') THEN 'in' "
                    + "ELSE 'booked' END");
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_PAID + " = " + B_COST
                    + " WHERE " + B_STATUS + " = 'out'");
            createIndexes(db);
        }
        if (oldVersion < 4) {
            Log.w(TAG, "onUpgrade(): 3 -> 4, касса, шығындар, қызметтер, промокод, қызметкерлер");
            db.execSQL("ALTER TABLE " + T_BOOKINGS + " ADD COLUMN " + B_PROMO + " TEXT NOT NULL DEFAULT ''");
            createV4Tables(db);
            // бұрынғы төлемдер кассаға бір жолмен көшіріледі
            db.execSQL("INSERT INTO " + T_PAYMENTS + " (booking_id, amount, method, date) "
                    + "SELECT _id, paid, CASE WHEN pay = '' THEN 'қолма-қол' ELSE pay END, checkin "
                    + "FROM " + T_BOOKINGS + " WHERE paid > 0");
            seedPromos(db);
            addStaff(db);
        }
    }

    private void fillRooms(SQLiteDatabase db) {
        addRoom(db, "101", "Стандарт", 1, 1, 18000, 18, 2021, Room.HK_DIRTY);
        addRoom(db, "102", "Стандарт", 1, 2, 24000, 22, 2021, Room.HK_CLEAN);
        addRoom(db, "103", "Стандарт", 1, 2, 24000, 22, 2018, Room.HK_CLEAN);
        addRoom(db, "104", "Бизнес", 1, 1, 32000, 26, 2023, Room.HK_CLEAN);
        addRoom(db, "201", "Стандарт", 2, 2, 25000, 23, 2022, Room.HK_DIRTY);
        addRoom(db, "202", "Жартылай люкс", 2, 2, 38000, 32, 2023, Room.HK_CLEAN);
        addRoom(db, "203", "Жартылай люкс", 2, 2, 38000, 30, 2019, Room.HK_CLEAN);
        addRoom(db, "204", "Отбасылық", 2, 4, 52000, 44, 2024, Room.HK_CLEAN);
        addRoom(db, "301", "Бизнес", 3, 2, 41000, 34, 2024, Room.HK_CLEAN);
        addRoom(db, "302", "Люкс", 3, 2, 65000, 48, 2025, Room.HK_CLEAN);
        addRoom(db, "303", "Люкс", 3, 3, 78000, 56, 2025, Room.HK_CLEAN);
        addRoom(db, "304", "Отбасылық", 3, 4, 56000, 46, 2020, Room.HK_CLEAN);
        addRoom(db, "401", "Люкс", 4, 2, 72000, 52, 2024, Room.HK_CLEAN);
        addRoom(db, "402", "Бизнес", 4, 1, 35000, 28, 2017, Room.HK_CLEAN);
        addRoom(db, "403", "Стандарт", 4, 2, 23000, 21, 2016, Room.HK_REPAIR);
        addRoom(db, "404", "Отбасылық", 4, 5, 64000, 58, 2022, Room.HK_CLEAN);

        Log.i(TAG, "Бастапқы 16 нөмір қосылды");
    }

    private void addRoom(SQLiteDatabase db, String number, String category, int floor,
                         int beds, int price, int area, int year, String hk) {
        ContentValues v = new ContentValues();
        v.put(R_NUMBER, number);
        v.put(R_CATEGORY, category);
        v.put(R_FLOOR, floor);
        v.put(R_BEDS, beds);
        v.put(R_PRICE, price);
        v.put(R_AREA, area);
        v.put(R_YEAR, year);
        v.put(R_HK, hk);
        db.insert(T_ROOMS, null, v);
    }

    /** Демо-тұрақтар бүгінгі күнге қатысты: күнтізбе кез келген күні «тірі» көрінеді. */
    private void fillBookings(SQLiteDatabase db) {
        // нөмір, қонақ, телефон, келу (бүгіннен), тәулік, адам, таңғы ас, трансфер, карта
        // өткен тұрақтар: айлық табыс диаграммасы үшін
        seed(db, 11, "Иванов П.", "+7 701 555 12 34", -160, 3, 3, true, true, true);
        seed(db, 8, "Оспанов Е.", "+7 702 111 22 33", -130, 5, 4, true, false, false);
        seed(db, 10, "Нұрлан Б.", "+7 705 876 54 32", -120, 2, 2, false, false, true);
        seed(db, 16, "Serikov A.", "+7 777 300 40 50", -100, 4, 5, true, true, true);
        seed(db, 6, "Кім С.", "+7 701 222 33 44", -95, 4, 2, false, false, true);
        seed(db, 13, "Әлиев Р.", "+7 707 404 40 40", -80, 1, 2, false, false, false);
        seed(db, 9, "Бейсенова Г.", "+7 778 909 10 11", -70, 3, 2, true, false, true);
        seed(db, 12, "Сәкен Ж.", "+7 700 123 45 67", -62, 2, 4, false, false, false);
        seed(db, 2, "Сәрсенова А.", "+7 747 765 43 21", -50, 3, 2, true, false, true);
        seed(db, 11, "Иванов П.", "+7 701 555 12 34", -40, 4, 2, true, true, true);
        seed(db, 4, "Жұмабек Н.", "+7 705 333 22 11", -33, 8, 1, false, false, true);
        seed(db, 10, "Мұратова Д.", "+7 701 919 19 19", -25, 3, 2, true, false, true);
        seed(db, 16, "Оспанов Е.", "+7 702 111 22 33", -18, 5, 4, true, false, false);
        seed(db, 1, "Ахметов Д.", "+7 700 456 78 90", -12, 2, 1, false, false, false);
        seed(db, 13, "Lee J.", "+82 10 1234 5678", -9, 3, 2, true, true, true);
        seed(db, 5, "Тоқтар М.", "+7 702 646 46 46", -6, 2, 2, false, false, false);
        // қазір тұрып жатқандар
        seed(db, 2, "Сәрсенова А.", "+7 747 765 43 21", -2, 4, 2, true, false, true);
        seed(db, 6, "Кім С.", "+7 701 222 33 44", -1, 3, 2, false, false, true);
        seed(db, 8, "Әбдірахманов Т.", "+7 701 808 80 80", -3, 5, 4, true, true, false);
        seed(db, 10, "Smith J.", "+44 7700 900123", -1, 2, 2, true, true, true);
        seed(db, 11, "Иванов П.", "+7 701 555 12 34", -4, 7, 3, true, false, true);
        seed(db, 16, "Серікбаева Ж.", "+7 708 818 18 18", -2, 3, 5, true, false, false);
        seed(db, 14, "Ғалымов Б.", "+7 775 252 52 52", -1, 1, 1, false, false, false);
        // бүгін келетіндер
        seed(db, 4, "Жұмабек Н.", "+7 705 333 22 11", 0, 2, 1, false, false, true);
        seed(db, 13, "Әлиев Р.", "+7 707 404 40 40", 0, 3, 2, true, true, true);
        // алдағы брондаулар
        seed(db, 9, "Бейсенова Г.", "+7 778 909 10 11", 1, 4, 2, true, false, true);
        seed(db, 1, "Ахметов Д.", "+7 700 456 78 90", 2, 3, 1, false, false, false);
        seed(db, 12, "Сәкен Ж.", "+7 700 123 45 67", 3, 5, 4, true, false, false);
        seed(db, 3, "Петров А.", "+7 701 343 43 43", 4, 2, 2, false, true, true);
        seed(db, 10, "Нұрлан Б.", "+7 705 876 54 32", 5, 2, 2, true, false, true);
        seed(db, 5, "Тоқтар М.", "+7 702 646 46 46", 6, 3, 2, false, false, false);
        seed(db, 6, "Мұратова Д.", "+7 701 919 19 19", 7, 3, 2, true, false, true);
        seed(db, 7, "Kim H.", "+82 10 9876 5432", 8, 10, 2, true, true, true);
        seed(db, 16, "Serikov A.", "+7 777 300 40 50", 9, 4, 5, true, true, true);
        seed(db, 11, "Lee J.", "+82 10 1234 5678", 12, 2, 2, true, false, true);
        long cancelled = seed(db, 15, "Қасымов Е.", "+7 701 777 66 55", 3, 2, 2, false, false, false);
        ContentValues v = new ContentValues();
        v.put(B_STATUS, Booking.ST_CANCEL);
        v.put(B_NOTE, "Қонақ телефон арқылы бас тартты");
        db.update(T_BOOKINGS, v, B_ID + " = ?", new String[]{String.valueOf(cancelled)});

        int history = seedHistory(db);
        Log.i(TAG, "Бастапқы " + (36 + history) + " тұрақ қосылды (өткен, қазіргі, алдағы, бас тартылған)");
        seedPromos(db);
        seedExpensesAndCharges(db);
    }

    /**
     * Соңғы 45 күннің тарихы: әр нөмірге бос аралықтарға 1–4 түндік өткен тұрақтар
     * қосылады (қиылыспайды). KPI мен айлық табыс шынайы көрінуі үшін.
     */
    private int seedHistory(SQLiteDatabase db) {
        String[][] guests = {
                {"Нұрғалиев А.", "+7 701 230 11 45"}, {"Petrova M.", "+7 777 410 22 10"},
                {"Ермеков Д.", "+7 705 512 33 21"}, {"Тұрсынова Ә.", "+7 747 620 44 32"},
                {"Chen L.", "+86 138 0013 8000"}, {"Қайратұлы Б.", "+7 702 733 55 43"},
                {"Müller K.", "+49 151 2345 6789"}, {"Ахметова С.", "+7 708 845 66 54"},
                {"Байжанов Р.", "+7 701 956 77 65"}, {"Omarov T.", "+7 775 167 88 76"},
                {"Жақсылықова Н.", "+7 700 278 99 87"}, {"Исаев М.", "+7 707 389 00 98"}
        };
        String today = Dates.today();
        int added = 0;
        for (int room = 1; room <= 16; room++) {
            if (room == 15) {
                continue; // 403 жөндеуде
            }
            int day = -45 + (room * 3) % 5;
            int k = room * 7;
            while (day < -2) {
                int nights = 1 + (k % 4);
                String in = Dates.addDays(today, day);
                String out = Dates.addDays(in, nights);
                if (out.compareTo(today) >= 0) {
                    break;
                }
                long busy = singleNumber(db, "SELECT COUNT(*) FROM " + T_BOOKINGS + " WHERE room_id = "
                        + room + " AND status <> 'cancel' AND checkin < '" + out + "' AND checkout > '"
                        + in + "'");
                if (busy == 0) {
                    String[] g = guests[(k + room) % guests.length];
                    int persons = room == 1 || room == 4 || room == 14 ? 1 : 1 + (k % 2);
                    seed(db, room, g[0], g[1], day, nights, persons, k % 3 != 0, k % 5 == 0, k % 4 != 0);
                    added++;
                }
                day += nights + (k % 3);   // кейде келесі күні жаңа қонақ, кейде 1–2 күн бос
                k = k * 31 % 97 + 3;
            }
        }
        return added;
    }

    private void seedPromos(SQLiteDatabase db) {
        db.delete(T_PROMOS, null, null);
        addPromo(db, "WELCOME10", 10, 0);
        addPromo(db, "VIP20", 20, 0);
        addPromo(db, "WINTER15", 15, 50);
    }

    private static void addPromo(SQLiteDatabase db, String code, int pct, int maxUses) {
        ContentValues v = new ContentValues();
        v.put("code", code);
        v.put("pct", pct);
        v.put("max_uses", maxUses);
        db.insertWithOnConflict(T_PROMOS, null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    /** Демо: соңғы 5 айдың шығындары және тұрғандардың шотындағы қызметтер. */
    private void seedExpensesAndCharges(SQLiteDatabase db) {
        String today = Dates.today();
        for (int m = 0; m < 5; m++) {
            String day = Dates.addDays(today, -m * 30 - 2);
            insertExpense(db, "Қызметкерлер жалақысы", "Жалақы", 380_000, day);
            insertExpense(db, "Электр, су, жылу", "Коммуналдық", 92_000 + m * 6_000, Dates.addDays(day, -3));
            insertExpense(db, "Жуғыш заттар, сүлгілер", "Тазалық құралдары", 28_000, Dates.addDays(day, -8));
            insertExpense(db, "Таңғы асқа өнімдер", "Азық-түлік", 64_000 - m * 4_000, Dates.addDays(day, -12));
        }
        insertExpense(db, "Booking, 2GIS жарнамасы", "Жарнама", 45_000, Dates.addDays(today, -6));
        insertExpense(db, "403 нөмірдегі сантехника", "Жөндеу", 70_000, Dates.addDays(today, -1));
        // тұрып жатқандардың шотына бірнеше қызмет
        Cursor c = db.rawQuery("SELECT _id FROM " + T_BOOKINGS + " WHERE " + B_STATUS
                + " = 'in' ORDER BY _id LIMIT 3", null);
        try {
            int i = 0;
            while (c.moveToNext()) {
                int id = c.getInt(0);
                insertCharge(db, id, SERVICE_NAMES[i % 3 == 0 ? 0 : i % 3 == 1 ? 2 : 1],
                        SERVICE_PRICES[i % 3 == 0 ? 0 : i % 3 == 1 ? 2 : 1], today);
                i++;
            }
        } finally {
            c.close();
        }
    }

    private static void insertExpense(SQLiteDatabase db, String title, String category,
                                      int amount, String date) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("category", category);
        v.put("amount", amount);
        v.put("date", date);
        db.insert(T_EXPENSES, null, v);
    }

    private static void insertCharge(SQLiteDatabase db, int bookingId, String title, int amount,
                                     String date) {
        ContentValues v = new ContentValues();
        v.put("booking_id", bookingId);
        v.put("title", title);
        v.put("amount", amount);
        v.put("date", date);
        db.insert(T_CHARGES, null, v);
        db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_COST + " = " + B_COST + " + ?, "
                + B_EXTRAS + " = " + B_EXTRAS + " + ? WHERE _id = ?",
                new Object[]{amount, amount, bookingId});
    }

    private static void insertPayment(SQLiteDatabase db, long bookingId, int amount,
                                      String method, String date) {
        if (amount <= 0) {
            return;
        }
        ContentValues v = new ContentValues();
        v.put("booking_id", bookingId);
        v.put("amount", amount);
        v.put("method", method);
        v.put("date", date);
        db.insert(T_PAYMENTS, null, v);
    }

    private long seed(SQLiteDatabase db, int roomId, String guest, String phone, int offset,
                      int nights, int persons, boolean breakfast, boolean transfer,
                      boolean card) {
        int price = (int) singleNumber(db, "SELECT " + R_PRICE + " FROM " + T_ROOMS
                + " WHERE " + R_ID + " = " + roomId);
        String today = Dates.today();
        String in = Dates.addDays(today, offset);
        Pricing p = Pricing.of(ctx, price, in, nights, persons, breakfast, transfer, 0);
        String out = Dates.addDays(in, nights);
        String status;
        int paid;
        if (out.compareTo(today) < 0) {
            status = Booking.ST_OUT;
            paid = p.total;
        } else if (in.compareTo(today) < 0) {
            // кету күні бүгін болса да қонақ әлі тұр: ресепшнде «кететіндер» тізімінде
            status = Booking.ST_IN;
            paid = card ? p.total : p.total / 2;
        } else {
            status = Booking.ST_BOOKED;
            paid = card ? p.total * 30 / 100 : 0;
        }
        ContentValues v = new ContentValues();
        v.put(B_ROOM, roomId);
        v.put(B_GUEST, guest);
        v.put(B_NIGHTS, nights);
        v.put(B_PERSONS, persons);
        v.put(B_COST, p.total);
        v.put(B_DATE, Dates.addDays(in, -Math.min(14, 3 + Math.abs(offset) % 9)));
        v.put(B_CHECKIN, in);
        v.put(B_CHECKOUT, out);
        v.put(B_ARRIVAL, Prefs.checkinTime(ctx));
        v.put(B_BREAKFAST, breakfast ? 1 : 0);
        v.put(B_TRANSFER, transfer ? 1 : 0);
        v.put(B_PAY, card ? "карта" : "қолма-қол");
        v.put(B_PHONE, phone);
        v.put(B_STATUS, status);
        v.put(B_PAID, paid);
        v.put(B_EXTRAS, p.extras());
        v.put(B_DISCOUNT, p.discount);
        long id = db.insert(T_BOOKINGS, null, v);
        insertPayment(db, id, paid, card ? (offset % 3 == 0 ? "Kaspi" : "карта") : "қолма-қол",
                status.equals(Booking.ST_BOOKED) ? Dates.addDays(in, -3).compareTo(today) > 0
                        ? today : Dates.addDays(in, -3) : in);
        return id;
    }

    // ------------------------------------------------------------------
    // Сұрыптау
    // ------------------------------------------------------------------

    public void setSort(int index) {
        if (index >= 0 && index < SORT_SQL.length) {
            sort = index;
            Log.d(TAG, "Сұрыптау өзгерді: ORDER BY " + SORT_SQL[sort]);
        }
    }

    /** Ағымдағы ORDER BY бөлігі (экранда SQL көрсету үшін). */
    public String sortSql() {
        return SORT_SQL[sort];
    }

    public String sortName() {
        return SORT_NAMES[sort];
    }

    private String order() {
        return SORT_SQL[sort];
    }

    // ------------------------------------------------------------------
    // Нөмірлер: SELECT (тапсырманың а, ә, б тармақтары)
    // ------------------------------------------------------------------

    /** Барлық нөмірлер. */
    public List<Room> all() {
        Log.i(TAG, "Барлық нөмірлер сұралды");
        return readRooms(null, null);
    }

    /** Шахматка үшін: барлық нөмір, тұрақты тәртіппен (сұрыптауға тәуелсіз). */
    public List<Room> allUnsorted() {
        return readRooms(null, null, R_NUMBER + " ASC");
    }

    /** а) Берілген санаттағы барлық нөмірлер. */
    public List<Room> byCategory(String category) {
        Log.i(TAG, "а) санат = " + category);
        return readRooms(R_CATEGORY + " = ?", new String[]{category});
    }

    /**
     * ә) Берілген қабаттағы, бағасы көрсетілген шектен аспайтын нөмірлер.
     * Ескерту: selectionArgs мәндері TEXT түрінде берілгенімен, floor және price
     * бағандары INTEGER болғандықтан SQLite салыстыруды санға келтіріп орындайды.
     */
    public List<Room> byFloorAndPrice(int floor, int maxPrice) {
        Log.i(TAG, "ә) қабат = " + floor + ", бағасы <= " + maxPrice + " тг");
        return readRooms(R_FLOOR + " = ? AND " + R_PRICE + " <= ?",
                new String[]{String.valueOf(floor), String.valueOf(maxPrice)});
    }

    /** б) Бағасы қонақүй бойынша орташа бағадан арзан нөмірлер. */
    public List<Room> cheaperThanAverage() {
        int avg = averagePrice();
        Log.i(TAG, "б) орташа баға = " + avg + " тг, одан арзан нөмірлер сұралды");
        return readRooms(R_PRICE + " < ?", new String[]{String.valueOf(avg)});
    }

    /** Нөмірі немесе санаты бойынша іздеу (LIKE операторы). */
    public List<Room> search(String text) {
        Log.i(TAG, "Іздеу мәтіні: " + text);
        String mask = "%" + text + "%";
        return readRooms(R_NUMBER + " LIKE ? OR " + R_CATEGORY + " LIKE ?",
                new String[]{mask, mask});
    }

    private List<Room> readRooms(String where, String[] args) {
        return readRooms(where, args, order());
    }

    /** Нөмірлерді оқудың жалпы әдісі: query() шақырылады, Cursor міндетті жабылады. */
    private List<Room> readRooms(String where, String[] args, String orderBy) {
        List<Room> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(T_ROOMS, ROOM_COLUMNS,
                    where, args, null, null, orderBy);
            while (c.moveToNext()) {
                list.add(readRoom(c));
            }
            Log.d(TAG, "readRooms(): " + list.size() + " жол оқылды, where = " + where);
        } catch (Exception e) {
            Log.e(TAG, "readRooms() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    private static Room readRoom(Cursor c) {
        return new Room(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3),
                c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7)).withHk(c.getString(8));
    }

    public Room roomById(int id) {
        List<Room> list = readRooms(R_ID + " = ?", new String[]{String.valueOf(id)});
        return list.isEmpty() ? null : list.get(0);
    }

    // ------------------------------------------------------------------
    // INSERT / UPDATE / DELETE — нөмірлер
    // ------------------------------------------------------------------

    public long insertRoom(String number, String category, int floor,
                           int beds, int price, int area, int year) {
        ContentValues v = new ContentValues();
        v.put(R_NUMBER, number);
        v.put(R_CATEGORY, category);
        v.put(R_FLOOR, floor);
        v.put(R_BEDS, beds);
        v.put(R_PRICE, price);
        v.put(R_AREA, area);
        v.put(R_YEAR, year);

        long id = getWritableDatabase().insert(T_ROOMS, null, v);
        if (id == -1) {
            Log.e(TAG, "INSERT сәтсіз: нөмір " + number);
        } else {
            Log.i(TAG, "INSERT: жаңа нөмір _id = " + id + ", нөмірі = " + number);
        }
        return id;
    }

    /** Тек бағаны мен төсек санын жаңартады (UPDATE ... WHERE _id = ?). */
    public int updateRoom(int id, int price, int beds) {
        ContentValues v = new ContentValues();
        v.put(R_PRICE, price);
        v.put(R_BEDS, beds);

        int rows = getWritableDatabase().update(T_ROOMS, v,
                R_ID + " = ?", new String[]{String.valueOf(id)});
        Log.i(TAG, "UPDATE: _id = " + id + ", баға = " + price
                + ", төсек = " + beds + ", өзгерген жол = " + rows);
        return rows;
    }

    /** Барлық нөмірдің бағасын пайызға өзгерту (маусымдық баға). Қайтарады: жол саны. */
    public int changeAllPrices(int percent, String category) {
        String where = category == null ? "" : " WHERE " + R_CATEGORY + " = ?";
        String sql = "UPDATE " + T_ROOMS + " SET " + R_PRICE + " = CAST(ROUND(" + R_PRICE
                + " * (100 + " + percent + ") / 100.0 / 500.0) * 500 AS INTEGER)" + where;
        SQLiteDatabase db = getWritableDatabase();
        if (category == null) {
            db.execSQL(sql);
        } else {
            db.execSQL(sql, new Object[]{category});
        }
        int rows = (int) singleNumber(db, "SELECT changes()");
        Log.i(TAG, "Бағалар " + percent + " % өзгерді (" + (category == null ? "барлығы"
                : category) + "), жол = " + rows);
        return rows;
    }

    /** Нөмірді және оған байланысты барлық брондауларды жояды. */
    public int deleteRoom(int id) {
        SQLiteDatabase db = getWritableDatabase();
        int bookings = db.delete(T_BOOKINGS, B_ROOM + " = ?",
                new String[]{String.valueOf(id)});
        int rows = db.delete(T_ROOMS, R_ID + " = ?",
                new String[]{String.valueOf(id)});
        Log.i(TAG, "DELETE: нөмір _id = " + id + " (жол = " + rows
                + "), онымен бірге " + bookings + " брондау жойылды");
        return rows;
    }

    /** Жөндеуден өткен жылы берілген жылдан ескі нөмірлерді топтап жою. */
    public int deleteOlderThan(int year) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("DELETE FROM " + T_BOOKINGS + " WHERE " + B_ROOM
                + " IN (SELECT " + R_ID + " FROM " + T_ROOMS
                + " WHERE " + R_YEAR + " < ?)", new Object[]{year});
        int rows = db.delete(T_ROOMS, R_YEAR + " < ?",
                new String[]{String.valueOf(year)});
        Log.w(TAG, "DELETE: жөндеуі " + year + " жылдан ескі "
                + rows + " нөмір жойылды");
        return rows;
    }

    /** Базаны бастапқы қалпына келтіру. */
    public void resetData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(T_CHARGES, null, null);
            db.delete(T_PAYMENTS, null, null);
            db.delete(T_EXPENSES, null, null);
            db.delete(T_BOOKINGS, null, null);
            db.delete(T_ROOMS, null, null);
            db.execSQL("DELETE FROM sqlite_sequence WHERE name IN (?, ?, ?, ?, ?)",
                    new Object[]{T_ROOMS, T_BOOKINGS, T_CHARGES, T_PAYMENTS, T_EXPENSES});
            fillRooms(db);
            fillBookings(db);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        Log.w(TAG, "resetData(): база бастапқы қалпына келтірілді");
    }

    // ------------------------------------------------------------------
    // Жинау (housekeeping)
    // ------------------------------------------------------------------

    public int setHousekeeping(int roomId, String hk) {
        ContentValues v = new ContentValues();
        v.put(R_HK, hk);
        int rows = getWritableDatabase().update(T_ROOMS, v, R_ID + " = ?",
                new String[]{String.valueOf(roomId)});
        Log.i(TAG, "Жинау күйі: _id = " + roomId + " -> " + hk);
        return rows;
    }

    /** hk -> нөмір саны (GROUP BY hk). */
    public Map<String, Integer> housekeepingCounts() {
        Map<String, Integer> map = new HashMap<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT " + R_HK + ", COUNT(*) FROM " + T_ROOMS
                    + " GROUP BY " + R_HK, null);
            while (c.moveToNext()) {
                map.put(c.getString(0), c.getInt(1));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return map;
    }

    // ------------------------------------------------------------------
    // Брондаулар: қақтығыс тексеру, құру, күйін өзгерту
    // ------------------------------------------------------------------

    /**
     * Берілген аралықта нөмірді алып тұрған тұрақтар (қайта брондауға тыйым).
     * excludeId: өзгертілетін тұрақтың өзі тексеруге кірмейді (-1 болса бәрі).
     */
    public List<Booking> conflicts(int roomId, String checkin, String checkout, int excludeId) {
        return readBookings("WHERE b.room_id = ? AND " + HOLDS_ROOM
                        + " AND b.checkin < ? AND b.checkout > ? AND b._id <> ? "
                        + "ORDER BY b.checkin",
                new String[]{String.valueOf(roomId), checkout, checkin,
                        String.valueOf(excludeId)});
    }

    public boolean isFree(int roomId, String checkin, int nights) {
        return conflicts(roomId, checkin, Dates.addDays(checkin, nights), -1).isEmpty();
    }

    /** from күнінен бастап nights тәулікке бос болатын ең жақын келу күні (180 күн ішінде). */
    public String nextFreeDate(int roomId, String from, int nights) {
        String day = from;
        for (int i = 0; i < 180; i++) {
            List<Booking> c = conflicts(roomId, day, Dates.addDays(day, nights), -1);
            if (c.isEmpty()) {
                return day;
            }
            // кедергі тұрақтың кету күнінен бастап қайта тексереміз
            String jump = day;
            for (Booking b : c) {
                if (b.getCheckout().compareTo(jump) > 0) {
                    jump = b.getCheckout();
                }
            }
            day = jump.equals(day) ? Dates.addDays(day, 1) : jump;
        }
        return null;
    }

    /**
     * Бос нөмірлер: сыйымдылығы жеткілікті, жөндеуде емес және бұл күндері
     * ешкім алмаған (NOT EXISTS ішкі сұранысы). Арзаны жоғарыда.
     */
    public List<Room> availableRooms(String checkin, String checkout, int persons) {
        String where = R_BEDS + " >= ? AND " + R_HK + " <> 'repair' AND NOT EXISTS ("
                + "SELECT 1 FROM " + T_BOOKINGS + " b WHERE b.room_id = " + T_ROOMS + "." + R_ID
                + " AND " + HOLDS_ROOM + " AND b.checkin < ? AND b.checkout > ?)";
        List<Room> list = readRooms(where, new String[]{String.valueOf(persons), checkout, checkin},
                R_PRICE + " ASC, " + R_NUMBER + " ASC");
        Log.i(TAG, "Бос нөмірлер " + checkin + " – " + checkout + ", " + persons + " адам: "
                + list.size());
        return list;
    }

    /**
     * Жаңа тұрақ. Құны Pricing арқылы есептеледі. Нөмір бос болмаса CONFLICT (-2),
     * базаға жазылмаса -1 қайтарады.
     */
    public long createBooking(int roomId, String guest, String phone, String checkin,
                              int nights, int persons, int userId, String arrival,
                              boolean breakfast, boolean transfer, String pay, int paid,
                              String note) {
        return createBooking(roomId, guest, phone, checkin, nights, persons, userId, arrival,
                breakfast, transfer, pay, paid, note, "");
    }

    /** Промокодпен брондау: код жарамды болса жеңілдік қосылып, қолданылу саны өседі. */
    public long createBooking(int roomId, String guest, String phone, String checkin,
                              int nights, int persons, int userId, String arrival,
                              boolean breakfast, boolean transfer, String pay, int paid,
                              String note, String promo) {
        Room room = roomById(roomId);
        if (room == null) {
            Log.e(TAG, "createBooking(): нөмір табылмады, _id = " + roomId);
            return -1;
        }
        String checkout = Dates.addDays(checkin, nights);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            // тексеру мен жазу бір транзакцияда: екі қабылдаушы бір уақытта брондай алмайды
            if (!conflicts(roomId, checkin, checkout, -1).isEmpty()) {
                Log.w(TAG, "createBooking(): №" + room.getNumber() + " " + checkin + " – "
                        + checkout + " бос емес");
                return CONFLICT;
            }
            String code = promo == null ? "" : promo.trim().toUpperCase(Locale.ROOT);
            int promoPct = code.isEmpty() ? 0 : promoPct(code);
            Pricing p = Pricing.of(ctx, room.getPrice(), checkin, nights, persons, breakfast,
                    transfer, promoPct);
            ContentValues v = new ContentValues();
            v.put(B_ROOM, roomId);
            v.put(B_GUEST, guest);
            v.put(B_NIGHTS, nights);
            v.put(B_PERSONS, persons);
            v.put(B_COST, p.total);
            v.put(B_DATE, Dates.today());
            v.put(B_USER, userId);
            v.put(B_CHECKIN, checkin);
            v.put(B_CHECKOUT, checkout);
            v.put(B_ARRIVAL, arrival);
            v.put(B_BREAKFAST, breakfast ? 1 : 0);
            v.put(B_TRANSFER, transfer ? 1 : 0);
            v.put(B_PAY, pay);
            v.put(B_PHONE, phone);
            v.put(B_STATUS, Booking.ST_BOOKED);
            v.put(B_PAID, Math.min(paid, p.total));
            v.put(B_EXTRAS, p.extras());
            v.put(B_DISCOUNT, p.discount);
            v.put(B_NOTE, note == null ? "" : note);
            v.put(B_PROMO, promoPct > 0 ? code : "");
            long id = db.insert(T_BOOKINGS, null, v);
            insertPayment(db, id, Math.min(paid, p.total), pay, Dates.today());
            if (promoPct > 0) {
                db.execSQL("UPDATE " + T_PROMOS + " SET uses = uses + 1 WHERE code = ?",
                        new Object[]{code});
            }
            db.setTransactionSuccessful();
            Log.i(TAG, "Жаңа тұрақ _id = " + id + ", №" + room.getNumber() + ", " + checkin
                    + " – " + checkout + ", " + nights + " тәулік, құны " + p.total + " тг");
            return id;
        } finally {
            db.endTransaction();
        }
    }

    /** Ескі API (бір күндік брондау бүгіннен): createBooking() арқылы. */
    public long addBooking(int roomId, String guest, int nights, int persons) {
        return createBooking(roomId, guest, "", Dates.today(), nights, persons, 0,
                Prefs.checkinTime(ctx), false, false, "қолма-қол", 0, "");
    }

    /** Қоныстандыру: booked -> in. */
    public boolean checkIn(int bookingId) {
        boolean ok = changeStatus(bookingId, Booking.ST_BOOKED, Booking.ST_IN);
        Log.i(TAG, "Қоныстандыру _id = " + bookingId + ": " + ok);
        return ok;
    }

    /** Шығару: in -> out, нөмір «жинау керек» күйіне өтеді. */
    public boolean checkOut(int bookingId) {
        Booking b = bookingById(bookingId);
        if (b == null || !changeStatus(bookingId, Booking.ST_IN, Booking.ST_OUT)) {
            return false;
        }
        setHousekeeping(b.getRoomId(), Room.HK_DIRTY);
        Log.i(TAG, "Шығару _id = " + bookingId + ", №" + b.getRoomNumber() + " жинауға");
        return true;
    }

    /** Бас тарту: тек әлі қоныстанбаған тұрақ. */
    public boolean cancel(int bookingId) {
        boolean ok = changeStatus(bookingId, Booking.ST_BOOKED, Booking.ST_CANCEL);
        Log.i(TAG, "Бас тарту _id = " + bookingId + ": " + ok);
        return ok;
    }

    private boolean changeStatus(int bookingId, String from, String to) {
        ContentValues v = new ContentValues();
        v.put(B_STATUS, to);
        return getWritableDatabase().update(T_BOOKINGS, v, B_ID + " = ? AND " + B_STATUS + " = ?",
                new String[]{String.valueOf(bookingId), from}) == 1;
    }

    /** Төлем қабылдау (тұрақтың төлем түрімен). */
    public int addPayment(int bookingId, int amount) {
        Booking b = bookingById(bookingId);
        return addPayment(bookingId, amount, b == null || b.getPay().isEmpty()
                ? PAY_METHODS[0] : b.getPay());
    }

    /**
     * Төлем қабылдау: paid += amount (қалдықтан аспайды), кассаға жеке жол жазылады.
     * Қайтарады: жаңа төленген сома.
     */
    public int addPayment(int bookingId, int amount, String method) {
        Booking before = bookingById(bookingId);
        if (before == null) {
            return 0;
        }
        int real = Math.max(0, Math.min(amount, before.getCost() - before.getPaid()));
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_PAID + " = " + B_PAID + " + ? WHERE "
                    + B_ID + " = ?", new Object[]{real, bookingId});
            insertPayment(db, bookingId, real, method, Dates.today());
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        Log.i(TAG, "Төлем _id = " + bookingId + ": +" + real + " тг (" + method + "), барлығы "
                + (before.getPaid() + real));
        return before.getPaid() + real;
    }

    /**
     * Тұрақты ұзарту: extra тәулік қосылады, егер нөмір ол күндері бос болса.
     * Қосымша құн: extra × баға (+ таңғы ас). Қайтарады: true — сәтті.
     */
    public boolean extendStay(int bookingId, int extra) {
        Booking b = bookingById(bookingId);
        if (b == null || extra <= 0 || b.isCancelled() || b.isOut()) {
            return false;
        }
        String newOut = Dates.addDays(b.getCheckout(), extra);
        if (!conflicts(b.getRoomId(), b.getCheckout(), newOut, bookingId).isEmpty()) {
            return false;
        }
        Room r = roomById(b.getRoomId());
        if (r == null) {
            return false;
        }
        Pricing p = Pricing.of(ctx, r.getPrice(), b.getCheckout(), extra, b.getPersons(),
                b.hasBreakfast(), false, 0);
        int add = p.room + p.breakfast;
        getWritableDatabase().execSQL("UPDATE " + T_BOOKINGS + " SET " + B_NIGHTS + " = "
                        + B_NIGHTS + " + ?, " + B_CHECKOUT + " = ?, " + B_COST + " = " + B_COST
                        + " + ?, " + B_EXTRAS + " = " + B_EXTRAS + " + ? WHERE " + B_ID + " = ?",
                new Object[]{extra, newOut, add, p.breakfast, bookingId});
        Log.i(TAG, "Ұзарту _id = " + bookingId + ": +" + extra + " тәулік, +" + add + " тг");
        return true;
    }

    public int updateNote(int bookingId, String note) {
        ContentValues v = new ContentValues();
        v.put(B_NOTE, note);
        return getWritableDatabase().update(T_BOOKINGS, v, B_ID + " = ?",
                new String[]{String.valueOf(bookingId)});
    }

    public int deleteBooking(int id) {
        int rows = getWritableDatabase().delete(T_BOOKINGS, B_ID + " = ?",
                new String[]{String.valueOf(id)});
        Log.i(TAG, "DELETE брондау _id = " + id + ", жол = " + rows);
        return rows;
    }

    // ------------------------------------------------------------------
    // Брондауларды оқу
    // ------------------------------------------------------------------

    private static Booking readBooking(Cursor c) {
        return new Booking(c.getInt(0), c.getInt(1), c.getString(2),
                c.getInt(3), c.getInt(4), c.getInt(5), c.getString(6))
                .details(c.getInt(7), c.getString(8), c.getString(9),
                        c.getInt(10) == 1, c.getInt(11) == 1, c.getString(12))
                .stay(c.getString(13), c.getString(14), c.getString(15), c.getInt(16),
                        c.getInt(17), c.getInt(18), c.getString(19))
                .withRoomNumber(c.getString(20))
                .withRoomCategory(c.getString(21))
                .withPromo(c.getString(22));
    }

    /** BOOKING_SELECT + берілген WHERE/ORDER бөлігі. */
    private List<Booking> readBookings(String tail, String[] args) {
        List<Booking> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(BOOKING_SELECT + tail, args);
            while (c.moveToNext()) {
                list.add(readBooking(c));
            }
        } catch (Exception e) {
            Log.e(TAG, "readBookings() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return list;
    }

    public Booking bookingById(int id) {
        List<Booking> l = readBookings("WHERE b._id = ?", new String[]{String.valueOf(id)});
        return l.isEmpty() ? null : l.get(0);
    }

    /** Бір нөмірдің брондаулары (соңғысы жоғарыда). */
    public List<Booking> bookingsOf(int roomId) {
        List<Booking> list = readBookings("WHERE b.room_id = ? ORDER BY b.checkin DESC, b._id DESC",
                new String[]{String.valueOf(roomId)});
        Log.d(TAG, "bookingsOf(" + roomId + "): " + list.size() + " брондау");
        return list;
    }

    /** Бір клиенттің барлық брондаулары, нөмір нөмірімен (JOIN). */
    public List<Booking> bookingsOfUser(int userId) {
        List<Booking> list = readBookings("WHERE b.user_id = ? "
                        + "ORDER BY b.checkin DESC, b._id DESC",
                new String[]{String.valueOf(userId)});
        Log.d(TAG, "bookingsOfUser(" + userId + "): " + list.size() + " брондау");
        return list;
    }

    /** Күнтізбе үшін: [from, to) аралығымен қиылысатын барлық тұрақтар. */
    public List<Booking> bookingsBetween(String from, String to) {
        return readBookings("WHERE b.status <> 'cancel' AND b.checkin < ? AND b.checkout > ? "
                + "ORDER BY r.number, b.checkin", new String[]{to, from});
    }

    /** Келетіндер: келу күні бүгін немесе өтіп кеткен, бірақ әлі қоныстанбаған. */
    public List<Booking> arrivals(String day) {
        return readBookings("WHERE b.status = 'booked' AND b.checkin <= ? AND b.checkout > ? "
                + "ORDER BY b.checkin, b.arrival, r.number", new String[]{day, day});
    }

    /** Кететіндер: тұрып жатыр, кету күні бүгін немесе өтіп кеткен. */
    public List<Booking> departures(String day) {
        return readBookings("WHERE b.status = 'in' AND b.checkout <= ? "
                + "ORDER BY b.checkout, r.number", new String[]{day});
    }

    /** Қазір қонақүйде тұрғандар. */
    public List<Booking> inHouse() {
        return readBookings("WHERE b.status = 'in' ORDER BY r.number", null);
    }

    /** Келмей қалғандар: кету күні өтіп кеткен, бірақ booked күйінде қалған. */
    public List<Booking> noShows(String day) {
        return readBookings("WHERE b.status = 'booked' AND b.checkout <= ? "
                + "ORDER BY b.checkin DESC", new String[]{day});
    }

    /** Төленбеген қалдығы бар тұрақтар (қарыздар). */
    public List<Booking> unpaid() {
        return readBookings("WHERE b.status <> 'cancel' AND b.cost > b.paid "
                + "ORDER BY (b.cost - b.paid) DESC", null);
    }

    /** Нөмірдің бүгінгі күйі: roomId -> тұрақ (тұрып жатыр немесе бүгін келеді). */
    public Map<Integer, Booking> occupancyOn(String day) {
        Map<Integer, Booking> map = new HashMap<>();
        for (Booking b : readBookings("WHERE " + HOLDS_ROOM
                + " AND ((b.checkin <= ? AND b.checkout > ?) OR b.status = 'in') "
                + "ORDER BY b.status DESC", new String[]{day, day})) {
            Booking prev = map.get(b.getRoomId());
            if (prev == null || b.isInHouse()) {
                map.put(b.getRoomId(), b);
            }
        }
        return map;
    }

    /** Клиенттің соңғы брондауындағы телефон (диалогта алдын ала толтыру үшін). */
    public String lastPhoneOfUser(int userId) {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT " + B_PHONE + " FROM " + T_BOOKINGS
                    + " WHERE " + B_USER + " = ? AND " + B_PHONE + " <> '' ORDER BY "
                    + B_ID + " DESC LIMIT 1", new String[]{String.valueOf(userId)});
            return c.moveToFirst() ? c.getString(0) : "";
        } finally {
            if (c != null) {
                c.close();
            }
        }
    }

    // ------------------------------------------------------------------
    // Қонақтар базасы (CRM): тұрақтар қонақ бойынша топталады
    // ------------------------------------------------------------------

    public static class GuestRow implements java.io.Serializable {
        public final String name;
        public final String phone;
        public final int visits;
        public final int nights;
        public final long spent;
        public final String last;

        GuestRow(String name, String phone, int visits, int nights, long spent, String last) {
            this.name = name;
            this.phone = phone;
            this.visits = visits;
            this.nights = nights;
            this.spent = spent;
            this.last = last;
        }

        /** Тұрақты қонақ: 3 және одан көп тұрақ немесе 500 000 тг жоғары. */
        public boolean isVip() {
            return visits >= 3 || spent >= 500_000;
        }
    }

    /** GROUP BY guest, phone: келу саны, тәулік, жұмсаған сомасы, соңғы келуі. */
    public List<GuestRow> guests(String query) {
        List<GuestRow> list = new ArrayList<>();
        String mask = "%" + (query == null ? "" : query.trim()) + "%";
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT " + B_GUEST + ", " + B_PHONE
                    + ", COUNT(*), SUM(" + B_NIGHTS + "), SUM(" + B_COST + "), MAX(" + B_CHECKIN
                    + ") FROM " + T_BOOKINGS + " WHERE " + COUNTED + " AND (" + B_GUEST
                    + " LIKE ? OR " + B_PHONE + " LIKE ?) GROUP BY " + B_GUEST + ", " + B_PHONE
                    + " ORDER BY SUM(" + B_COST + ") DESC", new String[]{mask, mask});
            while (c.moveToNext()) {
                list.add(new GuestRow(c.getString(0), c.getString(1), c.getInt(2),
                        c.getInt(3), c.getLong(4), c.getString(5)));
            }
        } catch (Exception e) {
            Log.e(TAG, "guests() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        Log.i(TAG, "Қонақтар базасы: " + list.size() + " қонақ, сүзгі «" + query + "»");
        return list;
    }

    public List<Booking> bookingsOfGuest(String name, String phone) {
        return readBookings("WHERE b.guest = ? AND b.phone = ? ORDER BY b.checkin DESC",
                new String[]{name, phone});
    }

    // ------------------------------------------------------------------
    // Пайдаланушылар: кіру және тіркелу
    // ------------------------------------------------------------------

    /** Логин мен құпиясөз бойынша кіру. Сәтсіз болса null. */
    public User login(String username, String password) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query(T_USERS,
                    new String[]{"_id", "username", "role", "full_name"},
                    "username = ? AND pass = ?",
                    new String[]{username, hash(username, password)}, null, null, null);
            if (c.moveToFirst()) {
                Log.i(TAG, "login(): кірді " + username + " (" + c.getString(2) + ")");
                return new User(c.getInt(0), c.getString(1), c.getString(2), c.getString(3));
            }
            Log.w(TAG, "login(): қате логин немесе құпиясөз: " + username);
        } catch (Exception e) {
            Log.e(TAG, "login() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return null;
    }

    public boolean usernameExists(String username) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query(T_USERS, new String[]{"_id"},
                    "username = ?", new String[]{username}, null, null, null);
            return c.getCount() > 0;
        } finally {
            if (c != null) {
                c.close();
            }
        }
    }

    /** Жаңа клиентті тіркейді (рөлі әрқашан client). Қате болса -1. */
    public long register(String username, String password, String fullName) {
        ContentValues v = new ContentValues();
        v.put("username", username);
        v.put("pass", hash(username, password));
        v.put("role", User.CLIENT);
        v.put("full_name", fullName);
        long id = getWritableDatabase().insert(T_USERS, null, v);
        Log.i(TAG, "register(): " + username + ", _id = " + id);
        return id;
    }

    // ------------------------------------------------------------------
    // Есептер (CSV)
    // ------------------------------------------------------------------

    /** Есепті файлға жазуға арналған CSV мәтіні: нөмірлер және тұрақтар. */
    public String reportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(Prefs.hotelName(ctx)).append(": есеп ")
                .append(Dates.today()).append('\n');
        sb.append("# нөмір саны;").append(count()).append('\n');
        sb.append("# брондау саны;").append(bookingCount()).append('\n');
        sb.append("# орташа баға;").append(averagePrice()).append('\n');
        sb.append("# жалпы табыс;").append(totalRevenue()).append('\n');
        sb.append("# төленбеген;").append(outstanding()).append('\n');
        sb.append("number;category;floor;beds;price;area;year_repair;hk;bookings;revenue\n");
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT r.number, r.category, r.floor, r.beds, "
                    + "r.price, r.area, r.year_repair, r.hk, COUNT(b._id), IFNULL(SUM(b.cost), 0) "
                    + "FROM rooms r LEFT JOIN bookings b ON b.room_id = r._id "
                    + "AND b.status <> 'cancel' GROUP BY r._id ORDER BY r.number", null);
            while (c.moveToNext()) {
                for (int i = 0; i < 10; i++) {
                    sb.append(c.getString(i)).append(i < 9 ? ';' : '\n');
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "reportCsv() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        sb.append('\n');
        sb.append("code;room;guest;phone;checkin;checkout;nights;persons;status;cost;paid;balance\n");
        for (Booking b : readBookings("ORDER BY b.checkin, r.number", null)) {
            sb.append(b.code()).append(';').append(b.getRoomNumber()).append(';')
                    .append(b.getGuest().replace(';', ',')).append(';').append(b.getPhone())
                    .append(';').append(b.getCheckin()).append(';').append(b.getCheckout())
                    .append(';').append(b.getNights()).append(';').append(b.getPersons())
                    .append(';').append(b.getStatus()).append(';').append(b.getCost())
                    .append(';').append(b.getPaid()).append(';').append(b.balance()).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Статистика (GROUP BY, JOIN, агрегат функциялар)
    // ------------------------------------------------------------------

    public int count() {
        return (int) singleNumber("SELECT COUNT(*) FROM " + T_ROOMS);
    }

    /** Бас тартылмаған тұрақтар саны. */
    public int bookingCount() {
        return (int) singleNumber("SELECT COUNT(*) FROM " + T_BOOKINGS + " WHERE " + COUNTED);
    }

    public int cancelledCount() {
        return (int) singleNumber("SELECT COUNT(*) FROM " + T_BOOKINGS
                + " WHERE " + B_STATUS + " = 'cancel'");
    }

    public int averagePrice() {
        return (int) singleNumber("SELECT IFNULL(AVG(" + R_PRICE + "), 0) FROM " + T_ROOMS);
    }

    public int minPrice() {
        return (int) singleNumber("SELECT IFNULL(MIN(" + R_PRICE + "), 0) FROM " + T_ROOMS);
    }

    public int maxPrice() {
        return (int) singleNumber("SELECT IFNULL(MAX(" + R_PRICE + "), 0) FROM " + T_ROOMS);
    }

    public int totalRevenue() {
        return (int) singleNumber("SELECT IFNULL(SUM(" + B_COST + "), 0) FROM " + T_BOOKINGS
                + " WHERE " + COUNTED);
    }

    public int totalNights() {
        return (int) singleNumber("SELECT IFNULL(SUM(" + B_NIGHTS + "), 0) FROM " + T_BOOKINGS
                + " WHERE " + COUNTED);
    }

    /** Барлық төленбеген қалдық, тг. */
    public int outstanding() {
        return (int) singleNumber("SELECT IFNULL(SUM(" + B_COST + " - " + B_PAID + "), 0) FROM "
                + T_BOOKINGS + " WHERE " + COUNTED + " AND " + B_COST + " > " + B_PAID);
    }

    /** Бүгін алынған нөмірлер саны (тұрып жатыр немесе бүгінгі түнге брондалған). */
    public int busyRooms() {
        return occupancyOn(Dates.today()).size();
    }

    /** Бүгін бос емес нөмірлердің _id жиыны (тізімдегі күй белгісі үшін). */
    public Set<Integer> bookedRoomIds() {
        return new HashSet<>(occupancyOn(Dates.today()).keySet());
    }

    /**
     * [from, to) аралығында сатылған нөмір-түндер: әр тұрақтың аралыққа түскен бөлігі
     * julianday() арқылы қиылып есептеледі.
     */
    public int soldNights(String from, String to) {
        return (int) singleNumber(getReadableDatabase(),
                "SELECT IFNULL(SUM(MAX(0, MIN(julianday(" + B_CHECKOUT + "), julianday(?)) "
                        + "- MAX(julianday(" + B_CHECKIN + "), julianday(?)))), 0) FROM "
                        + T_BOOKINGS + " WHERE " + COUNTED, new String[]{to, from});
    }

    /** Толымдылық (occupancy), %: сатылған нөмір-түн / (нөмір × күн). */
    public int occupancyPct(String from, String to) {
        int rooms = count();
        int days = Dates.daysBetween(from, to);
        if (rooms == 0 || days <= 0) {
            return 0;
        }
        return Math.round(soldNights(from, to) * 100f / (rooms * days));
    }

    /** Келуі [from, to) аралығына түскен тұрақтардың табысы (қосымшасымен). */
    public long revenueBetween(String from, String to) {
        return singleNumber(getReadableDatabase(), "SELECT IFNULL(SUM(" + B_COST + "), 0) FROM "
                + T_BOOKINGS + " WHERE " + COUNTED + " AND " + B_CHECKIN + " >= ? AND "
                + B_CHECKIN + " < ?", new String[]{from, to});
    }

    /** ADR: бір сатылған түннің орташа бағасы (тек тұру, қосымшасыз). */
    public int adr(String from, String to) {
        return (int) singleNumber(getReadableDatabase(), "SELECT IFNULL(SUM(" + B_COST + " - "
                + B_EXTRAS + ") * 1.0 / NULLIF(SUM(" + B_NIGHTS + "), 0), 0) FROM " + T_BOOKINGS
                + " WHERE " + COUNTED + " AND " + B_CHECKIN + " >= ? AND " + B_CHECKIN
                + " < ?", new String[]{from, to});
    }

    /** RevPAR: бір нөмірге бір күнде түскен табыс (тек тұру). */
    public int revpar(String from, String to) {
        int rooms = count();
        int days = Dates.daysBetween(from, to);
        if (rooms == 0 || days <= 0) {
            return 0;
        }
        long roomRevenue = singleNumber(getReadableDatabase(), "SELECT IFNULL(SUM(" + B_COST
                + " - " + B_EXTRAS + "), 0) FROM " + T_BOOKINGS + " WHERE " + COUNTED + " AND "
                + B_CHECKIN + " >= ? AND " + B_CHECKIN + " < ?", new String[]{from, to});
        return (int) (roomRevenue / ((long) rooms * days));
    }

    /** Орташа тұру ұзақтығы, тәулік (ALOS). */
    public double averageStay() {
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT IFNULL(AVG(" + B_NIGHTS + "), 0) FROM "
                    + T_BOOKINGS + " WHERE " + COUNTED, null);
            return c.moveToFirst() ? c.getDouble(0) : 0;
        } finally {
            if (c != null) {
                c.close();
            }
        }
    }

    /** Қосымша қызметтерден түскен табыс. */
    public int extrasRevenue() {
        return (int) singleNumber("SELECT IFNULL(SUM(" + B_EXTRAS + "), 0) FROM " + T_BOOKINGS
                + " WHERE " + COUNTED);
    }

    /** Қайта келген қонақтар саны (кемінде екі тұрақ). */
    public int repeatGuests() {
        return (int) singleNumber("SELECT COUNT(*) FROM (SELECT 1 FROM " + T_BOOKINGS
                + " WHERE " + COUNTED + " GROUP BY " + B_GUEST + ", " + B_PHONE
                + " HAVING COUNT(*) > 1)");
    }

    /** Соңғы n айдың табысы: GROUP BY substr(checkin, 1, 7); бос айлар 0. */
    public List<StatRow> monthlyRevenue(int months) {
        Map<String, long[]> map = new HashMap<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT substr(" + B_CHECKIN + ", 1, 7) m, "
                    + "SUM(" + B_COST + "), COUNT(*), SUM(" + B_NIGHTS + ") FROM " + T_BOOKINGS
                    + " WHERE " + COUNTED + " AND " + B_CHECKIN + " >= ? GROUP BY m",
                    new String[]{Dates.monthAgo(months - 1) + "-01"});
            while (c.moveToNext()) {
                map.put(c.getString(0), new long[]{c.getLong(1), c.getLong(2), c.getLong(3)});
            }
        } catch (Exception e) {
            Log.e(TAG, "monthlyRevenue() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        List<StatRow> rows = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            String m = Dates.monthAgo(i);
            long[] v = map.get(m);
            if (v == null) {
                v = new long[]{0, 0, 0};
            }
            String label = Dates.monthName(m);
            rows.add(new StatRow(label.substring(0, 1).toUpperCase(Locale.ROOT)
                    + label.substring(1) + " " + m.substring(0, 4),
                    v[1] + " тұрақ, " + v[2] + " тәулік", v[0]));
        }
        return rows;
    }

    /** Келесі n күндегі күнделікті толымдылық, % (болжам диаграммасы үшін). */
    public int[] occupancyForecast(int days) {
        int rooms = Math.max(1, count());
        int[] out = new int[days];
        String today = Dates.today();
        List<Booking> list = bookingsBetween(today, Dates.addDays(today, days));
        for (int i = 0; i < days; i++) {
            String day = Dates.addDays(today, i);
            int n = 0;
            for (Booking b : list) {
                if (!b.isOut() && b.covers(day)) {
                    n++;
                }
            }
            out[i] = Math.round(n * 100f / rooms);
        }
        return out;
    }

    /** Санаттар бойынша табыс (JOIN + GROUP BY), value = сома. */
    public List<StatRow> revenueByCategory() {
        List<StatRow> rows = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery("SELECT r.category, IFNULL(SUM(b.cost), 0), "
                    + "COUNT(b._id), IFNULL(SUM(b.nights), 0) FROM rooms r LEFT JOIN bookings b "
                    + "ON b.room_id = r._id AND b.status <> 'cancel' GROUP BY r.category "
                    + "ORDER BY 2 DESC", null);
            while (c.moveToNext()) {
                rows.add(new StatRow(c.getString(0), c.getInt(2) + " тұрақ, "
                        + c.getInt(3) + " тәулік", c.getLong(1)));
            }
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return rows;
    }

    private long singleNumber(String sql) {
        return singleNumber(getReadableDatabase(), sql);
    }

    private static long singleNumber(SQLiteDatabase db, String sql) {
        return singleNumber(db, sql, null);
    }

    private static long singleNumber(SQLiteDatabase db, String sql, String[] args) {
        Cursor c = null;
        try {
            c = db.rawQuery(sql, args);
            if (c.moveToFirst()) {
                return (long) c.getDouble(0);
            }
        } catch (Exception e) {
            Log.e(TAG, "singleNumber() қатесі: " + sql, e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return 0;
    }

    /** DISTINCT арқылы санаттар тізімі (сүзгі үшін). */
    public List<String> categoryList() {
        return distinct(R_CATEGORY);
    }

    private List<String> distinct(String column) {
        List<String> list = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query(true, T_ROOMS, new String[]{column},
                    null, null, null, null, column + " ASC", null);
            while (c.moveToNext()) {
                list.add(c.getString(0));
            }
        } catch (Exception e) {
            Log.e(TAG, "distinct(" + column + ") қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        Log.d(TAG, "DISTINCT " + column + ": " + list.size() + " мән");
        return list;
    }

    /**
     * Санаттар бойынша статистика: нөмір саны, орташа баға, орташа ауданы.
     * GROUP BY ... HAVING қолданылады.
     */
    public List<String> statsByCategory() {
        List<String> rows = new ArrayList<>();
        for (StatRow r : categoryRows()) {
            rows.add(r.label + " — " + r.value + " нөмір, " + r.sub);
        }
        return rows;
    }

    /**
     * Нөмірлердің табысы: bookings кестесі rooms кестесімен LEFT JOIN арқылы
     * біріктіріліп, әр нөмір бойынша брондау саны мен түскен сома есептеледі.
     */
    public List<String> revenueByRoom() {
        List<String> rows = new ArrayList<>();
        for (StatRow r : revenueRows()) {
            rows.add(r.label + " (" + r.sub + ") — " + RoomAdapter.money((int) r.value) + " тг");
        }
        return rows;
    }

    /** Статистика жолы: диаграмма сызықтары үшін құрылымдалған нәтиже. */
    public static class StatRow {
        public final String label;
        public final String sub;
        public final long value;

        StatRow(String label, String sub, long value) {
            this.label = label;
            this.sub = sub;
            this.value = value;
        }
    }

    /** Санаттар кесімі (GROUP BY ... HAVING), value = нөмір саны. */
    public List<StatRow> categoryRows() {
        List<StatRow> rows = new ArrayList<>();
        String sql = "SELECT " + R_CATEGORY + ", COUNT(*), AVG(" + R_PRICE + "), "
                + "AVG(" + R_AREA + "), MIN(" + R_PRICE + ") "
                + "FROM " + T_ROOMS + " GROUP BY " + R_CATEGORY
                + " HAVING COUNT(*) > 0 ORDER BY COUNT(*) DESC, " + R_CATEGORY + " ASC";
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, null);
            while (c.moveToNext()) {
                rows.add(new StatRow(c.getString(0),
                        "орташа " + RoomAdapter.money((int) Math.round(c.getDouble(2)))
                                + " тг, аудан " + Math.round(c.getDouble(3))
                                + " м², арзаны " + RoomAdapter.money(c.getInt(4)) + " тг",
                        c.getInt(1)));
            }
        } catch (Exception e) {
            Log.e(TAG, "categoryRows() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return rows;
    }

    /** Нөмірлердің табысы (LEFT JOIN + GROUP BY), value = түскен сома. */
    public List<StatRow> revenueRows() {
        List<StatRow> rows = new ArrayList<>();
        String sql = "SELECT r." + R_NUMBER + ", r." + R_CATEGORY + ", "
                + "COUNT(b." + B_ID + "), IFNULL(SUM(b." + B_NIGHTS + "), 0), "
                + "IFNULL(SUM(b." + B_COST + "), 0) "
                + "FROM " + T_ROOMS + " r "
                + "LEFT JOIN " + T_BOOKINGS + " b ON b." + B_ROOM + " = r." + R_ID
                + " AND b." + B_STATUS + " <> 'cancel' "
                + "GROUP BY r." + R_ID + " "
                + "ORDER BY SUM(b." + B_COST + ") DESC, r." + R_NUMBER + " ASC";
        Cursor c = null;
        try {
            c = getReadableDatabase().rawQuery(sql, null);
            while (c.moveToNext()) {
                rows.add(new StatRow("№" + c.getString(0),
                        c.getString(1) + ", " + c.getInt(2) + " брондау, "
                                + c.getInt(3) + " тәулік",
                        c.getLong(4)));
            }
        } catch (Exception e) {
            Log.e(TAG, "revenueRows() қатесі: " + e.getMessage(), e);
        } finally {
            if (c != null) {
                c.close();
            }
        }
        return rows;
    }

    /** Ең көп табыс түсірген нөмір туралы жол. */
    public String topRoom() {
        List<String> rows = revenueByRoom();
        return rows.isEmpty() ? "—" : rows.get(0);
    }

    // ------------------------------------------------------------------
    // Қызметтер шоты (folio)
    // ------------------------------------------------------------------

    public static class Charge {
        public final int id;
        public final int bookingId;
        public final String title;
        public final int amount;
        public final String date;

        Charge(int id, int bookingId, String title, int amount, String date) {
            this.id = id;
            this.bookingId = bookingId;
            this.title = title;
            this.amount = amount;
            this.date = date;
        }
    }

    /** Тұрақ шотына қызмет қосу: құны мен қосымшалары өседі. */
    public void addCharge(int bookingId, String title, int amount) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            insertCharge(db, bookingId, title, amount, Dates.today());
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        Log.i(TAG, "Қызмет _id = " + bookingId + ": " + title + " " + amount + " тг");
    }

    public void deleteCharge(Charge ch) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(T_CHARGES, "_id = ?", new String[]{String.valueOf(ch.id)});
            db.execSQL("UPDATE " + T_BOOKINGS + " SET " + B_COST + " = " + B_COST + " - ?, "
                    + B_EXTRAS + " = " + B_EXTRAS + " - ? WHERE _id = ?",
                    new Object[]{ch.amount, ch.amount, ch.bookingId});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<Charge> chargesOf(int bookingId) {
        List<Charge> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT _id, booking_id, title, amount, date FROM "
                + T_CHARGES + " WHERE booking_id = ? ORDER BY _id", new String[]{String.valueOf(bookingId)});
        try {
            while (c.moveToNext()) {
                list.add(new Charge(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getString(4)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Қызметтер бойынша табыс (GROUP BY title). */
    public List<StatRow> servicesRevenue() {
        List<StatRow> rows = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT title, COUNT(*), SUM(amount) FROM "
                + T_CHARGES + " GROUP BY title ORDER BY 3 DESC", null);
        try {
            while (c.moveToNext()) {
                rows.add(new StatRow(c.getString(0), c.getInt(1) + " рет", c.getLong(2)));
            }
        } finally {
            c.close();
        }
        return rows;
    }

    // ------------------------------------------------------------------
    // Касса: төлемдер мен шығындар
    // ------------------------------------------------------------------

    public static class Money {
        public final int id;
        public final String title;
        public final String sub;
        public final int amount;
        public final String date;
        public final int bookingId;

        Money(int id, String title, String sub, int amount, String date, int bookingId) {
            this.id = id;
            this.title = title;
            this.sub = sub;
            this.amount = amount;
            this.date = date;
            this.bookingId = bookingId;
        }
    }

    /** [from, to) аралығындағы түсімдер: қонақ, нөмір, тәсілі. */
    public List<Money> paymentsBetween(String from, String to) {
        List<Money> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT p._id, b.guest, '№' || r.number || ' · ' "
                + "|| p.method, p.amount, p.date, p.booking_id FROM " + T_PAYMENTS + " p "
                + "JOIN bookings b ON b._id = p.booking_id JOIN rooms r ON r._id = b.room_id "
                + "WHERE p.date >= ? AND p.date < ? ORDER BY p.date DESC, p._id DESC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                list.add(new Money(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3),
                        c.getString(4), c.getInt(5)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Тәсілі бойынша түсім: қолма-қол / карта / Kaspi. */
    public Map<String, Long> receiptsByMethod(String from, String to) {
        Map<String, Long> map = new java.util.LinkedHashMap<>();
        for (String m : PAY_METHODS) {
            map.put(m, 0L);
        }
        Cursor c = getReadableDatabase().rawQuery("SELECT method, SUM(amount) FROM " + T_PAYMENTS
                + " WHERE date >= ? AND date < ? GROUP BY method", new String[]{from, to});
        try {
            while (c.moveToNext()) {
                map.put(c.getString(0), c.getLong(1));
            }
        } finally {
            c.close();
        }
        return map;
    }

    public long receiptsTotal(String from, String to) {
        return singleNumber(getReadableDatabase(), "SELECT IFNULL(SUM(amount), 0) FROM "
                + T_PAYMENTS + " WHERE date >= ? AND date < ?", new String[]{from, to});
    }

    public long addExpense(String title, String category, int amount, String date) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("category", category);
        v.put("amount", amount);
        v.put("date", date);
        long id = getWritableDatabase().insert(T_EXPENSES, null, v);
        Log.i(TAG, "Шығын: " + title + " (" + category + ") " + amount + " тг");
        return id;
    }

    public int deleteExpense(int id) {
        return getWritableDatabase().delete(T_EXPENSES, "_id = ?", new String[]{String.valueOf(id)});
    }

    public List<Money> expensesBetween(String from, String to) {
        List<Money> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT _id, title, category, amount, date FROM "
                + T_EXPENSES + " WHERE date >= ? AND date < ? ORDER BY date DESC, _id DESC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                list.add(new Money(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3),
                        c.getString(4), 0));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long expensesTotal(String from, String to) {
        return singleNumber(getReadableDatabase(), "SELECT IFNULL(SUM(amount), 0) FROM "
                + T_EXPENSES + " WHERE date >= ? AND date < ?", new String[]{from, to});
    }

    /** Шығындар санат бойынша (GROUP BY category). */
    public List<StatRow> expensesByCategory(String from, String to) {
        List<StatRow> rows = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT category, COUNT(*), SUM(amount) FROM "
                + T_EXPENSES + " WHERE date >= ? AND date < ? GROUP BY category ORDER BY 3 DESC",
                new String[]{from, to});
        try {
            while (c.moveToNext()) {
                rows.add(new StatRow(c.getString(0), c.getInt(1) + " жазба", c.getLong(2)));
            }
        } finally {
            c.close();
        }
        return rows;
    }

    /** Айлар бойынша пайда: түсім − шығын, соңғы n ай. value = пайда (теріс болуы мүмкін). */
    public List<StatRow> monthlyProfit(int months) {
        List<StatRow> rows = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            String m = Dates.monthAgo(i);
            String from = m + "-01";
            String to = (i == 0 ? Dates.monthAgo(-1) : Dates.monthAgo(i - 1)) + "-01";
            long in = receiptsTotal(from, to);
            long out = expensesTotal(from, to);
            String label = Dates.monthName(m);
            rows.add(new StatRow(label.substring(0, 1).toUpperCase(Locale.ROOT) + label.substring(1),
                    "түсім " + RoomAdapter.money((int) in) + " · шығын " + RoomAdapter.money((int) out),
                    in - out));
        }
        return rows;
    }

    // ------------------------------------------------------------------
    // Промокодтар
    // ------------------------------------------------------------------

    public static class Promo {
        public final String code;
        public final int pct;
        public final int uses;
        public final int maxUses;
        public final boolean active;

        Promo(String code, int pct, int uses, int maxUses, boolean active) {
            this.code = code;
            this.pct = pct;
            this.uses = uses;
            this.maxUses = maxUses;
            this.active = active;
        }

        public boolean usable() {
            return active && (maxUses == 0 || uses < maxUses);
        }
    }

    /** Жарамды промокодтың пайызы, жарамсыз болса 0. */
    public int promoPct(String code) {
        if (code == null || code.trim().isEmpty()) {
            return 0;
        }
        Cursor c = getReadableDatabase().rawQuery("SELECT pct FROM " + T_PROMOS + " WHERE code = ? "
                + "AND active = 1 AND (max_uses = 0 OR uses < max_uses)",
                new String[]{code.trim().toUpperCase(Locale.ROOT)});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public List<Promo> promos() {
        List<Promo> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT code, pct, uses, max_uses, active FROM "
                + T_PROMOS + " ORDER BY active DESC, code", null);
        try {
            while (c.moveToNext()) {
                list.add(new Promo(c.getString(0), c.getInt(1), c.getInt(2), c.getInt(3),
                        c.getInt(4) == 1));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public boolean savePromo(String code, int pct, int maxUses) {
        ContentValues v = new ContentValues();
        v.put("code", code.trim().toUpperCase(Locale.ROOT));
        v.put("pct", pct);
        v.put("max_uses", maxUses);
        v.put("active", 1);
        return getWritableDatabase().insertWithOnConflict(T_PROMOS, null, v,
                SQLiteDatabase.CONFLICT_REPLACE) != -1;
    }

    public void setPromoActive(String code, boolean active) {
        ContentValues v = new ContentValues();
        v.put("active", active ? 1 : 0);
        getWritableDatabase().update(T_PROMOS, v, "code = ?", new String[]{code});
    }

    public void deletePromo(String code) {
        getWritableDatabase().delete(T_PROMOS, "code = ?", new String[]{code});
    }

    // ------------------------------------------------------------------
    // Қызметкерлер (пайдаланушыларды басқару)
    // ------------------------------------------------------------------

    public List<User> users() {
        List<User> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT _id, username, role, full_name FROM "
                + T_USERS + " ORDER BY CASE role WHEN 'admin' THEN 0 WHEN 'reception' THEN 1 "
                + "WHEN 'maid' THEN 2 ELSE 3 END, username", null);
        try {
            while (c.moveToNext()) {
                list.add(new User(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Жаңа қызметкер немесе клиент. Қате болса -1. */
    public long createUser(String username, String password, String role, String fullName) {
        ContentValues v = new ContentValues();
        v.put("username", username);
        v.put("pass", hash(username, password));
        v.put("role", role);
        v.put("full_name", fullName);
        return getWritableDatabase().insert(T_USERS, null, v);
    }

    public void setPassword(User u, String password) {
        ContentValues v = new ContentValues();
        v.put("pass", hash(u.getUsername(), password));
        getWritableDatabase().update(T_USERS, v, "_id = ?", new String[]{String.valueOf(u.getId())});
    }

    public void setRole(User u, String role) {
        ContentValues v = new ContentValues();
        v.put("role", role);
        getWritableDatabase().update(T_USERS, v, "_id = ?", new String[]{String.valueOf(u.getId())});
    }

    public int deleteUser(int id) {
        return getWritableDatabase().delete(T_USERS, "_id = ?", new String[]{String.valueOf(id)});
    }

    public int ownerCount() {
        return (int) singleNumber("SELECT COUNT(*) FROM " + T_USERS + " WHERE role = 'admin'");
    }

    // ------------------------------------------------------------------
    // Көмекші әдістер
    // ------------------------------------------------------------------

    public static int currentYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    /** Нөмірдің базада бар-жоғын тексереді (қайталануды болдырмау үшін). */
    public boolean numberExists(String number) {
        Cursor c = null;
        try {
            c = getReadableDatabase().query(T_ROOMS, new String[]{R_ID},
                    R_NUMBER + " = ?", new String[]{number}, null, null, null);
            boolean exists = c.getCount() > 0;
            Log.d(TAG, "numberExists(" + number + ") = " + exists);
            return exists;
        } catch (Exception e) {
            Log.e(TAG, "numberExists() қатесі: " + e.getMessage(), e);
            return false;
        } finally {
            if (c != null) {
                c.close();
            }
        }
    }
}
