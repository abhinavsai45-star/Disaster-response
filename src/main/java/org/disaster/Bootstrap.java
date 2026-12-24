package org.disaster;

import java.sql.*;
import java.util.Locale;

public final class Bootstrap {
    private Bootstrap() {}
    public static void createAdmin(Database db) throws Exception {
        String name=Database.env("DISASTER_ADMIN_NAME","Administrator").trim();
        String email=Database.env("DISASTER_ADMIN_EMAIL","").trim().toLowerCase(Locale.ROOT);
        String password=Database.env("DISASTER_ADMIN_PASSWORD","");
        if(name.isEmpty() || name.length()>120 || email.length()>190 ||
            !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || password.length()<12 || password.length()>128)
            throw new IllegalArgumentException("Set valid admin name, email and a 12–128 character password in environment variables.");
        try(Connection c=db.open()) {
            Database.insert(c,"INSERT INTO admins(name,email,password_hash) VALUES(?,?,?)",name,email,Passwords.hash(password));
        }
        System.out.println("Administrator created.");
    }
}

