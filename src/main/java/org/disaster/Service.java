package org.disaster;

import java.sql.*;
import java.util.*;
import org.disaster.Domain.*;
import static org.disaster.Database.*;

public final class Service {
    private final Database db;
    private final ArrayList<Map<String,Object>> reportCache = new ArrayList<>();
    private final HashMap<String,String> contactIndex = new HashMap<>();
    private final Queue<Long> notifications = new ArrayDeque<>();
    public Service(Database db) { this.db=db; }
    private static String clean(String s, String label, int max) {
        s=s==null?"":s.trim();
        if(s.isEmpty() || s.length()>max) throw new IllegalArgumentException(label+" is required (max "+max+" characters).");
        return s;
    }
    private static String email(String s) {
        s=clean(s,"Email",190).toLowerCase(Locale.ROOT);
        if(!s.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalArgumentException("Enter a valid email.");
        return s;
    }
    public void register(String name,String email,String password,String contact) throws SQLException {
        name=clean(name,"Name",120); email=email(email); contact=clean(contact,"Emergency contact",120);
        if(password==null || password.length()<8 || password.length()>128) throw new IllegalArgumentException("Password must have 8 to 128 characters.");
        try(Connection c=db.open()) {
            try { insert(c,"INSERT INTO users(name,email,password_hash,contact) VALUES(?,?,?,?)",name,email,Passwords.hash(password),contact); }
            catch(SQLIntegrityConstraintViolationException e) { throw new IllegalArgumentException("Email is already registered."); }
        }
    }
    public Account login(String email,String password,boolean admin) throws SQLException {
        if(email==null || password==null || password.length()>128) return null;
        try(Connection c=db.open()) {
            var rows=query(c,admin?"SELECT id,name,email,password_hash FROM admins WHERE email=?":
                "SELECT id,name,email,password_hash FROM users WHERE email=? AND active=TRUE",email.trim().toLowerCase(Locale.ROOT));
            if(rows.isEmpty()) return null;
            var r=rows.get(0);
            if(!Passwords.matches(password,(String)r.get("password_hash"))) return null;
            long id=((Number)r.get("id")).longValue();
            return admin?new Administrator(id,(String)r.get("name"),(String)r.get("email")):
                new Resident(id,(String)r.get("name"),(String)r.get("email"));
        }
    }
    public boolean current(Account a) throws SQLException {
        if(a==null) return false;
        try(Connection c=db.open()) {
            return !query(c,a.isAdmin()?"SELECT id FROM admins WHERE id=?":"SELECT id FROM users WHERE id=? AND active=TRUE",a.id()).isEmpty();
        }
    }
    private void require(Account a,boolean admin) throws SQLException {
        if(!current(a) || (admin && !a.isAdmin())) throw new IllegalArgumentException("Access denied. Sign in again.");
    }
    public List<Map<String,Object>> rows(Account a,String page) throws SQLException {
        Catalog.Page p=Catalog.page(page); require(a,p.admin());
        boolean admin=a.isAdmin();
        try(Connection c=db.open()) {
            return switch(page) {
                case "overview" -> query(c,"SELECT 'Active alerts' AS metric, COUNT(*) AS total FROM emergency_alerts WHERE active=TRUE UNION ALL SELECT 'Open reports', COUNT(*) FROM disaster_reports WHERE status IN ('PENDING','VERIFIED','RESPONDING') UNION ALL SELECT 'Available shelters', COUNT(*) FROM shelters WHERE occupied<capacity UNION ALL SELECT 'Available teams', COUNT(*) FROM rescue_teams WHERE availability='AVAILABLE'");
                case "profile" -> admin?query(c,"SELECT id,name,email FROM admins WHERE id=?",a.id()):
                    query(c,"SELECT id,name,email,contact FROM users WHERE id=?",a.id());
                case "reports" -> {
                    var result=admin?query(c,"SELECT id,user_id,disaster_type,location,description,severity,status,created_at FROM disaster_reports ORDER BY id DESC"):
                        query(c,"SELECT id,disaster_type,location,description,severity,status,created_at FROM disaster_reports WHERE user_id=? ORDER BY id DESC",a.id());
                    synchronized(reportCache) { reportCache.clear(); reportCache.addAll(result); }
                    yield result;
                }
                case "alerts" -> query(c,admin?"SELECT id,report_id,location,severity,instructions,active,created_at FROM emergency_alerts ORDER BY id DESC":
                    "SELECT id,report_id,location,severity,instructions,created_at FROM emergency_alerts WHERE active=TRUE ORDER BY id DESC");
                case "shelters" -> query(c,"SELECT id,name,address,area,capacity,occupied,(capacity-occupied) AS available,contact FROM shelters ORDER BY area,name");
                case "teams" -> query(c,"SELECT id,name,specialty,contact,availability FROM rescue_teams ORDER BY id");
                case "assignments" -> admin?query(c,"SELECT x.id,x.report_id,t.name AS team,x.status,x.updated_at FROM rescue_assignments x JOIN rescue_teams t ON t.id=x.team_id ORDER BY x.id DESC"):
                    query(c,"SELECT x.id,x.report_id,t.name AS team,x.status,x.updated_at FROM rescue_assignments x JOIN rescue_teams t ON t.id=x.team_id JOIN disaster_reports r ON r.id=x.report_id WHERE r.user_id=? ORDER BY x.id DESC",a.id());
                case "assistance" -> admin?query(c,"SELECT id,user_id,location,details,status,created_at FROM assistance_requests ORDER BY id DESC"):
                    query(c,"SELECT id,location,details,status,created_at FROM assistance_requests WHERE user_id=? ORDER BY id DESC",a.id());
                case "contacts" -> {
                    var result=query(c,"SELECT id,service_name,phone,area,details FROM emergency_contacts ORDER BY service_name");
                    synchronized(contactIndex) {
                        contactIndex.clear();
                        for(var r:result) contactIndex.put(r.get("service_name")+" / "+r.get("area"),String.valueOf(r.get("phone")));
                    }
                    yield result;
                }
                case "history" -> admin?query(c,"SELECT h.id,h.report_id,h.event_text,h.created_at FROM incident_history h ORDER BY h.id DESC"):
                    query(c,"SELECT h.id,h.report_id,h.event_text,h.created_at FROM incident_history h JOIN disaster_reports r ON r.id=h.report_id WHERE r.user_id=? ORDER BY h.id DESC",a.id());
                case "users" -> query(c,"SELECT id,name,email,contact,active FROM users ORDER BY id");
                case "analytics" -> query(c,"SELECT disaster_type,severity,COUNT(*) AS incident_count FROM disaster_reports GROUP BY disaster_type,severity ORDER BY disaster_type,severity");
                default -> throw new IllegalArgumentException("Unknown page");
            };
        }
    }
    private static String v(Map<String,String> m,String key,int max) { return clean(m.get(key),key,max); }
    private static String details(Map<String,String> m) {
        String s=m.getOrDefault("details","").trim();
        if(s.length()>500) throw new IllegalArgumentException("Details must be at most 500 characters.");
        return s;
    }
    private static long id(Map<String,String> m,String key) {
        try { long n=Long.parseLong(v(m,key,20)); if(n>0)return n; }
        catch(NumberFormatException ignored) {}
        throw new IllegalArgumentException("Invalid "+key+" ID.");
    }
    private static int number(Map<String,String> m,String key) {
        try { int n=Integer.parseInt(v(m,key,10)); if(n>=0 && n<=1000000)return n; }
        catch(NumberFormatException ignored) {}
        throw new IllegalArgumentException("Invalid "+key+".");
    }
    private static String choice(Map<String,String> m,String key,String... allowed) {
        String s=v(m,key,80);
        if(!Arrays.asList(allowed).contains(s)) throw new IllegalArgumentException("Invalid "+key);
        return s;
    }
    private static Map<String,Object> one(Connection c,String sql,Object... args) throws SQLException {
        var rows=query(c,sql,args);
        if(rows.isEmpty()) throw new IllegalArgumentException("Record not found.");
        return rows.get(0);
    }
    private static void changed(int n) { if(n==0) throw new IllegalArgumentException("Record not found or state changed."); }
    private static void history(Connection c,long report,String event) throws SQLException {
        insert(c,"INSERT INTO incident_history(report_id,event_text) VALUES(?,?)",report,event);
    }
    public String execute(Account a,String action,Map<String,String> m) throws SQLException {
        Catalog.Action spec=Catalog.action(action);
        require(a,spec.admin());
        if(a.isAdmin() && Set.of("profile","report","request").contains(action))
            throw new IllegalArgumentException("This action is for residents.");
        if(action.equals("simulate")) {
            String status;
            try(Connection c=db.open()) {
                status=(String)one(c,"SELECT status FROM rescue_assignments WHERE id=?",id(m,"id")).get("status");
            }
            if(status.equals("COMPLETED")) throw new IllegalArgumentException("Assignment is already complete.");
            return execute(a,"progress",Map.of("id",m.get("id"),"status",status.equals("DISPATCHED")?"ON_SITE":"COMPLETED"));
        }
        long[] broadcastId={0};
        try(Connection c=db.open()) {
            c.setAutoCommit(false);
            try {
                String result=switch(action) {
                    case "profile" -> {
                        changed(update(c,"UPDATE users SET name=?,contact=? WHERE id=?",v(m,"name",120),v(m,"contact",120),a.id()));
                        yield "Profile updated.";
                    }
                    case "report" -> {
                        String type=choice(m,"type","FLOOD","EARTHQUAKE","CYCLONE","FIRE","LANDSLIDE");
                        String severity=choice(m,"severity","LOW","MODERATE","HIGH","CRITICAL");
                        long n=insert(c,"INSERT INTO disaster_reports(user_id,disaster_type,location,description,severity,status) VALUES(?,?,?,?,?,'PENDING')",
                            a.id(),type,v(m,"location",200),v(m,"description",2000),severity);
                        history(c,n,"Report submitted"); yield "Report #"+n+" submitted for verification.";
                    }
                    case "verify" -> {
                        long n=id(m,"id"); String status=choice(m,"status","VERIFIED","REJECTED");
                        changed(update(c,"UPDATE disaster_reports SET status=? WHERE id=? AND status='PENDING'",status,n));
                        history(c,n,"Report "+status); yield "Report updated.";
                    }
                    case "broadcast" -> {
                        long n=id(m,"id");
                        var r=one(c,"SELECT disaster_type,location,severity,status FROM disaster_reports WHERE id=? FOR UPDATE",n);
                        if(!Set.of("VERIFIED","RESPONDING").contains(r.get("status"))) throw new IllegalArgumentException("Verify the report first.");
                        String instructions=m.getOrDefault("instructions","").trim();
                        if(instructions.isEmpty()) instructions=DisasterType.valueOf((String)r.get("disaster_type")).instructions();
                        instructions=clean(instructions,"Instructions",2000);
                        long alert=insert(c,"INSERT INTO emergency_alerts(report_id,location,severity,instructions) VALUES(?,?,?,?)",
                            n,r.get("location"),r.get("severity"),instructions);
                        broadcastId[0]=alert; history(c,n,"Alert #"+alert+" broadcast"); yield "Alert #"+alert+" broadcast.";
                    }
                    case "alertUpdate" -> {
                        long n=id(m,"id"); var r=one(c,"SELECT report_id FROM emergency_alerts WHERE id=?",n);
                        boolean active=choice(m,"active","ACTIVE","CLOSED").equals("ACTIVE");
                        update(c,"UPDATE emergency_alerts SET instructions=?,active=? WHERE id=?",v(m,"instructions",2000),active,n);
                        history(c,((Number)r.get("report_id")).longValue(),"Alert #"+n+" updated"); yield "Alert updated.";
                    }
                    case "shelterAdd","shelterUpdate" -> {
                        int cap=number(m,"capacity"),occ=number(m,"occupied");
                        if(occ>cap) throw new IllegalArgumentException("Occupied exceeds capacity.");
                        Object[] vals={v(m,"name",120),v(m,"address",200),v(m,"area",120),cap,occ,v(m,"contact",60)};
                        if(action.equals("shelterAdd")) insert(c,"INSERT INTO shelters(name,address,area,capacity,occupied,contact) VALUES(?,?,?,?,?,?)",vals);
                        else changed(update(c,"UPDATE shelters SET name=?,address=?,area=?,capacity=?,occupied=?,contact=? WHERE id=?",
                            vals[0],vals[1],vals[2],vals[3],vals[4],vals[5],id(m,"id")));
                        yield "Shelter saved.";
                    }
                    case "teamAdd" -> {
                        insert(c,"INSERT INTO rescue_teams(name,specialty,contact) VALUES(?,?,?)",v(m,"name",120),v(m,"specialty",80),v(m,"contact",60));
                        yield "Team added.";
                    }
                    case "teamUpdate" -> {
                        changed(update(c,"UPDATE rescue_teams SET name=?,specialty=?,contact=? WHERE id=?",v(m,"name",120),v(m,"specialty",80),v(m,"contact",60),id(m,"id")));
                        yield "Team updated.";
                    }
                    case "assign" -> {
                        long report=id(m,"report"), team=id(m,"team");
                        var r=one(c,"SELECT status FROM disaster_reports WHERE id=? FOR UPDATE",report);
                        if(!Set.of("VERIFIED","RESPONDING").contains(r.get("status"))) throw new IllegalArgumentException("Report must be verified.");
                        changed(update(c,"UPDATE rescue_teams SET availability='BUSY' WHERE id=? AND availability='AVAILABLE'",team));
                        long n=insert(c,"INSERT INTO rescue_assignments(report_id,team_id,status) VALUES(?,?,'DISPATCHED')",report,team);
                        update(c,"UPDATE disaster_reports SET status='RESPONDING' WHERE id=?",report);
                        history(c,report,"Assignment #"+n+" dispatched"); yield "Team assigned.";
                    }
                    case "progress" -> {
                        long n=id(m,"id"); String status=choice(m,"status","DISPATCHED","ON_SITE","COMPLETED");
                        var r=one(c,"SELECT report_id,team_id,status FROM rescue_assignments WHERE id=? FOR UPDATE",n);
                        String old=(String)r.get("status");
                        if(!(old.equals("DISPATCHED") && status.equals("ON_SITE") || old.equals("ON_SITE") && status.equals("COMPLETED")))
                            throw new IllegalArgumentException("Progress must move from dispatched to on-site to completed.");
                        update(c,"UPDATE rescue_assignments SET status=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",status,n);
                        long report=((Number)r.get("report_id")).longValue();
                        if(status.equals("COMPLETED")) {
                            update(c,"UPDATE rescue_teams SET availability='AVAILABLE' WHERE id=?",r.get("team_id"));
                            if(query(c,"SELECT id FROM rescue_assignments WHERE report_id=? AND status<>'COMPLETED'",report).isEmpty())
                                update(c,"UPDATE disaster_reports SET status='RESOLVED' WHERE id=?",report);
                        }
                        history(c,report,"Assignment #"+n+" "+status); yield "Progress updated.";
                    }
                    case "request" -> {
                        long n=insert(c,"INSERT INTO assistance_requests(user_id,location,details) VALUES(?,?,?)",a.id(),v(m,"location",200),v(m,"details",1000));
                        yield "Assistance request #"+n+" submitted.";
                    }
                    case "requestUpdate" -> {
                        changed(update(c,"UPDATE assistance_requests SET status=? WHERE id=?",choice(m,"status","OPEN","IN_PROGRESS","CLOSED"),id(m,"id")));
                        yield "Request updated.";
                    }
                    case "contactAdd" -> {
                        insert(c,"INSERT INTO emergency_contacts(service_name,phone,area,details) VALUES(?,?,?,?)",v(m,"name",120),v(m,"phone",60),v(m,"area",120),details(m));
                        yield "Contact added.";
                    }
                    case "contactUpdate" -> {
                        changed(update(c,"UPDATE emergency_contacts SET service_name=?,phone=?,area=?,details=? WHERE id=?",v(m,"name",120),v(m,"phone",60),v(m,"area",120),details(m),id(m,"id")));
                        yield "Contact updated.";
                    }
                    case "userActive" -> {
                        changed(update(c,"UPDATE users SET active=? WHERE id=?",choice(m,"active","ACTIVE","DISABLED").equals("ACTIVE"),id(m,"id")));
                        yield "User access updated.";
                    }
                    default -> throw new IllegalArgumentException("Unknown action.");
                };
                c.commit();
                if(action.equals("broadcast")) synchronized(notifications) { notifications.offer(broadcastId[0]); }
                return result;
            } catch(SQLException|RuntimeException e) { c.rollback(); throw e; }
        }
    }
    public List<Map<String,Object>> nearby(Account a,String area) throws SQLException {
        require(a,false);
        try(Connection c=db.open()) {
            String term=area==null?"":area.trim();
            return query(c,"SELECT id,name,address,area,capacity,occupied,(capacity-occupied) AS available,contact FROM shelters WHERE LOWER(area) LIKE ? OR LOWER(address) LIKE ? ORDER BY area,name",
                "%"+term.toLowerCase(Locale.ROOT)+"%","%"+term.toLowerCase(Locale.ROOT)+"%");
        }
    }
    public void pollNotifications() throws SQLException {
        try(Connection c=db.open()) {
            var rows=query(c,"SELECT id FROM emergency_alerts WHERE active=TRUE ORDER BY id DESC");
            synchronized(notifications) {
                notifications.clear();
                for(var row:rows) notifications.offer(((Number)row.get("id")).longValue());
            }
        }
    }
    public int notificationCount() { synchronized(notifications) { return notifications.size(); } }
}

