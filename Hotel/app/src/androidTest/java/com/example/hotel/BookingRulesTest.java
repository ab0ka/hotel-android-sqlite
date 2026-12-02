package com.example.hotel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Брондау ережелері нақты SQLite базасында (эмулятор/құрылғы):
 * қайта брондауға тыйым, бос нөмір іздеу, ұзарту, шығару → жинау, төлем.
 */
@RunWith(AndroidJUnit4.class)
public class BookingRulesTest {

    private DbHelper db;
    private Room room;
    private String day;

    @Before
    public void setUp() {
        Context c = ApplicationProvider.getApplicationContext();
        db = new DbHelper(c);
        db.resetData();
        room = db.roomById(3); // №103: демо-деректерде тек +4 күннен брондалған
        assertNotNull(room);
        day = Dates.addDays(Dates.today(), 30);
    }

    @After
    public void tearDown() {
        db.resetData();
        db.close();
    }

    @Test
    public void overlappingBookingIsRejected() {
        long first = db.createBooking(room.getId(), "A", "", day, 3, 1, 0, "14:00",
                false, false, "карта", 0, "");
        assertTrue(first > 0);
        long overlap = db.createBooking(room.getId(), "B", "", Dates.addDays(day, 2), 2, 1, 0,
                "14:00", false, false, "карта", 0, "");
        assertEquals(DbHelper.CONFLICT, overlap);
        // кету күні — келесі қонақтың келу күні: қақтығыс емес
        long backToBack = db.createBooking(room.getId(), "C", "", Dates.addDays(day, 3), 1, 1, 0,
                "14:00", false, false, "карта", 0, "");
        assertTrue(backToBack > 0);
    }

    @Test
    public void cancelledBookingFreesTheRoom() {
        long id = db.createBooking(room.getId(), "A", "", day, 2, 1, 0, "14:00",
                false, false, "карта", 0, "");
        assertFalse(db.isFree(room.getId(), day, 1));
        assertTrue(db.cancel((int) id));
        assertTrue(db.isFree(room.getId(), day, 1));
    }

    @Test
    public void availabilitySearchExcludesBusyAndRepairRooms() {
        db.createBooking(room.getId(), "A", "", day, 2, 1, 0, "14:00", false, false, "карта", 0, "");
        List<Room> free = db.availableRooms(day, Dates.addDays(day, 1), 1);
        for (Room r : free) {
            assertFalse(r.getId() == room.getId());
            assertFalse(r.isRepair());
        }
        List<Room> big = db.availableRooms(day, Dates.addDays(day, 1), 5);
        for (Room r : big) {
            assertTrue(r.getBeds() >= 5);
        }
    }

    @Test
    public void nextFreeDateJumpsOverBookings() {
        db.createBooking(room.getId(), "A", "", day, 4, 1, 0, "14:00", false, false, "карта", 0, "");
        assertEquals(Dates.addDays(day, 4), db.nextFreeDate(room.getId(), day, 2));
    }

    @Test
    public void extendStopsAtNextGuest() {
        long a = db.createBooking(room.getId(), "A", "", day, 2, 1, 0, "14:00", false, false, "карта", 0, "");
        db.createBooking(room.getId(), "B", "", Dates.addDays(day, 3), 2, 1, 0, "14:00", false, false, "карта", 0, "");
        assertTrue(db.extendStay((int) a, 1));
        assertFalse(db.extendStay((int) a, 1));
        Booking b = db.bookingById((int) a);
        assertEquals(3, b.getNights());
        // құны демалыс үстемесімен бірге: Pricing-пен бірдей есептелуі керек
        Context c = ApplicationProvider.getApplicationContext();
        assertEquals(Pricing.of(c, room.getPrice(), day, 3, 1, false, false, 0).total, b.getCost());
    }

    @Test
    public void promoCodeGivesDiscountAndCountsUse() {
        long id = db.createBooking(room.getId(), "A", "", day, 2, 1, 0, "14:00", false, false,
                "карта", 0, "", "welcome10");
        Booking b = db.bookingById((int) id);
        assertEquals("WELCOME10", b.getPromo());
        assertTrue(b.getDiscount() > 0);
        assertEquals(0, db.promoPct("NOSUCHCODE"));
    }

    @Test
    public void chargeIncreasesCostAndCanBeRemoved() {
        long id = db.createBooking(room.getId(), "A", "", day, 1, 1, 0, "14:00", false, false,
                "карта", 0, "");
        int cost = db.bookingById((int) id).getCost();
        db.addCharge((int) id, "SPA", 15000);
        assertEquals(cost + 15000, db.bookingById((int) id).getCost());
        db.deleteCharge(db.chargesOf((int) id).get(0));
        assertEquals(cost, db.bookingById((int) id).getCost());
    }

    @Test
    public void checkoutMarksRoomDirtyAndPaymentIsCapped() {
        long before = db.receiptsTotal(Dates.today(), Dates.addDays(Dates.today(), 1));
        long id = db.createBooking(room.getId(), "A", "", Dates.today(), 1, 1, 0, "14:00",
                false, false, "карта", 0, "");
        assertTrue(id > 0);
        assertTrue(db.checkIn((int) id));
        assertFalse("екі рет қоныстандыруға болмайды", db.checkIn((int) id));
        db.addPayment((int) id, 10_000_000, "Kaspi");
        Booking paid = db.bookingById((int) id);
        assertEquals(paid.getCost(), paid.getPaid());
        // кассада дәл бір төлем жолы, қалдықтан аспайды
        assertEquals(paid.getCost(), db.receiptsTotal(Dates.today(), Dates.addDays(Dates.today(), 1))
                - before);
        assertTrue(db.checkOut((int) id));
        assertTrue(db.roomById(room.getId()).isDirty());
    }
}
