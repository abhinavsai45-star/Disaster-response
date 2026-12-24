package org.disaster;

import java.sql.*;
import static org.disaster.Database.*;

public final class DirectoryDefaults {
    private DirectoryDefaults() {}
    private static final String[][] ENTRIES = {
        {"Police","100","Telangana","Police control room for urgent police assistance. Universal emergency number 112 is also available."},
        {"Fire department","101","Telangana","Fire and rescue emergencies. Dial 112 for coordinated emergency response."},
        {"Ambulance","108","Telangana","Emergency medical and accident assistance. Dial 112 for coordinated emergency response."},
        {"Disaster management authority","1070","Telangana","State Control Room for disaster coordination. For immediate danger dial 112."}
    };
    public static void populate(Connection c) throws SQLException {
        for(String[] e:ENTRIES) {
            var existing=query(c,"SELECT id,phone,area,details FROM emergency_contacts WHERE service_name=?",e[0]);
            if(existing.isEmpty()) {
                insert(c,"INSERT INTO emergency_contacts(service_name,phone,area,details) VALUES(?,?,?,?)",e[0],e[1],e[2],e[3]);
            } else {
                for(var row:existing) {
                    if("Replace with local number".equals(row.get("phone")) && "Demo district".equals(row.get("area")))
                        update(c,"UPDATE emergency_contacts SET phone=?,area=?,details=? WHERE id=?",e[1],e[2],e[3],row.get("id"));
                }
            }
        }
    }
}
