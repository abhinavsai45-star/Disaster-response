package org.disaster;

import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;

public final class Database {
    private final String url, user, password;
    Database(String url, String user, String password) {
        this.url=url; this.user=user; this.password=password;
    }
    public Database() {
        url = env("DISASTER_DB_URL", "jdbc:h2:mem:disaster;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        user = env("DISASTER_DB_USER", url.startsWith("jdbc:h2:") ? "sa" : "root");
        password = env("DISASTER_DB_PASSWORD", "");
    }
    public static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null ? fallback : value;
    }
    public boolean demo() { return url.startsWith("jdbc:h2:"); }
    public Connection open() throws SQLException { return DriverManager.getConnection(url, user, password); }
    public void initialize() throws Exception {
        try (InputStream in = Database.class.getResourceAsStream("/schema.sql")) {
            if (in == null) throw new IOException("Missing schema.sql");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection c = open(); Statement s = c.createStatement()) {
                for (String part : sql.split(";")) if (!part.isBlank()) s.execute(part);
            }
        }
    }
    public void upgradeDirectory() throws SQLException {
        try (Connection c=open(); Statement st=c.createStatement()) {
            boolean hasDetails=false;
            try (ResultSet r=st.executeQuery("SELECT * FROM emergency_contacts WHERE 1=0")) {
                ResultSetMetaData md=r.getMetaData();
                for(int i=1;i<=md.getColumnCount();i++)
                    if(md.getColumnName(i).equalsIgnoreCase("details")) hasDetails=true;
            }
            if(!hasDetails) st.executeUpdate("ALTER TABLE emergency_contacts ADD COLUMN details VARCHAR(500) NOT NULL DEFAULT ''");
            DirectoryDefaults.populate(c);
        }
    }
    public static List<Map<String,Object>> query(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            bind(p, args);
            try (ResultSet r = p.executeQuery()) {
                List<Map<String,Object>> rows = new ArrayList<>();
                ResultSetMetaData m = r.getMetaData();
                while (r.next()) {
                    Map<String,Object> row = new LinkedHashMap<>();
                    for (int i=1; i<=m.getColumnCount(); i++)
                        row.put(m.getColumnLabel(i).toLowerCase(Locale.ROOT), r.getObject(i));
                    rows.add(row);
                }
                return rows;
            }
        }
    }
    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            bind(p, args); return p.executeUpdate();
        }
    }
    public static long insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(p, args); p.executeUpdate();
            try (ResultSet r = p.getGeneratedKeys()) {
                if (!r.next()) throw new SQLException("No generated key");
                return r.getLong(1);
            }
        }
    }
    private static void bind(PreparedStatement p, Object[] args) throws SQLException {
        for (int i=0; i<args.length; i++) p.setObject(i+1, args[i]);
    }
}

