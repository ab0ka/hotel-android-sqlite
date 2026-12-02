package com.example.hotel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Күн арифметикасы: брондау қақтығысы мен күнтізбе осыған сүйенеді. */
public class DatesTest {

    @Test
    public void addDaysCrossesMonthAndYear() {
        assertEquals("2026-12-01", Dates.addDays("2026-11-30", 1));
        assertEquals("2027-01-02", Dates.addDays("2026-12-30", 3));
        assertEquals("2028-02-29", Dates.addDays("2028-02-28", 1));
        assertEquals("2026-11-29", Dates.addDays("2026-12-01", -2));
    }

    @Test
    public void daysBetweenIgnoresDaylightSaving() {
        assertEquals(1, Dates.daysBetween("2026-03-28", "2026-03-29"));
        assertEquals(31, Dates.daysBetween("2026-03-01", "2026-04-01"));
        assertEquals(-3, Dates.daysBetween("2026-12-04", "2026-12-01"));
        assertEquals(365, Dates.daysBetween("2026-01-01", "2027-01-01"));
    }

    @Test
    public void isoStringsCompareLikeDates() {
        assertTrue("2026-12-09".compareTo("2026-12-10") < 0);
        assertTrue("2026-09-30".compareTo("2026-10-01") < 0);
    }

    @Test
    public void prettyRangeInKazakh() {
        assertEquals("3 желтоқсан", Dates.pretty("2026-12-03"));
        assertEquals("3–5 желтоқсан", Dates.range("2026-12-03", "2026-12-05"));
        assertEquals("30 қараша – 2 желтоқсан", Dates.range("2026-11-30", "2026-12-02"));
    }

    @Test
    public void weekend() {
        assertTrue(Dates.isWeekend("2026-12-05"));   // сенбі
        assertTrue(Dates.isWeekend("2026-12-06"));   // жексенбі
        assertFalse(Dates.isWeekend("2026-12-07"));  // дүйсенбі
        assertEquals("дс", Dates.weekday("2026-12-07"));
    }

    @Test
    public void bookingCoversHalfOpenInterval() {
        Booking b = new Booking(1, 1, "Тест", 3, 1, 0, "2026-12-01")
                .details(0, "2026-12-03", "14:00", false, false, "")
                .stay("", "2026-12-06", Booking.ST_BOOKED, 0, 0, 0, "");
        assertFalse(b.covers("2026-12-02"));
        assertTrue(b.covers("2026-12-03"));
        assertTrue(b.covers("2026-12-05"));
        assertFalse("кету күні келесі қонаққа бос", b.covers("2026-12-06"));
    }

    @Test
    public void balanceNeverNegativeAndZeroWhenCancelled() {
        Booking b = new Booking(1, 1, "Тест", 2, 1, 50000, "2026-12-01")
                .stay("", "", Booking.ST_IN, 20000, 0, 0, "");
        assertEquals(30000, b.balance());
        Booking c = new Booking(2, 1, "Тест", 2, 1, 50000, "2026-12-01")
                .stay("", "", Booking.ST_CANCEL, 0, 0, 0, "");
        assertEquals(0, c.balance());
        assertEquals("QN-00002", c.code());
    }
}
