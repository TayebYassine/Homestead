package me.tayebyassine.homestead.database;

/* Supported database types. */
public enum Driver {
    POSTGRESQL("PostgreSQL"),
    MARIADB("MariaDB"),
    MYSQL("MySQL"),
    SQLITE("SQLite"),
    ;

    private final String name;

    /* Creates a new Driver instance. */
    Driver(String name) {
        this.name = name;
    }

    /* Parses the input. */
    public static Driver parse(String provider) {
        return switch (provider.toLowerCase()) {
            case "postgresql" -> POSTGRESQL;
            case "mariadb" -> MARIADB;
            case "mysql" -> MYSQL;
            case "sqlite" -> SQLITE;
            default -> null;
        };
    }

    /* Returns a text form of this object. */
    @Override
    public String toString() {
        return this.name;
    }
}
