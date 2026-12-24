package org.disaster;

import java.util.*;
import org.disaster.Domain.*;

public final class Catalog {
    public record Field(String key, String label, List<String> choices, boolean multiline) {}
    public record Action(String key, String label, boolean admin, List<Field> fields) {}
    public record Page(String key, String label, boolean admin, List<Action> actions) {}
    private static Field f(String k, String l) { return new Field(k,l,List.of(),false); }
    private static Field t(String k, String l) { return new Field(k,l,List.of(),true); }
    private static Field choice(String k, String l, String... values) {
        return new Field(k,l,List.of(values),false);
    }
    private static Action a(String k, String l, boolean admin, Field... fields) {
        return new Action(k,l,admin,List.of(fields));
    }
    private static Page p(String k, String l, boolean admin, Action... actions) {
        return new Page(k,l,admin,List.of(actions));
    }
    public static final List<Page> PAGES = List.of(
        p("overview","Overview",false),
        p("profile","My profile",false,a("profile","Update profile",false,f("name","Name"),f("contact","Emergency contact"))),
        p("reports","Disaster reports",false,
            a("report","Submit report",false,choice("type","Disaster type",Arrays.stream(DisasterType.values()).map(Enum::name).toArray(String[]::new)),
              f("location","Location"),t("description","Description"),
              choice("severity","Severity",Arrays.stream(Severity.values()).map(Enum::name).toArray(String[]::new))),
            a("verify","Verify or reject",true,f("id","Report ID"),choice("status","Decision","VERIFIED","REJECTED"))),
        p("alerts","Emergency alerts",false,
            a("broadcast","Broadcast alert",true,f("id","Verified report ID"),t("instructions","Safety instructions (blank uses type guidance)")),
            a("alertUpdate","Update alert",true,f("id","Alert ID"),t("instructions","Safety instructions"),choice("active","Visibility","ACTIVE","CLOSED"))),
        p("shelters","Shelter locator",false,
            a("shelterAdd","Add shelter",true,f("name","Name"),f("address","Address"),f("area","Area"),f("capacity","Capacity"),f("occupied","Occupied"),f("contact","Contact")),
            a("shelterUpdate","Update shelter",true,f("id","Shelter ID"),f("name","Name"),f("address","Address"),f("area","Area"),f("capacity","Capacity"),f("occupied","Occupied"),f("contact","Contact"))),
        p("teams","Rescue teams",false,
            a("teamAdd","Add team",true,f("name","Name"),f("specialty","Specialty"),f("contact","Contact")),
            a("teamUpdate","Update team",true,f("id","Team ID"),f("name","Name"),f("specialty","Specialty"),f("contact","Contact"))),
        p("assignments","Rescue assignments",false,
            a("assign","Assign team",true,f("report","Report ID"),f("team","Team ID")),
            a("progress","Update progress",true,f("id","Assignment ID"),choice("status","Status","DISPATCHED","ON_SITE","COMPLETED")),
            a("simulate","Simulate next step",true,f("id","Assignment ID"))),
        p("assistance","Assistance requests",false,
            a("request","Request assistance",false,f("location","Location"),t("details","Details")),
            a("requestUpdate","Update request",true,f("id","Request ID"),choice("status","Status","OPEN","IN_PROGRESS","CLOSED"))),
        p("contacts","Emergency directory",false,
            a("contactAdd","Add contact",true,f("name","Service"),f("phone","Phone"),f("area","Area"),t("details","Service details")),
            a("contactUpdate","Update contact",true,f("id","Contact ID"),f("name","Service"),f("phone","Phone"),f("area","Area"),t("details","Service details"))),
        p("history","Incident history",false),
        p("users","User management",true,
            a("userActive","Set user access",true,f("id","User ID"),choice("active","Access","ACTIVE","DISABLED"))),
        p("analytics","Analytics",true)
    );
    public static Page page(String key) {
        return PAGES.stream().filter(p->p.key().equals(key)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown page"));
    }
    public static Action action(String key) {
        return PAGES.stream().flatMap(p->p.actions().stream()).filter(a->a.key().equals(key)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Unknown action"));
    }
}

