package org.disaster;

public final class Domain {
    private Domain() {}
    public abstract static class Account {
        private final long id;
        private final String name;
        private final String email;
        protected Account(long id, String name, String email) {
            this.id = id; this.name = name; this.email = email;
        }
        public long id() { return id; }
        public String name() { return name; }
        public String email() { return email; }
        public abstract boolean isAdmin();
    }
    public static final class Resident extends Account {
        public Resident(long id, String name, String email) { super(id, name, email); }
        @Override public boolean isAdmin() { return false; }
    }
    public static final class Administrator extends Account {
        public Administrator(long id, String name, String email) { super(id, name, email); }
        @Override public boolean isAdmin() { return true; }
    }
    public enum DisasterType {
        FLOOD("Move to higher ground and avoid moving water."),
        EARTHQUAKE("Drop, cover and hold on. Stay away from damaged structures."),
        CYCLONE("Shelter in an interior room away from windows. Follow local guidance."),
        FIRE("Leave the affected area using a safe route. Do not re-enter a burning building."),
        LANDSLIDE("Move away from the slide path if safe. Follow local evacuation guidance.");
        private final String instructions;
        DisasterType(String instructions) { this.instructions = instructions; }
        public String instructions() { return instructions; }
    }
    public enum Severity { LOW, MODERATE, HIGH, CRITICAL }
}

