package com.example.hotel;

import java.io.Serializable;

/**
 * Жүйе пайдаланушысы: әкімші (admin) немесе клиент (client).
 * Serializable: Intent арқылы бір Activity-ден екіншісіне беруге болады.
 */
public class User implements Serializable {

    public static final String ADMIN = "admin";
    public static final String CLIENT = "client";
    /** Ресепшн: брондау, қоныстандыру, төлем; қаржы мен баптауларсыз. */
    public static final String RECEPTION = "reception";
    /** Жинаушы: тек жинау экраны. */
    public static final String HOUSEKEEPER = "maid";

    public static final String[] ROLES = {ADMIN, RECEPTION, HOUSEKEEPER, CLIENT};

    private final int id;
    private final String username;
    private final String role;
    private final String fullName;

    public User(int id, String username, String role, String fullName) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.fullName = fullName;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public String getFullName() {
        return fullName;
    }

    /** Қызметкер (иесі немесе ресепшн): брондаулармен жұмыс істей алады. */
    public boolean isAdmin() {
        return ADMIN.equals(role) || RECEPTION.equals(role);
    }

    /** Иесі: қаржы, баптаулар, қызметкерлер, деректерді жою. */
    public boolean isOwner() {
        return ADMIN.equals(role);
    }

    public boolean isHousekeeper() {
        return HOUSEKEEPER.equals(role);
    }

    /** Экранда көрсетілетін рөл атауы. */
    public String roleTitle() {
        return roleTitle(role);
    }

    public static String roleTitle(String role) {
        if (ADMIN.equals(role)) {
            return "әкімші";
        } else if (RECEPTION.equals(role)) {
            return "ресепшн";
        } else if (HOUSEKEEPER.equals(role)) {
            return "жинаушы";
        }
        return "клиент";
    }
}
