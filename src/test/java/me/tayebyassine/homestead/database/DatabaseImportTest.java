package me.tayebyassine.homestead.database;

import me.tayebyassine.homestead.Fixture;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import me.tayebyassine.homestead.utility.chunk.ProtectionMode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.sql.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseImportTest {

    private static final UUID OWNER = new UUID(0, 1);
    private static final UUID MEMBER = new UUID(0, 2);
    private static final UUID WORLD = new UUID(0, 3);
    private static final String[] TABLES = {"lands", "land_members", "land_chunks", "audit_logs", "wars", "war_lands", "levels", "land_groups", "mails", "land_areas"};

    @TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.NEVER)
    Path folder;

    private Database database() throws Exception {
        return new Database(Driver.SQLITE, "jdbc:sqlite:" + folder.resolve("test.db"), null, null, "");
    }

    private long count(String table) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("test.db"));
             Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            r.next();
            return r.getLong(1);
        }
    }

    private void sql(String... statements) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("test.db"));
             Statement s = c.createStatement()) {
            for (String each : statements) {
                s.executeUpdate(each);
            }
        }
    }

    private String text(String query) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("test.db"));
             Statement s = c.createStatement(); ResultSet r = s.executeQuery(query)) {
            return r.next() ? r.getString(1) : null;
        }
    }

    private static void fill(long landId) {
        Homestead.LAND_CACHE.putOrUpdate(new Land(landId, "land" + landId, OWNER, 1L));
        Homestead.GROUP_CACHE.putOrUpdate(new Group(landId + 6, landId, "group", 0, 0, 0, 1));
        Homestead.MEMBER_CACHE.putOrUpdate(new Member(landId + 1, MEMBER, Member.LinkageType.LAND, landId, landId + 6, 0, 1));
        final Chunk chunk = new Chunk(landId + 2, landId, WORLD, (int) landId, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(chunk);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(chunk);
        Homestead.AUDIT_LOG_CACHE.putOrUpdate(new AuditLog(landId + 3, landId, "author", "message", 1, false));
        Homestead.WAR_CACHE.putOrUpdate(new War(landId + 4, "war", "war", "", List.of(landId, landId + 100),
                0, 1, War.WagerType.MONEY, 0, 0, 0, 0));
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(landId + 5, landId, 0, 0, 0, 1));
        Homestead.MAILS_CACHE.putOrUpdate(new Mail(landId + 7, landId, "author", "message", 1, false));
        Homestead.AREA_CACHE.putOrUpdate(new Area(landId + 8, landId, WORLD, 0, 0, 10, 10, 1));
    }

    private void assertRows(long expected) throws Exception {
        for (String table : TABLES) {
            assertEquals(table.equals("war_lands") ? 2 * expected : expected, count(table), table);
        }
    }

    /** A database file with two lands and one row per land in every table, and empty caches. */
    @BeforeEach
    void stored() throws Exception {
        Fixture.reset();
        final OfflinePlayer unknown = Mockito.mock(OfflinePlayer.class);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(Mockito.any(UUID.class))).thenReturn(unknown);
        Fixture.imported(false);
        final Database database = Database.open(this::database, null);
        fill(1000);
        fill(2000);
        database.exportFromCache();
        database.closeConnection();
        assertRows(2);
        Fixture.reset();
        Database.clearCaches();
    }

    @Test
    void aRentThatCannotBeReadKeepsItsText() throws Exception {
        Fixture.world(WORLD);
        for (String text : new String[]{"no rent", "null,1,2", new UUID(5, 5) + ",1,2,3,4.0,5.0,null", "null,1,2,3,4.0,5.0,notice"}) {
            Database.clearCaches();
            sql("UPDATE lands SET rent = '" + text + "' WHERE id = 1000", "DELETE FROM subset_areas",
                    "INSERT INTO subset_areas (id, landId, name, worldId, point1, point2, playerFlags, rent, createdAt) VALUES (7, 1000, 'a', '"
                            + WORLD + "', '" + new SeBlock(WORLD, 1, 2, 3).serialize() + "', '" + new SeBlock(WORLD, 1, 2, 3).serialize() + "', 0, '" + text + "', 1)");
            final Database database = Database.open(this::database, null);
            // Something else of the rows changes.
            Homestead.LAND_CACHE.get(1000L).setBank(Homestead.LAND_CACHE.get(1000L).getBank() + 1);
            Homestead.SUBSET_AREA_CACHE.get(7L).setPlayerFlags(9);
            database.exportFromCache();
            assertEquals("9", text("SELECT playerFlags FROM subset_areas"));
            assertEquals(text, text("SELECT rent FROM lands WHERE id = 1000"));
            assertEquals(text, text("SELECT rent FROM subset_areas"));
            database.replaceContents();
            assertEquals(text, text("SELECT rent FROM lands WHERE id = 1000"));

            // Once it is changed, the old text is gone for good.
            final String before = Homestead.LAND_CACHE.get(1000L).getRent().serialize();
            final SeRent rent = new SeRent((UUID) null, 1, 2, 3, 4, 77);
            Homestead.LAND_CACHE.get(1000L).setRent(rent);
            Homestead.SUBSET_AREA_CACHE.get(7L).setRent(rent);
            database.exportFromCache();
            assertEquals(rent.serialize(), text("SELECT rent FROM lands WHERE id = 1000"));
            assertEquals(rent.serialize(), text("SELECT rent FROM subset_areas"));
            if (before.equals(new SeRent().serialize())) {
                Homestead.LAND_CACHE.get(1000L).setRent(null);
                Homestead.SUBSET_AREA_CACHE.get(7L).setRent(null);
                database.exportFromCache();
                assertEquals(before, text("SELECT rent FROM lands WHERE id = 1000"));
                assertEquals(before, text("SELECT rent FROM subset_areas"));
            }
            database.closeConnection();
        }
    }

    @Test
    void theTextsOfRentsEndWithTheCaches() throws Exception {
        Fixture.world(WORLD);
        final String block = new SeBlock(WORLD, 1, 2, 3).serialize();
        sql("UPDATE lands SET rent = 'no rent' WHERE id = 1000", "DELETE FROM subset_areas",
                "INSERT INTO subset_areas (id, landId, name, worldId, point1, point2, playerFlags, rent, createdAt) VALUES (1000, 1000, 'a', '"
                        + WORLD + "', '" + block + "', '" + block + "', 0, 'another text', 1)");
        final Database database = Database.open(this::database, null);
        // A land and a subset-area with the same id.
        Homestead.LAND_CACHE.get(1000L).setBank(4);
        Homestead.SUBSET_AREA_CACHE.get(1000L).setPlayerFlags(9);
        database.exportFromCache();
        assertEquals("no rent", text("SELECT rent FROM lands WHERE id = 1000"));
        assertEquals("another text", text("SELECT rent FROM subset_areas"));

        Database.clearCaches();
        Fixture.imported(true);
        fill(1000);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(1000, 1000, "a", WORLD, new SeBlock(WORLD, 1, 2, 3), new SeBlock(WORLD, 1, 2, 3), 0, new SeRent(), 1));
        database.exportFromCache();
        assertEquals(new SeRent().serialize(), text("SELECT rent FROM lands WHERE id = 1000"));
        assertEquals(new SeRent().serialize(), text("SELECT rent FROM subset_areas WHERE id = 1000"));
    }

    @Test
    void aRowWithoutARentIsImported() throws Exception {
        for (String none : new String[]{"NULL", "''", "' '"}) {
            Database.clearCaches();
            sql("UPDATE lands SET rent = " + none);
            final Database database = Database.open(this::database, null);
            assertEquals(new SeRent().serialize(), Homestead.LAND_CACHE.get(1000L).getRent().serialize());
            Homestead.LAND_CACHE.get(1000L).setBank(Homestead.LAND_CACHE.get(1000L).getBank() + 1);
            database.exportFromCache();
            assertEquals(new SeRent().serialize(), text("SELECT rent FROM lands WHERE id = 1000"));
            database.closeConnection();
        }
    }

    @Test
    void anErrorClosesTheNewConnection() throws Exception {
        final Database broken = Mockito.mock(Database.class);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(broken).importToCache();
        final com.j256.ormlite.support.ConnectionSource source = Mockito.mock(com.j256.ormlite.support.ConnectionSource.class);
        final java.lang.reflect.Field field = Database.class.getDeclaredField("connectionSource");
        field.setAccessible(true);
        field.set(broken, source);
        assertThrows(NoClassDefFoundError.class, () -> Database.open(() -> broken, null));
        Mockito.verify(source).closeQuietly();
        assertFalse(Database.isImported());
    }

    @Test
    void anErrorInTheConstructorClosesTheConnection() {
        for (Throwable error : new Throwable[]{new NoClassDefFoundError("test"), new SQLException("test")}) {
            try (MockedConstruction<DataSourceConnectionSource> sources = Mockito.mockConstruction(DataSourceConnectionSource.class);
                 MockedStatic<DaoManager> daos = Mockito.mockStatic(DaoManager.class, call -> {
                     throw error;
                 })) {
                assertThrows(error.getClass(), this::database);
                Mockito.verify(sources.constructed().getFirst()).closeQuietly();
            }
        }
    }

    @Test
    void anErrorWhileTheTablesAreMadeClosesTheConnection() {
        try (MockedConstruction<DataSourceConnectionSource> sources = Mockito.mockConstruction(DataSourceConnectionSource.class,
                (source, context) -> {
                    Mockito.when(source.getDatabaseType()).thenReturn(new com.j256.ormlite.jdbc.db.SqliteDatabaseType());
                    Mockito.when(source.getReadWriteConnection(Mockito.any())).thenThrow(new NoClassDefFoundError("test"));
                    Mockito.when(source.getReadOnlyConnection(Mockito.any())).thenThrow(new NoClassDefFoundError("test"));
                })) {
            assertThrows(NoClassDefFoundError.class, this::database);
            Mockito.verify(sources.constructed().getFirst()).closeQuietly();
        }
    }

    @Test
    void importsEverything() throws Exception {
        Database.open(this::database, null).exportFromCache();
        assertEquals(2, Homestead.LAND_CACHE.size());
        assertEquals(2, Homestead.WAR_CACHE.get(1004L).getLandIds().size());
        assertTrue(Database.isImported());
        assertRows(2);
    }

    @Test
    void exportWithoutImportIsRefused() throws Exception {
        final Database database = database();
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void reconnectAfterFailedImportLoadsBeforeExporting() throws Exception {
        assertThrows(SQLException.class, () -> Database.open(() -> {
            throw new SQLException("unreachable");
        }, null));
        assertFalse(Database.isImported());

        final Database database = Database.open(this::database, null);
        assertEquals(2, Homestead.LAND_CACHE.size());
        database.exportFromCache();
        assertRows(2);
    }

    @Test
    void halfImportLeavesNothingAndExportsNothing() throws Exception {
        sql("UPDATE land_chunks SET worldId = 'broken' WHERE id = 1002");
        final Database database = database();
        assertThrows(Exception.class, database::importToCache);
        assertFalse(Database.isImported());
        assertTrue(Homestead.LAND_CACHE.isEmpty());
        assertTrue(Homestead.MEMBER_CACHE.isEmpty());
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void failedImportAfterASuccessfulOneExportsNothing() throws Exception {
        final Database database = Database.open(this::database, null);
        sql("UPDATE land_chunks SET worldId = 'broken' WHERE id = 1002");
        assertThrows(Exception.class, database::importToCache);
        assertTrue(Homestead.LAND_CACHE.isEmpty());
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void exportAfterDisableIsRefused() throws Exception {
        final Database database = Database.open(this::database, null);
        Database.clearCaches();
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void rowsThisRunNeverLoadedAreKept() throws Exception {
        final Database database = Database.open(this::database, null);
        sql("INSERT INTO lands (id, name, displayName, description, ownerId, location, playerFlags, worldFlags, taxes, bank, mapColor, mapIcon, rent, weather, time, welcomeSign, upkeepAt, createdAt, type) SELECT 9, name, displayName, description, ownerId, location, playerFlags, worldFlags, taxes, bank, mapColor, mapIcon, rent, weather, time, welcomeSign, upkeepAt, createdAt, type FROM lands WHERE id = 1000",
                "INSERT INTO war_lands VALUES (9, 9)");
        database.exportFromCache();
        assertEquals(3, count("lands"));
        assertEquals(5, count("war_lands"));
    }

    @Test
    void emptyCachesOfAnInstanceThatLoadedNothingDeleteNothing() throws Exception {
        final Database first = Database.open(this::database, null);
        final Database second = database();
        Homestead.LAND_CACHE.clear();
        second.exportFromCache();
        assertEquals(2, count("lands"));
        first.closeConnection();
    }

    @Test
    void removedRowsAreDeleted() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.remove(1000L);
        Homestead.CHUNK_CACHE.remove(1002L);
        Homestead.WAR_CACHE.remove(1004L);
        database.exportFromCache();
        assertEquals(1, count("lands"));
        assertEquals(1, count("land_chunks"));
        assertEquals(1, count("wars"));
        assertEquals(2, count("war_lands"));
        assertEquals(2, count("land_members"));
    }

    @Test
    void rowsCreatedInThisRunAreDeletedWhenRemoved() throws Exception {
        final Database database = Database.open(this::database, null);
        fill(3000);
        database.exportFromCache();
        assertRows(3);
        Homestead.LAND_CACHE.remove(3000L);
        database.exportFromCache();
        assertEquals(2, count("lands"));
    }

    @Test
    void failureWhileTheCachesAreFilledLeavesNothing() throws Exception {
        Homestead.LEVEL_CACHE = Mockito.spy(Homestead.LEVEL_CACHE);
        Mockito.doThrow(new IllegalStateException("test")).when(Homestead.LEVEL_CACHE).putAll(Mockito.anyList());
        final Database database = database();
        assertThrows(IllegalStateException.class, database::importToCache);
        assertTrue(Homestead.LAND_CACHE.isEmpty());
        assertTrue(Homestead.MEMBER_CACHE.isEmpty());
        assertTrue(Homestead.CHUNK_CACHE.isEmpty());
        assertRows(2);
    }

    @Test
    void reconnectClosesTheOldConnection() throws Exception {
        final Database first = Database.open(this::database, null);
        final java.lang.reflect.Field field = Database.class.getDeclaredField("connectionSource");
        field.setAccessible(true);
        final com.j256.ormlite.support.ConnectionSource source = Mockito.spy((com.j256.ormlite.support.ConnectionSource) field.get(first));
        field.set(first, source);
        Database.open(this::database, first);
        Mockito.verify(source).closeQuietly();
    }

    @Test
    void reconnectKeepsChangesAndPendingDeletes() throws Exception {
        final Database first = Database.open(this::database, null);
        Homestead.LAND_CACHE.remove(1000L);
        fill(3000);
        final Database second = Database.open(this::database, first);
        assertEquals(2, Homestead.LAND_CACHE.size());
        second.exportFromCache();
        assertNull(text("SELECT name FROM lands WHERE id = 1000"));
        assertEquals("land3000", text("SELECT name FROM lands WHERE id = 3000"));
    }

    @Test
    void failedExportChangesNothing() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.remove(1000L);
        sql("CREATE TRIGGER fail BEFORE UPDATE ON levels BEGIN SELECT RAISE(ABORT, 'full'); END",
                "CREATE TRIGGER fail2 BEFORE INSERT ON levels BEGIN SELECT RAISE(ABORT, 'full'); END");
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(7L, 1000L, 0, 0, 0, 1));
        assertThrows(Exception.class, database::exportFromCache);
        assertEquals(2, count("lands"));
        sql("DROP TRIGGER fail", "DROP TRIGGER fail2");
        database.exportFromCache();
        assertEquals(1, count("lands"));
    }

    @Test
    void failedExportChangesNoWarLands() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.WAR_CACHE.remove(1004L);
        Homestead.WAR_CACHE.get(2004L).setLandIds(List.of(2000L));
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(7L, 1000L, 0, 0, 0, 1));
        sql("CREATE TRIGGER fail BEFORE INSERT ON levels BEGIN SELECT RAISE(ABORT, 'full'); END");
        assertThrows(Exception.class, database::exportFromCache);
        assertEquals(4, count("war_lands"));
        sql("DROP TRIGGER fail");
        database.exportFromCache();
        assertEquals(1, count("war_lands"));
    }

    @Test
    void warWithTheSameLandTwiceIsStored() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.WAR_CACHE.get(1004L).setLandIds(List.of(1000L, 1000L));
        database.exportFromCache();
        assertEquals(3, count("war_lands"));
    }

    @Test
    void everySnapshotIsTakenBeforeTheFirstRowIsWritten() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.get(1000L).setName("changed");
        Homestead.LEVEL_CACHE = Mockito.spy(Homestead.LEVEL_CACHE);
        Mockito.doAnswer(call -> {
            // Refused while the export has written a row.
            sql("UPDATE levels SET level = 3 WHERE id = 1");
            return call.callRealMethod();
        }).when(Homestead.LEVEL_CACHE).getAll();
        database.exportFromCache();
        Mockito.verify(Homestead.LEVEL_CACHE).getAll();
        assertEquals("changed", text("SELECT name FROM lands WHERE id = 1000"));
    }

    private void refuseWrites(String... tables) throws Exception {
        for (String table : tables) {
            for (String kind : new String[]{"INSERT", "UPDATE", "DELETE"}) {
                sql("CREATE TRIGGER refuse_" + table + kind + " BEFORE " + kind + " ON " + table + " BEGIN SELECT RAISE(ABORT, 'written'); END");
            }
        }
    }

    private void allowWrites(String... tables) throws Exception {
        for (String table : tables) {
            for (String kind : new String[]{"INSERT", "UPDATE", "DELETE"}) {
                sql("DROP TRIGGER refuse_" + table + kind);
            }
        }
    }

    @Test
    void rowsThatDidNotChangeAreNotWritten() throws Exception {
        final Database database = Database.open(this::database, null);
        refuseWrites(TABLES);
        database.exportFromCache();
        allowWrites(TABLES);

        Homestead.LAND_CACHE.get(1000L).setName("changed");
        refuseWrites("land_members", "land_chunks", "audit_logs", "wars", "war_lands", "levels", "land_groups", "mails", "land_areas");
        database.exportFromCache();
        database.exportFromCache();
        assertEquals("changed", text("SELECT name FROM lands WHERE id = 1000"));
        assertEquals("land2000", text("SELECT name FROM lands WHERE id = 2000"));
    }

    @Test
    void everyKindOfChangeIsWritten() throws Exception {
        final Database database = Database.open(this::database, null);
        for (int round = 1; round <= 2; round++) {
            Homestead.LAND_CACHE.get(1000L).setDescription(round == 1 ? "" : null);
            Homestead.GROUP_CACHE.get(1006L).setPlayerFlags(round);
            Homestead.CHUNK_CACHE.get(1002L).setForceLoaded(round == 1);
            Homestead.AUDIT_LOG_CACHE.get(1003L).setRead(round == 1);
            Homestead.WAR_CACHE.get(1004L).setPrize(round);
            Homestead.LEVEL_CACHE.get(1005L).setXp(round);
            database.exportFromCache();
            assertEquals(round == 1 ? "" : null, text("SELECT description FROM lands WHERE id = 1000"));
            assertEquals("" + round, text("SELECT playerFlags FROM land_groups WHERE id = 1006"));
            assertEquals(round == 1 ? "1" : "0", text("SELECT forceLoaded FROM land_chunks WHERE id = 1002"));
            assertEquals(round == 1 ? "1" : "0", text("SELECT \"read\" FROM audit_logs WHERE id = 1003"));
            assertEquals(round + ".0", text("SELECT prize FROM wars WHERE id = 1004"));
            assertEquals("" + round, text("SELECT experience FROM levels WHERE id = 1005"));
        }
    }

    @Test
    void newLandsOfAWarAreWritten() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.WAR_CACHE.get(1004L).addLandId(5L);
        database.exportFromCache();
        assertEquals(5, count("war_lands"));
    }

    @Test
    void changesOfAFailedExportAreWrittenLater() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.get(1000L).setName("changed");
        Homestead.LEVEL_CACHE.get(1005L).setXp(3);
        refuseWrites("levels");
        assertThrows(Exception.class, database::exportFromCache);
        allowWrites("levels");
        database.exportFromCache();
        assertEquals("changed", text("SELECT name FROM lands WHERE id = 1000"));
        assertEquals("3", text("SELECT experience FROM levels WHERE id = 1005"));
    }

    @Test
    void afterAnErrorTheNextExportWritesEverything() throws Exception {
        final Database database = Database.open(this::database, null);
        try (MockedStatic<com.j256.ormlite.misc.TransactionManager> transactions = Mockito.mockStatic(com.j256.ormlite.misc.TransactionManager.class)) {
            transactions.when(() -> com.j256.ormlite.misc.TransactionManager.callInTransaction(Mockito.any(com.j256.ormlite.support.ConnectionSource.class), Mockito.any()))
                    .thenThrow(new StackOverflowError());
            assertThrows(StackOverflowError.class, database::exportFromCache);
        }
        sql("DELETE FROM lands");
        database.exportFromCache();
        assertEquals(2, count("lands"));
    }

    @Test
    void anImportThatEndsWithAnErrorLeavesNothing() throws Exception {
        Homestead.LEVEL_CACHE = Mockito.spy(Homestead.LEVEL_CACHE);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(Homestead.LEVEL_CACHE).putAll(Mockito.anyList());
        assertThrows(NoClassDefFoundError.class, () -> Database.open(this::database, null));
        assertTrue(Homestead.LAND_CACHE.isEmpty());
        assertFalse(Database.isImported());
        assertFalse(Homestead.landReady);
    }

    @Test
    void afterAFailedExportTheNextOneWritesEverything() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LEVEL_CACHE.get(1005L).setXp(3);
        refuseWrites("levels");
        assertThrows(Exception.class, database::exportFromCache);
        allowWrites("levels");
        sql("DELETE FROM lands");
        database.exportFromCache();
        assertEquals(2, count("lands"));
    }

    @Test
    void aChangedRowThatIsGoneIsCreatedAgain() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.get(1000L).setName("changed");
        sql("DELETE FROM lands");
        database.exportFromCache();
        assertEquals("changed", text("SELECT name FROM lands WHERE id = 1000"));
    }

    @Test
    void anotherConnectionWritesEverything() throws Exception {
        final Database first = Database.open(this::database, null);
        first.exportFromCache();
        sql("DELETE FROM lands", "DELETE FROM war_lands");
        final Database second = Database.open(this::database, first);
        second.exportFromCache();
        assertRows(2);
    }

    @Test
    void manyRemovedRowsAreDeleted() throws Exception {
        for (long id = 10000; id < 11300; id++) {
            Homestead.AUDIT_LOG_CACHE.putOrUpdate(new AuditLog(id, 1000L, "author", "message", 1, false));
        }
        Fixture.imported(true);
        final Database database = database();
        database.exportFromCache();
        Homestead.AUDIT_LOG_CACHE.clear();
        database.exportFromCache();
        assertEquals(2, count("audit_logs"));
    }

    private static List<String> errors(Executable task) throws Throwable {
        final List<String> lines = new java.util.ArrayList<>();
        final java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord entry) {
                if (entry.getLevel() == java.util.logging.Level.SEVERE) lines.add(entry.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        final java.util.logging.Logger logger = java.util.logging.Logger.getLogger("Homestead");
        logger.addHandler(handler);
        try {
            task.execute();
        } finally {
            logger.removeHandler(handler);
        }
        return lines;
    }

    private void refuseText(String table, String column) throws Exception {
        for (String kind : new String[]{"INSERT", "UPDATE"}) {
            sql("CREATE TRIGGER refuse_" + table + kind + " BEFORE " + kind + " ON " + table
                    + " WHEN NEW." + column + " = 'refused' BEGIN SELECT RAISE(ABORT, 'refused'); END");
        }
    }

    @Test
    void oneRefusedRowIsLeftOutAndLoggedOnce() throws Throwable {
        final Database database = Database.open(this::database, null);
        refuseText("lands", "name");
        refuseText("wars", "name");
        Homestead.LAND_CACHE.get(1000L).setName("refused");
        Homestead.LAND_CACHE.get(2000L).setName("fine");
        Homestead.WAR_CACHE.get(1004L).setName("refused");
        Homestead.WAR_CACHE.get(1004L).setLandIds(List.of(5L));
        Homestead.WAR_CACHE.get(2004L).setLandIds(List.of(6L));
        Homestead.AUDIT_LOG_CACHE.remove(1003L);
        fill(3000);

        final int[] count = new int[1];
        final List<String> lines = errors(() -> count[0] = database.exportFromCache());
        assertEquals(2, count[0]);
        assertEquals(2, lines.size(), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("lands 1000: ") && line.endsWith("(refused)")), lines.toString());
        assertTrue(lines.stream().anyMatch(line -> line.contains("wars 1004: ") && line.endsWith("(refused)")), lines.toString());
        assertTrue(lines.stream().noneMatch(line -> line.contains("refused'")));
        assertEquals("land1000", text("SELECT name FROM lands WHERE id = 1000"));
        assertEquals("fine", text("SELECT name FROM lands WHERE id = 2000"));
        assertEquals("land3000", text("SELECT name FROM lands WHERE id = 3000"));
        assertNull(text("SELECT id FROM audit_logs WHERE id = 1003"));
        assertEquals(2 + 1 + 2, count("war_lands"));
        assertNull(text("SELECT id FROM levels WHERE id < 0"));

        assertTrue(errors(() -> count[0] = database.replaceContents()).isEmpty());
        assertEquals(2, count[0], "tried again");

        Homestead.LAND_CACHE.get(1000L).setName("better");
        Homestead.WAR_CACHE.get(1004L).setName("better");
        assertTrue(errors(() -> count[0] = database.exportFromCache()).isEmpty());
        assertEquals(0, count[0]);
        assertEquals("better", text("SELECT name FROM lands WHERE id = 1000"));
        assertEquals(1 + 1 + 2, count("war_lands"));

        Homestead.LAND_CACHE.get(1000L).setName("refused");
        assertEquals(1, errors(database::exportFromCache).size());
    }

    @Test
    void theOnlyChangedRowMayBeRefused() throws Throwable {
        final Database database = Database.open(this::database, null);
        refuseText("lands", "name");
        Homestead.LAND_CACHE.get(1000L).setName("refused");
        assertEquals(1, errors(database::exportFromCache).size());
        assertEquals(2, count("lands"));
        assertNull(text("SELECT id FROM lands WHERE id < 0"));

        // Written as soon as the database takes it, also without another change.
        sql("DROP TRIGGER refuse_landsUPDATE");
        assertTrue(errors(database::exportFromCache).isEmpty());
        assertEquals("refused", text("SELECT name FROM lands WHERE id = 1000"));
    }

    @Test
    void nothingOfARefusedRowIsWritten() throws Throwable {
        final Database database = Database.open(this::database, null);
        sql("CREATE TRIGGER refuse BEFORE INSERT ON war_lands WHEN NEW.landId = 5 BEGIN SELECT RAISE(ABORT, 'refused'); END");
        Homestead.WAR_CACHE.get(1004L).setName("changed");
        Homestead.WAR_CACHE.get(1004L).setLandIds(List.of(5L));
        Homestead.WAR_CACHE.get(2004L).setName("fine");
        final List<String> lines = errors(database::exportFromCache);
        assertEquals(1, lines.size(), lines.toString());
        assertNotEquals("changed", text("SELECT name FROM wars WHERE id = 1004"));
        assertEquals("fine", text("SELECT name FROM wars WHERE id = 2004"));
        assertEquals(4, count("war_lands"));
    }

    @Test
    void aRefusedRowIsDeletedLater() throws Throwable {
        final Database database = Database.open(this::database, null);
        refuseText("lands", "name");
        Homestead.LAND_CACHE.get(1000L).setName("refused");
        errors(database::exportFromCache);
        Homestead.LAND_CACHE.remove(1000L);
        database.exportFromCache();
        assertEquals(1, count("lands"));
    }

    @Test
    void aRefusedDeleteIsTriedAgain() throws Throwable {
        final Database database = Database.open(this::database, null);
        sql("CREATE TRIGGER keep BEFORE DELETE ON lands WHEN OLD.id = 1000 BEGIN SELECT RAISE(ABORT, 'kept'); END");
        Homestead.LAND_CACHE.remove(1000L);
        Homestead.LAND_CACHE.remove(2000L);
        final int[] count = new int[1];
        assertEquals(1, errors(() -> count[0] = database.exportFromCache()).size());
        assertEquals(1, count[0]);
        assertEquals("1000", text("SELECT id FROM lands"));
        sql("DROP TRIGGER keep");
        database.exportFromCache();
        assertEquals(0, count("lands"));
    }

    @Test
    void textsThatAreTooLongAreCut() throws Exception {
        final String text = "\uD83D\uDE00".repeat(70000);
        Homestead.LAND_CACHE.putOrUpdate(new Land(5000, text, OWNER, 1L));
        Homestead.LAND_CACHE.get(5000L).setDisplayName(text);
        Homestead.LAND_CACHE.get(5000L).setDescription(text);
        Homestead.LAND_CACHE.get(5000L).setMapIcon(text);
        Homestead.AUDIT_LOG_CACHE.putOrUpdate(new AuditLog(5000, 5000, text, "a" + text, 1, false));
        Homestead.BAN_CACHE.putOrUpdate(new Ban(5000, 5000, MEMBER, "a" + text, 1));
        Homestead.WAR_CACHE.putOrUpdate(new War(5000, text, text, text, List.of(), 0, 1, War.WagerType.MONEY, 0, 0, 0, 0));
        final SeBlock point = Mockito.mock(SeBlock.class);
        Mockito.when(point.serialize()).thenReturn("point");
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(5000, 5000, text, WORLD, point, point, 0, null, 1));
        Fixture.imported(true);
        database().exportFromCache();
        for (String column : new String[]{"name FROM lands", "displayName FROM lands", "mapIcon FROM lands", "author FROM audit_logs",
                "name FROM subset_areas", "name FROM wars", "displayName FROM wars"}) {
            assertEquals(text.substring(0, 2 * 255), text("SELECT " + column + " WHERE id = 5000"), column);
        }
        for (String column : new String[]{"description FROM lands", "description FROM wars"}) {
            assertEquals(text.substring(0, 2 * (65535 / 4)), text("SELECT " + column + " WHERE id = 5000"), column);
        }
        // These two models keep 256 chars, which splits the last character.
        assertEquals("a" + text.substring(0, 254), text("SELECT message FROM audit_logs WHERE id = 5000"));
        assertEquals("a" + text.substring(0, 254), text("SELECT reason FROM land_bans WHERE id = 5000"));
    }

    @Test
    void exportToAnotherDatabaseRemovesTheRowsThatAreNotThere() throws Exception {
        sql("CREATE TRIGGER fail BEFORE INSERT ON levels BEGIN SELECT RAISE(ABORT, 'full'); END",
                "INSERT INTO war_lands VALUES (9, 9)");
        for (var cache : List.of(Homestead.LAND_CACHE, Homestead.LEVEL_CACHE)) cache.clear();
        Fixture.imported(true);
        fill(3000);
        final Database other = database();
        assertThrows(Exception.class, other::replaceContents);
        assertEquals(2, count("lands"));
        assertEquals(5, count("war_lands"));
        sql("DROP TRIGGER fail");
        other.replaceContents();
        assertRows(1);
        assertEquals("land3000", text("SELECT name FROM lands"));
    }

    @Test
    void everyConnectionHasTimeouts() throws Exception {
        for (Driver driver : new Driver[]{Driver.MYSQL, Driver.MARIADB}) {
            assertEquals("jdbc:x://h/d?connectTimeout=10000&socketTimeout=60000", Database.withTimeouts(driver, "jdbc:x://h/d"));
            assertEquals("jdbc:x://h/d?a=b&connectTimeout=10000&socketTimeout=60000", Database.withTimeouts(driver, "jdbc:x://h/d?a=b"));
            assertEquals("jdbc:x://h/d?a=b&connectTimeout=10000&socketTimeout=60000", Database.withTimeouts(driver, "jdbc:x://h/d?a=b&"));
            assertEquals("jdbc:x://h/d?connectTimeout=10000&socketTimeout=60000", Database.withTimeouts(driver, "jdbc:x://h/d?"));
        }
        assertEquals("jdbc:x://h/d?connectTimeout=10&socketTimeout=60", Database.withTimeouts(Driver.POSTGRESQL, "jdbc:x://h/d"));
        assertEquals("jdbc:x://h/d?CONNECTTIMEOUT=1&socketTimeout=60", Database.withTimeouts(Driver.POSTGRESQL, "jdbc:x://h/d?CONNECTTIMEOUT=1"));
        assertEquals("jdbc:x://h/d?a=b&socketTimeout=1&connectTimeout=10", Database.withTimeouts(Driver.POSTGRESQL, "jdbc:x://h/d?a=b&socketTimeout=1"));
        assertEquals("jdbc:x://h/d?myconnectTimeout=1&connectTimeout=10&socketTimeout=60", Database.withTimeouts(Driver.POSTGRESQL, "jdbc:x://h/d?myconnectTimeout=1"));
        assertEquals("jdbc:sqlite:a.db", Database.withTimeouts(Driver.SQLITE, "jdbc:sqlite:a.db"));

        // The connection of the plugin has them, whatever the config says.
        final java.lang.reflect.Method url = Database.class.getDeclaredMethod("resolveJdbcUrl", Driver.class);
        url.setAccessible(true);
        for (Driver driver : Driver.values()) {
            assertEquals(driver != Driver.SQLITE, url.invoke(null, driver).toString().contains("connectTimeout="), driver.toString());
        }
    }

    @Test
    void anErrorTakesBackWhatTheExportWrote() throws Exception {
        final Database database = Database.open(this::database, null);
        Homestead.LAND_CACHE.get(1000L).setName("changed");
        fill(3000);
        final java.lang.reflect.Field field = Database.class.getDeclaredField("levelDao");
        field.setAccessible(true);
        final Object before = field.get(database);
        final com.j256.ormlite.dao.Dao<?, ?> broken = Mockito.mock(com.j256.ormlite.dao.Dao.class, call -> {
            if (call.getMethod().getName().equals("createOrUpdate")) throw new StackOverflowError("test");
            return call.getMethod().invoke(before, call.getArguments());
        });
        field.set(database, broken);
        assertThrows(SQLException.class, database::exportFromCache);
        assertRows(2);
        assertEquals("land1000", text("SELECT name FROM lands WHERE id = 1000"));
        field.set(database, before);
        database.exportFromCache();
        assertRows(3);
        assertEquals("changed", text("SELECT name FROM lands WHERE id = 1000"));
    }

    @Test
    void anotherDatabaseLosesNothing() throws Exception {
        final Database first = Database.open(this::database, null);
        Homestead.LAND_CACHE.remove(1000L);
        Homestead.AUDIT_LOG_CACHE.remove(2003L);
        // The same rows in a database that this server did not read.
        final Path other = folder.resolve("other.db");
        first.closeConnection();
        java.nio.file.Files.copy(folder.resolve("test.db"), other);
        final Database second = Database.open(() -> new Database(Driver.SQLITE, "jdbc:sqlite:" + other, null, null, ""), first);
        second.exportFromCache();
        second.closeConnection();
        java.nio.file.Files.copy(other, folder.resolve("test.db"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        assertEquals(2, count("lands"));
        assertEquals(2, count("audit_logs"));
    }

    @Test
    void anotherPrefixIsAnotherDatabase() throws Exception {
        final Database first = Database.open(this::database, null);
        final String url = "jdbc:sqlite:" + folder.resolve("test.db");
        final Database prefixed = new Database(Driver.SQLITE, url, null, null, "x_");
        prefixed.exportFromCache();
        prefixed.closeConnection();
        Homestead.LAND_CACHE.remove(1000L);
        final Database second = Database.open(() -> new Database(Driver.SQLITE, url, null, null, "x_"), first);
        second.exportFromCache();
        second.closeConnection();
        assertEquals(2, count("x_lands"), "rows that this server did not read there are kept");
    }

    @Test
    void subsetAreaThatCannotBeLoadedIsKept() throws Exception {
        sql("INSERT INTO subset_areas (id, landId, name, worldId, point1, point2, playerFlags, createdAt) VALUES (5, 1000, 'a', '"
                + WORLD + "', '" + WORLD + ",1,1,1', '" + WORLD + ",2,2,2', 0, 1)");
        final Database database = Database.open(this::database, null);
        assertTrue(Homestead.SUBSET_AREA_CACHE.isEmpty());
        database.exportFromCache();
        assertEquals(1, count("subset_areas"));
    }

    @Test
    void locationOfAMissingWorldIsKept() throws Exception {
        final String raw = WORLD + ",1.0,64.0,1.0,0.0,0.0";
        assertNull(SeLocation.deserialize(raw), "an addon still learns that the world is missing");
        assertNotNull(SeLocation.parse(raw));
        sql("UPDATE lands SET location = '" + raw + "', welcomeSign = '" + raw + "' WHERE id = 1000");
        final Database database = Database.open(this::database, null);
        assertNull(Homestead.LAND_CACHE.get(1000L).getLocation());
        database.exportFromCache();
        assertEquals(raw, text("SELECT location FROM lands WHERE id = 1000"));
        assertEquals(raw, text("SELECT welcomeSign FROM lands WHERE id = 1000"));

        final World world = Fixture.world(WORLD);
        Homestead.LAND_CACHE.get(1000L).setLocation(new Location(world, 5, 6, 7));
        database.exportFromCache();
        assertTrue(text("SELECT location FROM lands WHERE id = 1000").contains(",5.0,6.0,7.0"));

        // Known as soon as the world is there, and gone when it is taken away.
        assertEquals(raw, Homestead.LAND_CACHE.get(1000L).getWelcomeSign().serialize());
        Homestead.LAND_CACHE.get(1000L).setWelcomeSign(null);
        Homestead.LAND_CACHE.get(1000L).resetLocation();
        database.exportFromCache();
        assertNull(text("SELECT location FROM lands WHERE id = 1000"));
        assertNull(text("SELECT welcomeSign FROM lands WHERE id = 1000"));
    }

    @Test
    void aHomeOfAnUnloadedWorldThatIsGivenUpDoesNotComeBack() throws Exception {
        final String raw = WORLD + ",1.0,64.0,1.0,0.0,0.0";
        sql("UPDATE lands SET location = '" + raw + "', welcomeSign = '" + raw + "' WHERE id = 1000");
        final Database database = Database.open(this::database, null);
        assertNull(Homestead.LAND_CACHE.get(1000L).getWelcomeSign());
        Homestead.LAND_CACHE.get(1000L).setWelcomeSign(null);
        for (Chunk chunk : List.copyOf(Homestead.CHUNK_CACHE.getAll())) Homestead.CHUNK_CACHE.remove(chunk.getUniqueId());
        Homestead.LAND_INDEXED_CHUNK_CACHE.clear();
        final Chunk claim = new Chunk(9999, 1000, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(claim);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(claim);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claim);
        me.tayebyassine.homestead.managers.ChunkManager.removeRandomChunk(1000);
        database.exportFromCache();
        assertNull(text("SELECT location FROM lands WHERE id = 1000"));
        assertNull(text("SELECT welcomeSign FROM lands WHERE id = 1000"));
    }

    @Test
    void exportsWaitForAnImportOfAnotherInstance() throws Exception {
        final CountDownLatch inside = new CountDownLatch(1);
        final CountDownLatch go = new CountDownLatch(1);
        final Database first = Database.open(this::database, null);
        Database.clearCaches();
        final Thread importer = new Thread(() -> {
            try {
                Database.open(() -> {
                    inside.countDown();
                    go.await();
                    return database();
                }, null);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        importer.start();
        assertTrue(inside.await(5, TimeUnit.SECONDS));
        final Thread exporter = new Thread(() -> {
            try {
                first.exportFromCache();
            } catch (Exception ignored) {
            }
        });
        exporter.start();
        exporter.join(500);
        assertTrue(exporter.isAlive());
        go.countDown();
        importer.join(5000);
        exporter.join(5000);
        assertFalse(exporter.isAlive());
        assertRows(2);
    }

    @Test
    void protectionModeStaysOnUntilImported() throws Exception {
        ProtectionMode.enable();
        ProtectionMode.disable();
        assertTrue(ProtectionMode.isEnabled());
        Database.open(this::database, null);
        ProtectionMode.disable();
        assertFalse(ProtectionMode.isEnabled());
        ProtectionMode.clearManualOverride();
    }

    @Test
    void noLandIsCreatedBeforeTheImport() {
        final OfflinePlayer player = Mockito.mock(OfflinePlayer.class);
        Mockito.when(player.getUniqueId()).thenReturn(OWNER);
        assertThrows(IllegalStateException.class,
                () -> me.tayebyassine.homestead.managers.LandManager.createLand("name", player));
    }
}
