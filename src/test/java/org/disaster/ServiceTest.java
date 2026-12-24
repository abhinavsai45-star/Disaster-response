package org.disaster;

import org.junit.jupiter.api.*;
import org.disaster.Domain.Account;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ServiceTest {
    @Test void telanganaDirectory() throws Exception {
        Database db=new Database("jdbc:h2:mem:directory"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
        db.initialize();
        db.upgradeDirectory();
        db.upgradeDirectory();
        try(var c=db.open()) {
            var rows=Database.query(c,"SELECT service_name,phone,area,details FROM emergency_contacts");
            assertEquals(4,rows.size());
            assertTrue(rows.stream().allMatch(r->"Telangana".equals(r.get("area")) && !r.get("details").toString().isBlank()));
            assertEquals(Set.of("100","101","108","1070"),new HashSet<>(rows.stream().map(r->r.get("phone")).toList()));
        }
    }
    private Service service;
    private Account admin, resident;
    @BeforeEach void setup() throws Exception {
        Database db=new Database("jdbc:h2:mem:test"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
        db.initialize(); Seed.demo(db); service=new Service(db);
        admin=service.login("admin@demo.local","AdminDemo2026!",true);
        resident=service.login("resident@demo.local","ResidentDemo2026!",false);
        assertNotNull(admin); assertNotNull(resident);
    }
    @Test void incidentLifecycle() throws Exception {
        service.execute(resident,"report",Map.of("type","FIRE","location","Test Zone","description","Simulation","severity","HIGH"));
        long id=((Number)service.rows(resident,"reports").get(0).get("id")).longValue();
        assertThrows(IllegalArgumentException.class,()->service.execute(resident,"verify",Map.of("id",""+id,"status","VERIFIED")));
        assertThrows(IllegalArgumentException.class,()->service.execute(admin,"broadcast",Map.of("id",""+id)));
        service.execute(admin,"verify",Map.of("id",""+id,"status","VERIFIED"));
        service.execute(admin,"broadcast",Map.of("id",""+id,"instructions",""));
        assertEquals("Test Zone",service.rows(resident,"alerts").get(0).get("location"));
        service.execute(admin,"assign",Map.of("report",""+id,"team","1"));
        long assignment=((Number)service.rows(admin,"assignments").get(0).get("id")).longValue();
        service.execute(admin,"progress",Map.of("id",""+assignment,"status","ON_SITE"));
        service.execute(admin,"progress",Map.of("id",""+assignment,"status","COMPLETED"));
        assertEquals("RESOLVED",service.rows(resident,"reports").get(0).get("status"));
        assertFalse(service.rows(resident,"history").isEmpty());
        assertTrue(Views.csv(service.rows(admin,"analytics")).contains("incident_count"));
    }
    @Test void managementAndRegistration() throws Exception {
        service.register("New Resident","new@example.local","Password123!","Contact");
        assertNotNull(service.login("new@example.local","Password123!",false));
        assertNull(service.login("new@example.local","wrong",false));
        assertThrows(IllegalArgumentException.class,()->service.register("Duplicate","new@example.local","Password123!","Contact"));
        service.execute(resident,"profile",Map.of("name","Updated","contact","New contact"));
        service.execute(resident,"request",Map.of("location","Test Zone","details","Help needed"));
        service.execute(admin,"shelterAdd",Map.of("name","Hall","address","1 Test Road","area","West","capacity","20","occupied","5","contact","Desk"));
        assertEquals(1,service.nearby(resident,"West").size());
        assertThrows(IllegalArgumentException.class,()->service.execute(admin,"shelterAdd",Map.of("name","Bad","address","1","area","West","capacity","2","occupied","5","contact","Desk")));
        service.execute(admin,"teamAdd",Map.of("name","Team","specialty","General","contact","Desk"));
        service.execute(admin,"contactAdd",Map.of("name","Local service","phone","Demo","area","West"));
        assertThrows(IllegalArgumentException.class,()->service.rows(resident,"users"));
    }
}

