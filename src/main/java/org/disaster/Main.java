package org.disaster;

import javax.swing.*;
import java.util.*;
import java.util.concurrent.*;

public final class Main {
    public static void main(String[] args) throws Exception {
        Set<String> flags=new HashSet<>(Arrays.asList(args));
        boolean hosted=flags.contains("--hosted");
        if(hosted && !Database.env("DISASTER_DB_URL","").startsWith("jdbc:mysql:"))
            throw new IllegalArgumentException("Hosted mode requires DISASTER_DB_URL for MySQL.");
        if(hosted && flags.contains("--seed"))
            throw new IllegalArgumentException("Demo seeding is unavailable in hosted mode.");
        Database db=new Database();
        if(db.demo() || flags.contains("--init")) db.initialize();
        db.upgradeDirectory();
        if(flags.contains("--create-admin")) Bootstrap.createAdmin(db);
        if(!hosted && ((db.demo() && !flags.contains("--no-seed")) || flags.contains("--seed"))) Seed.demo(db);
        if(flags.contains("--init-only")) { System.out.println("Database initialization complete."); return; }
        Service service=new Service(db);
        ScheduledExecutorService poll=Executors.newSingleThreadScheduledExecutor(r->{
            Thread t=new Thread(r,"alert-poll"); t.setDaemon(true); return t;
        });
        poll.scheduleWithFixedDelay(()->{try {service.pollNotifications();} catch(Exception e) {System.err.println("Alert refresh failed: "+e.getMessage());}},0,10,TimeUnit.SECONDS);
        if(flags.contains("--web")) Web.start(service,
            Integer.parseInt(Database.env("PORT",Database.env("DISASTER_PORT","8080"))),
            hosted?"0.0.0.0":"127.0.0.1");
        else SwingUtilities.invokeLater(()->new Desktop(service).start());
    }
}

