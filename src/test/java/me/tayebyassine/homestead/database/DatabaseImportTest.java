package me.tayebyassine.homestead.database;

import me.tayebyassine.homestead.Fixture;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    private static final String[] TABLES = {"regions", "region_members", "region_chunks", "region_logs", "wars", "war_regions", "levels"};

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

    private static void fill(long regionId) {
        Homestead.REGION_CACHE.putOrUpdate(new Region(regionId, "region" + regionId, OWNER, 1L));
        Homestead.MEMBER_CACHE.putOrUpdate(new RegionMember(regionId + 1, MEMBER, RegionMember.LinkageType.REGION, regionId, 0, 0, 0, 1));
        RegionChunk chunk = new RegionChunk(regionId + 2, regionId, WORLD, (int) regionId, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
        Homestead.REGION_INDEXED_CHUNK_CACHE.add(chunk);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(chunk);
        Homestead.LOG_CACHE.putOrUpdate(new RegionLog(regionId + 3, regionId, "author", "message", 1, false));
        Homestead.WAR_CACHE.putOrUpdate(new War(regionId + 4, "war", "war", "", List.of(regionId, regionId + 100),
                0, 1, War.WagerType.MONEY, 0, 0, 0, 0));
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(regionId + 5, regionId, 0, 0, 0, 1));
    }

    private void assertRows(long expected) throws Exception {
        for (String table : TABLES) {
            assertEquals(table.equals("war_regions") ? 2 * expected : expected, count(table), table);
        }
    }

    /** A database file with two regions and one row per region in every table, and empty caches. */
    @BeforeEach
    void stored() throws Exception {
        Fixture.reset();
        OfflinePlayer unknown = Mockito.mock(OfflinePlayer.class);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(Mockito.any(UUID.class))).thenReturn(unknown);
        Fixture.imported(false);
        Database database = Database.open(this::database, null);
        fill(1000);
        fill(2000);
        database.exportFromCache();
        database.closeConnection();
        assertRows(2);
        Fixture.reset();
        Database.clearCaches();
    }

    @Test
    void importsEverything() throws Exception {
        Database.open(this::database, null).exportFromCache();
        assertEquals(2, Homestead.REGION_CACHE.size());
        assertEquals(2, Homestead.WAR_CACHE.get(1004L).getRegionIds().size());
        assertTrue(Database.isImported());
        assertRows(2);
    }

    @Test
    void exportWithoutImportIsRefused() throws Exception {
        Database database = database();
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void reconnectAfterFailedImportLoadsBeforeExporting() throws Exception {
        assertThrows(SQLException.class, () -> Database.open(() -> {
            throw new SQLException("unreachable");
        }, null));
        assertFalse(Database.isImported());

        Database database = Database.open(this::database, null);
        assertEquals(2, Homestead.REGION_CACHE.size());
        database.exportFromCache();
        assertRows(2);
    }

    @Test
    void halfImportLeavesNothingAndExportsNothing() throws Exception {
        sql("UPDATE region_chunks SET worldId = 'broken' WHERE id = 1002");
        Database database = database();
        assertThrows(Exception.class, database::importToCache);
        assertFalse(Database.isImported());
        assertTrue(Homestead.REGION_CACHE.isEmpty());
        assertTrue(Homestead.MEMBER_CACHE.isEmpty());
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void failedImportAfterASuccessfulOneExportsNothing() throws Exception {
        Database database = Database.open(this::database, null);
        sql("UPDATE region_chunks SET worldId = 'broken' WHERE id = 1002");
        assertThrows(Exception.class, database::importToCache);
        assertTrue(Homestead.REGION_CACHE.isEmpty());
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void exportAfterDisableIsRefused() throws Exception {
        Database database = Database.open(this::database, null);
        Database.clearCaches();
        assertThrows(IllegalStateException.class, database::exportFromCache);
        assertRows(2);
    }

    @Test
    void rowsThisRunNeverLoadedAreKept() throws Exception {
        Database database = Database.open(this::database, null);
        sql("INSERT INTO regions SELECT 9, name, displayName, description, ownerId, location, playerFlags, worldFlags, taxes, bank, mapColor, mapIcon, rent, weather, time, welcomeSign, upkeepAt, createdAt FROM regions WHERE id = 1000",
                "INSERT INTO war_regions VALUES (9, 9)");
        database.exportFromCache();
        assertEquals(3, count("regions"));
        assertEquals(5, count("war_regions"));
    }

    @Test
    void emptyCachesOfAnInstanceThatLoadedNothingDeleteNothing() throws Exception {
        Database first = Database.open(this::database, null);
        Database second = database();
        Homestead.REGION_CACHE.clear();
        second.exportFromCache();
        assertEquals(2, count("regions"));
        first.closeConnection();
    }

    @Test
    void removedRowsAreDeleted() throws Exception {
        Database database = Database.open(this::database, null);
        Homestead.REGION_CACHE.remove(1000L);
        Homestead.CHUNK_CACHE.remove(1002L);
        Homestead.WAR_CACHE.remove(1004L);
        database.exportFromCache();
        assertEquals(1, count("regions"));
        assertEquals(1, count("region_chunks"));
        assertEquals(1, count("wars"));
        assertEquals(2, count("war_regions"));
        assertEquals(2, count("region_members"));
    }

    @Test
    void rowsCreatedInThisRunAreDeletedWhenRemoved() throws Exception {
        Database database = Database.open(this::database, null);
        fill(3000);
        database.exportFromCache();
        assertRows(3);
        Homestead.REGION_CACHE.remove(3000L);
        database.exportFromCache();
        assertEquals(2, count("regions"));
    }

    @Test
    void failureWhileTheCachesAreFilledLeavesNothing() throws Exception {
        Homestead.LEVEL_CACHE = Mockito.spy(Homestead.LEVEL_CACHE);
        Mockito.doThrow(new IllegalStateException("test")).when(Homestead.LEVEL_CACHE).putAll(Mockito.anyList());
        Database database = database();
        assertThrows(IllegalStateException.class, database::importToCache);
        assertTrue(Homestead.REGION_CACHE.isEmpty());
        assertTrue(Homestead.MEMBER_CACHE.isEmpty());
        assertTrue(Homestead.CHUNK_CACHE.isEmpty());
        assertRows(2);
    }

    @Test
    void reconnectClosesTheOldConnection() throws Exception {
        Database first = Database.open(this::database, null);
        java.lang.reflect.Field field = Database.class.getDeclaredField("connectionSource");
        field.setAccessible(true);
        com.j256.ormlite.support.ConnectionSource source = Mockito.spy((com.j256.ormlite.support.ConnectionSource) field.get(first));
        field.set(first, source);
        Database.open(this::database, first);
        Mockito.verify(source).closeQuietly();
    }

    @Test
    void reconnectKeepsChangesAndPendingDeletes() throws Exception {
        Database first = Database.open(this::database, null);
        Homestead.REGION_CACHE.remove(1000L);
        fill(3000);
        Database second = Database.open(this::database, first);
        assertEquals(2, Homestead.REGION_CACHE.size());
        second.exportFromCache();
        assertNull(text("SELECT name FROM regions WHERE id = 1000"));
        assertEquals("region3000", text("SELECT name FROM regions WHERE id = 3000"));
    }

    @Test
    void failedExportChangesNothing() throws Exception {
        Database database = Database.open(this::database, null);
        Homestead.REGION_CACHE.remove(1000L);
        sql("CREATE TRIGGER fail BEFORE UPDATE ON levels BEGIN SELECT RAISE(ABORT, 'full'); END",
                "CREATE TRIGGER fail2 BEFORE INSERT ON levels BEGIN SELECT RAISE(ABORT, 'full'); END");
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(7L, 1000L, 0, 0, 0, 1));
        assertThrows(Exception.class, database::exportFromCache);
        assertEquals(2, count("regions"));
        sql("DROP TRIGGER fail", "DROP TRIGGER fail2");
        database.exportFromCache();
        assertEquals(1, count("regions"));
    }

    @Test
    void failedExportChangesNoWarRegions() throws Exception {
        Database database = Database.open(this::database, null);
        Homestead.WAR_CACHE.remove(1004L);
        Homestead.WAR_CACHE.get(2004L).setRegionIds(List.of(2000L));
        Homestead.LEVEL_CACHE.putOrUpdate(new Level(7L, 1000L, 0, 0, 0, 1));
        sql("CREATE TRIGGER fail BEFORE INSERT ON levels BEGIN SELECT RAISE(ABORT, 'full'); END");
        assertThrows(Exception.class, database::exportFromCache);
        assertEquals(4, count("war_regions"));
        sql("DROP TRIGGER fail");
        database.exportFromCache();
        assertEquals(1, count("war_regions"));
    }

    @Test
    void warWithTheSameRegionTwiceIsStored() throws Exception {
        Database database = Database.open(this::database, null);
        Homestead.WAR_CACHE.get(1004L).setRegionIds(List.of(1000L, 1000L));
        database.exportFromCache();
        assertEquals(3, count("war_regions"));
    }

    @Test
    void everySnapshotIsTakenBeforeTheFirstRowIsWritten() throws Exception {
        Database database = Database.open(this::database, null);
        Homestead.REGION_CACHE.get(1000L).setName("changed");
        Homestead.LEVEL_CACHE = Mockito.spy(Homestead.LEVEL_CACHE);
        Mockito.doAnswer(call -> {
            // Refused while the export has written a row.
            sql("UPDATE levels SET level = 3 WHERE id = 1");
            return call.callRealMethod();
        }).when(Homestead.LEVEL_CACHE).getAll();
        database.exportFromCache();
        Mockito.verify(Homestead.LEVEL_CACHE).getAll();
        assertEquals("changed", text("SELECT name FROM regions WHERE id = 1000"));
    }

    @Test
    void subAreaThatCannotBeLoadedIsKept() throws Exception {
        sql("INSERT INTO subareas (id, regionId, name, worldId, point1, point2, playerFlags, createdAt) VALUES (5, 1000, 'a', '"
                + WORLD + "', '" + WORLD + ",1,1,1', '" + WORLD + ",2,2,2', 0, 1)");
        Database database = Database.open(this::database, null);
        assertTrue(Homestead.SUBAREA_CACHE.isEmpty());
        database.exportFromCache();
        assertEquals(1, count("subareas"));
    }

    @Test
    void locationOfAMissingWorldIsKept() throws Exception {
        String raw = WORLD + ",1.0,64.0,1.0,0.0,0.0";
        sql("UPDATE regions SET location = '" + raw + "', welcomeSign = '" + raw + "' WHERE id = 1000");
        Database database = Database.open(this::database, null);
        assertNull(Homestead.REGION_CACHE.get(1000L).getLocation());
        database.exportFromCache();
        assertEquals(raw, text("SELECT location FROM regions WHERE id = 1000"));
        assertEquals(raw, text("SELECT welcomeSign FROM regions WHERE id = 1000"));

        World world = Fixture.world(WORLD);
        Homestead.REGION_CACHE.get(1000L).setLocation(new Location(world, 5, 6, 7));
        database.exportFromCache();
        assertTrue(text("SELECT location FROM regions WHERE id = 1000").contains(",5.0,6.0,7.0"));
    }

    @Test
    void exportsWaitForAnImportOfAnotherInstance() throws Exception {
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch go = new CountDownLatch(1);
        Database first = Database.open(this::database, null);
        Database.clearCaches();
        Thread importer = new Thread(() -> {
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
        Thread exporter = new Thread(() -> {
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
    void noRegionIsCreatedBeforeTheImport() {
        OfflinePlayer player = Mockito.mock(OfflinePlayer.class);
        Mockito.when(player.getUniqueId()).thenReturn(OWNER);
        assertThrows(IllegalStateException.class,
                () -> me.tayebyassine.homestead.managers.RegionManager.createRegion("name", player));
    }
}
