package com.example.hotel;

import java.util.Calendar;
import java.util.Locale;

/**
 * Күндермен жұмыс: базада күн ISO түрінде сақталады (YYYY-MM-DD), сондықтан
 * жолдарды салыстыру күндерді салыстыруға тең. minSdk 24 болғандықтан java.time
 * орнына Calendar қолданылады.
 */
public final class Dates {

    private static final String[] MONTHS = {
            "қаңтар", "ақпан", "наурыз", "сәуір", "мамыр", "маусым",
            "шілде", "тамыз", "қыркүйек", "қазан", "қараша", "желтоқсан"
    };

    private static final String[] MONTHS_SHORT = {
            "қаң", "ақп", "нау", "сәу", "мам", "мау",
            "шіл", "там", "қыр", "қаз", "қар", "жел"
    };

    /** Calendar.DAY_OF_WEEK бойынша: 1 = жексенбі. */
    private static final String[] WEEKDAYS = {"", "жс", "дс", "сс", "ср", "бс", "жм", "сб"};

    private Dates() {
    }

    public static String today() {
        return iso(Calendar.getInstance());
    }

    public static String iso(Calendar c) {
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    public static String iso(int year, int month0, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day);
    }

    /** ISO жолынан Calendar (уақыты 12:00, жаз уақытына ауысуда күн жылжымасын). */
    public static Calendar parse(String iso) {
        Calendar c = Calendar.getInstance();
        c.clear();
        try {
            c.set(Integer.parseInt(iso.substring(0, 4)),
                    Integer.parseInt(iso.substring(5, 7)) - 1,
                    Integer.parseInt(iso.substring(8, 10)), 12, 0, 0);
        } catch (RuntimeException e) {
            return parse(today());
        }
        return c;
    }

    public static String addDays(String iso, int days) {
        Calendar c = parse(iso);
        c.add(Calendar.DAY_OF_MONTH, days);
        return iso(c);
    }

    /** to - from, тәулікпен. */
    public static int daysBetween(String from, String to) {
        long a = parse(from).getTimeInMillis();
        long b = parse(to).getTimeInMillis();
        return (int) Math.round((b - a) / 86_400_000.0);
    }

    /** «3 желтоқсан» */
    public static String pretty(String iso) {
        Calendar c = parse(iso);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    /** «3 жел» */
    public static String shortDate(String iso) {
        Calendar c = parse(iso);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS_SHORT[c.get(Calendar.MONTH)];
    }

    /** «3–5 желтоқсан» немесе «30 қараша – 2 желтоқсан» */
    public static String range(String from, String to) {
        if (from.equals(to)) {
            return pretty(from);
        }
        Calendar a = parse(from);
        Calendar b = parse(to);
        if (a.get(Calendar.MONTH) == b.get(Calendar.MONTH)
                && a.get(Calendar.YEAR) == b.get(Calendar.YEAR)) {
            return a.get(Calendar.DAY_OF_MONTH) + "–" + pretty(to);
        }
        return pretty(from) + " – " + pretty(to);
    }

    public static String weekday(String iso) {
        return WEEKDAYS[parse(iso).get(Calendar.DAY_OF_WEEK)];
    }

    public static boolean isWeekend(String iso) {
        int d = parse(iso).get(Calendar.DAY_OF_WEEK);
        return d == Calendar.SATURDAY || d == Calendar.SUNDAY;
    }

    public static int dayOfMonth(String iso) {
        return parse(iso).get(Calendar.DAY_OF_MONTH);
    }

    /** «2026-12» -> «желтоқсан» */
    public static String monthName(String yearMonth) {
        try {
            return MONTHS[Integer.parseInt(yearMonth.substring(5, 7)) - 1];
        } catch (RuntimeException e) {
            return yearMonth;
        }
    }

    public static String monthShort(String yearMonth) {
        try {
            return MONTHS_SHORT[Integer.parseInt(yearMonth.substring(5, 7)) - 1];
        } catch (RuntimeException e) {
            return yearMonth;
        }
    }

    /** Ағымдағы айдан бастап n ай бұрынғы «YYYY-MM». */
    public static String monthAgo(int n) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -n);
        return String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1);
    }
}
