package org.disaster;

import java.sql.*;
import static org.disaster.Database.*;

public final class Seed {
    private Seed() {}
    public static void demo(Database db) throws Exception {
        try(Connection c=db.open()) {
            c.setAutoCommit(false);
            try {
                if(query(c,"SELECT id FROM admins WHERE email=?","admin@demo.local").isEmpty())
                    insert(c,"INSERT INTO admins(name,email,password_hash) VALUES(?,?,?)","Demo Administrator","admin@demo.local",Passwords.hash("AdminDemo2026!"));
                if(query(c,"SELECT id FROM users WHERE email=?","resident@demo.local").isEmpty())
                    insert(c,"INSERT INTO users(name,email,password_hash,contact) VALUES(?,?,?,?)","Demo Resident","resident@demo.local",Passwords.hash("ResidentDemo2026!"),"Demo contact");
                if(query(c,"SELECT id FROM shelters").isEmpty()) {
                    insert(c,"INSERT INTO shelters(name,address,area,capacity,occupied,contact) VALUES(?,?,?,?,?,?)","Community Hall","10 Example Street","North District",120,35,"Demo desk");
                    insert(c,"INSERT INTO shelters(name,address,area,capacity,occupied,contact) VALUES(?,?,?,?,?,?)","Central School","25 Sample Road","Central District",200,80,"Demo desk");
                }
                if(query(c,"SELECT id FROM rescue_teams").isEmpty())
                    insert(c,"INSERT INTO rescue_teams(name,specialty,contact) VALUES(?,?,?)","Demo Response Team","Flood response","Demo desk");
                if(query(c,"SELECT id FROM disaster_reports").isEmpty()) {
                    long user=((Number)query(c,"SELECT id FROM users WHERE email=?","resident@demo.local").get(0).get("id")).longValue();
                    long report=insert(c,"INSERT INTO disaster_reports(user_id,disaster_type,location,description,severity,status) VALUES(?,?,?,?,?,'VERIFIED')",
                        user,"FLOOD","North District","Simulated rising water near the community hall.","HIGH");
                    insert(c,"INSERT INTO incident_history(report_id,event_text) VALUES(?,?)",report,"Demo report verified");
                    insert(c,"INSERT INTO emergency_alerts(report_id,location,severity,instructions) VALUES(?,?,?,?)",report,"North District","HIGH",
                        "Simulation: move to higher ground and avoid moving water.");
                }
                c.commit();
            } catch(Exception e) { c.rollback(); throw e; }
        }
    }
}

