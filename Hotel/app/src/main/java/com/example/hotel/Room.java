package com.example.hotel;

/**
 * Қонақүй нөмірі туралы мәліметтерді сақтайтын модель класы.
 * Бір объект rooms кестесіндегі бір жолға сәйкес келеді.
 */
public class Room implements java.io.Serializable {

    private final int id;
    private final String number;
    private final String category;
    private final int floor;
    private final int beds;
    private final int price;
    private final int area;
    private final int yearRepair;

    public static final String HK_CLEAN = "clean";
    public static final String HK_DIRTY = "dirty";
    public static final String HK_REPAIR = "repair";

    /** Жинау күйі: таза, жинау керек немесе жөндеуде (сатуға жабық). */
    private String hk = HK_CLEAN;

    public Room(int id, String number, String category, int floor,
                int beds, int price, int area, int yearRepair) {
        this.id = id;
        this.number = number;
        this.category = category;
        this.floor = floor;
        this.beds = beds;
        this.price = price;
        this.area = area;
        this.yearRepair = yearRepair;
    }

    public int getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public String getCategory() {
        return category;
    }

    public int getFloor() {
        return floor;
    }

    public int getBeds() {
        return beds;
    }

    public int getPrice() {
        return price;
    }

    public int getArea() {
        return area;
    }

    public int getYearRepair() {
        return yearRepair;
    }

    public String getHk() {
        return hk;
    }

    public Room withHk(String value) {
        this.hk = value == null || value.isEmpty() ? HK_CLEAN : value;
        return this;
    }

    public boolean isDirty() {
        return HK_DIRTY.equals(hk);
    }

    public boolean isRepair() {
        return HK_REPAIR.equals(hk);
    }

    public static String hkTitle(String hk) {
        if (HK_DIRTY.equals(hk)) {
            return "жинау керек";
        } else if (HK_REPAIR.equals(hk)) {
            return "жөндеуде";
        }
        return "таза";
    }

    public static int hkColor(String hk) {
        if (HK_DIRTY.equals(hk)) {
            return R.color.warm;
        } else if (HK_REPAIR.equals(hk)) {
            return R.color.warn;
        }
        return R.color.stain_2;
    }

    /** Нөмір үлкен (отбасылық) болып саналады ма. */
    public boolean isFamily() {
        return beds >= 3;
    }

    /** Соңғы жөндеуден кейін өткен жыл саны. */
    public int repairAge(int currentYear) {
        return currentYear - yearRepair;
    }

    /** Бір төсекке шаққандағы баға. */
    public int pricePerBed() {
        if (beds <= 0) {
            return price;
        }
        return price / beds;
    }

    /** Тізімде көрсетілетін қысқа атау. */
    public String title() {
        return "№" + number + " · " + category;
    }

    @Override
    public String toString() {
        return title();
    }
}
