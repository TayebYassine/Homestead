package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.operator.HomesteadAdminCommand;
import me.tayebyassine.homestead.commands.operator.subcommands.*;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
import me.tayebyassine.homestead.integrations.Vault;
import me.tayebyassine.homestead.util.minecraft.plugins.IntegrationUtility;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.*;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.PersistentChunkTicket;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import com.j256.ormlite.support.ConnectionSource;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.sql.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Start, reconnect and stop of the plugin, and what is refused before the import. */
class StartupTest {

    private static final UUID WORLD = new UUID(0, 3);

    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;

    private ConfigFile config;
    private MockedStatic<Messages> messages;

    private String url(String file) {
        return "jdbc:sqlite:" + folder.resolve(file);
    }

    private long regions(String file) throws Exception {
        try (Connection c = DriverManager.getConnection(url(file)); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM regions")) {
            r.next();
            return r.getLong(1);
        }
    }

    private void use(String file) {
        Mockito.when(config.getString("database.sqlite")).thenReturn(folder.resolve(file).toString());
    }

    private static void fill() {
        Homestead.REGION_CACHE.putOrUpdate(new Region(1000, "a", new UUID(0, 1), 1));
        RegionChunk chunk = new RegionChunk(1001, 1000, WORLD, 0, 0, 1, true);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
    }

    /** A stored region with a force loaded chunk, empty caches, and the state of a failed start. */
    @BeforeEach
    void stored() throws Exception {
        start();
        Fixture.imported(false);
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        fill();
        Homestead.DATABASE.exportFromCache();
        Homestead.DATABASE.closeConnection();
        assertEquals(1, regions("a.db"));
        messages.close();
        start();
        Database.clearCaches();
        Homestead.DATABASE = null;
        ProtectionMode.enableAutomatic();
        assertTrue(ProtectionMode.isEnabled());
    }

    private void start() {
        Fixture.reset();
        messages = Mockito.mockStatic(Messages.class);
        config = Resources.get(ResourceType.Config);
        Mockito.when(config.getDatabaseProvider()).thenReturn("sqlite");
        use("a.db");
        OfflinePlayer unknown = Mockito.mock(OfflinePlayer.class);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(Mockito.any(UUID.class))).thenReturn(unknown);
    }

    @AfterEach
    void tearDown() {
        messages.close();
        ProtectionMode.end();
        ProtectionMode.clearManualOverride();
        Homestead.DATABASE = null;
    }

    private void reconnect() throws Exception {
        Method method = Homestead.class.getDeclaredMethod("tryReconnectDatabase");
        method.setAccessible(true);
        method.invoke(Homestead.getInstance());
    }

    private void disable() {
        Mockito.doCallRealMethod().when(Homestead.getInstance()).onDisable();
        Homestead.getInstance().onDisable();
    }

    @Test
    void reconnectLoadsEverythingAndEndsProtectionMode() throws Exception {
        Fixture.world(WORLD);
        try (MockedStatic<PersistentChunkTicket> tickets = Mockito.mockStatic(PersistentChunkTicket.class)) {
            reconnect();
            tickets.verify(() -> PersistentChunkTicket.addPersistent(Mockito.any(), Mockito.any(World.class), Mockito.eq(0), Mockito.eq(0)));
        }
        assertNotNull(Homestead.DATABASE);
        assertTrue(Database.isImported());
        assertEquals(1, Homestead.REGION_CACHE.size());
        assertFalse(ProtectionMode.isEnabled());
        Homestead.DATABASE.exportFromCache();
        assertEquals(1, regions("a.db"));
        // It can still be turned on by itself later.
        ProtectionMode.enableAutomatic();
        assertTrue(ProtectionMode.isEnabled());
    }

    @Test
    void failedReconnectKeepsProtectionModeAndDeletesNothing() throws Exception {
        use("missing/folder/a.db");
        reconnect();
        assertNull(Homestead.DATABASE);
        assertFalse(Database.isImported());
        assertTrue(ProtectionMode.isEnabled());
        use("a.db");
        assertEquals(1, regions("a.db"));
    }

    @Test
    void laterReconnectKeepsProtectionModeAndTheChanges() throws Exception {
        reconnect();
        ProtectionMode.enable();
        Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
        reconnect();
        assertTrue(ProtectionMode.isEnabled());
        assertEquals(2, Homestead.REGION_CACHE.size());
        Homestead.DATABASE.exportFromCache();
        assertEquals(2, regions("a.db"));
    }

    private void store() throws Exception {
        Method method = Homestead.class.getDeclaredMethod("storeData");
        method.setAccessible(true);
        method.invoke(Homestead.getInstance());
    }

    private Thread thread(Executable task) {
        Thread thread = new Thread(() -> assertDoesNotThrow(task));
        thread.start();
        return thread;
    }

    /** The next connection waits for the second latch, after it has released the first one. */
    private CountDownLatch[] slowConnection() {
        CountDownLatch[] latches = {new CountDownLatch(1), new CountDownLatch(1)};
        String file = folder.resolve("a.db").toString();
        Mockito.when(config.getString("database.sqlite")).thenAnswer(call -> {
            latches[0].countDown();
            assertTrue(latches[1].await(10, TimeUnit.SECONDS));
            return file;
        }).thenReturn(file);
        return latches;
    }

    private static ConnectionSource spyConnection(Database database) throws Exception {
        java.lang.reflect.Field field = Database.class.getDeclaredField("connectionSource");
        field.setAccessible(true);
        ConnectionSource source = Mockito.spy((ConnectionSource) field.get(database));
        field.set(database, source);
        return source;
    }

    @Test
    void runsOfTheTimerNeverOverlap() throws Exception {
        CountDownLatch[] latches = slowConnection();
        Thread first = thread(this::store);
        assertTrue(latches[0].await(5, TimeUnit.SECONDS));
        Thread second = thread(this::store);
        second.join(2000);
        assertFalse(second.isAlive());
        assertTrue(first.isAlive());
        latches[1].countDown();
        first.join(5000);
        Mockito.verify(config, Mockito.times(1)).getDatabaseProvider();
        assertEquals(1, Homestead.REGION_CACHE.size());
    }

    @Test
    void aReconnectThatWaitedKeepsTheImportAndClosesTheConnectionBefore() throws Exception {
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch go = new CountDownLatch(1);
        ConnectionSource[] before = new ConnectionSource[1];
        String file = folder.resolve("a.db").toString();
        Mockito.when(config.getString("database.sqlite")).thenAnswer(call -> {
            inside.countDown();
            assertTrue(go.await(10, TimeUnit.SECONDS));
            return file;
        }).thenAnswer(call -> {
            before[0] = spyConnection(Homestead.DATABASE);
            Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
            return file;
        }).thenReturn(file);
        Thread first = thread(() -> Database.reconnect(Driver.SQLITE));
        assertTrue(inside.await(5, TimeUnit.SECONDS));
        boolean[] imported = {true};
        Thread second = thread(() -> imported[0] = Database.reconnect(Driver.SQLITE));
        second.join(500);
        go.countDown();
        first.join(5000);
        second.join(5000);
        assertFalse(imported[0]);
        assertEquals(2, Homestead.REGION_CACHE.size());
        assertNotNull(before[0]);
        Mockito.verify(before[0]).closeQuietly();
    }

    @Test
    void theImportedCachesAreNeverClearedByAConnection() throws Exception {
        reconnect();
        Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
        Database.open(Driver.SQLITE, null).closeConnection();
        assertEquals(2, Homestead.REGION_CACHE.size());
    }

    @Test
    void disableClosesTheConnectionOfAReconnectInProgress() throws Exception {
        CountDownLatch[] latches = slowConnection();
        Thread first = thread(this::store);
        assertTrue(latches[0].await(5, TimeUnit.SECONDS));
        Thread stop = thread(this::disable);
        stop.join(500);
        latches[1].countDown();
        first.join(5000);
        stop.join(5000);
        assertNotNull(Homestead.DATABASE);
        java.lang.reflect.Field closed = Database.class.getDeclaredField("closed");
        closed.setAccessible(true);
        assertTrue(closed.getBoolean(Homestead.DATABASE));
        assertEquals(1, regions("a.db"));
    }

    @Test
    void aRunThatWaitedForTheStopSaysNothing() throws Exception {
        reconnect();
        ProtectionMode.end();
        Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(true, false);
        Database.clearCaches();
        store();
        assertFalse(ProtectionMode.isEnabled());
    }

    private void sql(String file, String... statements) throws Exception {
        try (Connection c = DriverManager.getConnection(url(file)); Statement s = c.createStatement()) {
            for (String each : statements) {
                s.executeUpdate(each);
            }
        }
    }

    private void refuseWrites() throws Exception {
        sql("a.db", "CREATE TRIGGER no1 BEFORE INSERT ON regions BEGIN SELECT RAISE(ABORT, 'read only'); END",
                "CREATE TRIGGER no2 BEFORE UPDATE ON regions BEGIN SELECT RAISE(ABORT, 'read only'); END");
    }

    private void allowWrites() throws Exception {
        sql("a.db", "DROP TRIGGER no1", "DROP TRIGGER no2");
    }

    @Test
    void changesAreRefusedWhileExportsFail() throws Exception {
        reconnect();
        store();
        assertTrue(Database.acceptsChanges());

        refuseWrites();
        Homestead.REGION_CACHE.get(1000L).setName("changed");
        store();
        assertFalse(Database.acceptsChanges());
        assertTrue(Database.isImported());
        assertTrue(ProtectionMode.isEnabled());

        ConsoleCommandSender sender = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(sender.hasPermission(Mockito.anyString())).thenReturn(true);
        Counting command = new Counting();
        command.onCommand(sender, Mockito.mock(Command.class), "counting", new String[0]);
        assertEquals(0, command.runs);
        new ImportSubCmd().onExecution(sender, new String[0]);
        Mockito.verify(sender, Mockito.times(2)).sendMessage(Database.NOT_STORED_MESSAGE);
        new HomesteadAdminCommand().onCommand(sender, Mockito.mock(Command.class), "hsadmin", new String[0]);
        Mockito.verify(sender, Mockito.times(2)).sendMessage(Database.NOT_STORED_MESSAGE);
        assertThrows(IllegalStateException.class, () -> me.tayebyassine.homestead.managers.RegionManager.createRegion("b", null));
        autoClaim();

        store();
        assertFalse(Database.acceptsChanges());

        allowWrites();
        store();
        assertTrue(Database.acceptsChanges());
        assertFalse(ProtectionMode.isEnabled());
        command.onCommand(sender, Mockito.mock(Command.class), "counting", new String[0]);
        assertEquals(1, command.runs);
        assertEquals(1, regions("a.db"));
    }

    @Test
    void moneyIsNotMovedWhileExportsFail() throws Exception {
        reconnect();
        Homestead.REGION_CACHE.clear();
        Region region = Mockito.mock(Region.class);
        Homestead.REGION_CACHE.put(1L, region);
        Database.setExportFailing(true);
        me.tayebyassine.homestead.events.MemberTaxes.trigger();
        me.tayebyassine.homestead.events.RegionUpkeep.trigger();
        me.tayebyassine.homestead.events.RegionRent.trigger();
        Mockito.verifyNoInteractions(region);
    }

    @Test
    void protectionModeOfAnOperatorStaysAfterAGoodExport() throws Exception {
        reconnect();
        ProtectionMode.end();
        ProtectionMode.setEnabled(true);
        store();
        assertTrue(ProtectionMode.isEnabled());

        ProtectionMode.end();
        ProtectionMode.enable();
        new ProtectionModeSubCmd().onExecution(Mockito.mock(CommandSender.class), new String[]{"on"});
        store();
        assertTrue(ProtectionMode.isEnabled());

        ProtectionMode.setEnabled(false);
        ProtectionMode.enable();
        store();
        assertFalse(ProtectionMode.isEnabled());
    }

    @Test
    void protectionModeOfAnOperatorStaysAfterTheImport() throws Exception {
        ProtectionMode.setEnabled(true);
        reconnect();
        assertTrue(ProtectionMode.isEnabled());
    }

    @Test
    void theStateOfTheExportsEndsWithTheCaches() {
        Database.setExportFailing(true);
        Database.clearCaches();
        Fixture.imported(true);
        assertTrue(Database.acceptsChanges());
    }

    /** Stop while nothing can be stored, and return the new files, oldest first. */
    private List<String> stopWithoutDatabase(long retryMillis) throws Exception {
        java.lang.reflect.Field retry = Database.class.getDeclaredField("shutdownRetryMillis");
        retry.setAccessible(true);
        long before = retry.getLong(null);
        retry.setLong(null, retryMillis);
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        if (Database.isImported()) Homestead.REGION_CACHE.get(1000L).setName("changed");
        Thread stopping = Thread.currentThread();
        java.util.Timer limit = new java.util.Timer(true);
        limit.schedule(new java.util.TimerTask() {
            @Override
            public void run() {
                stopping.interrupt();
            }
        }, retryMillis + 20_000);
        try {
            disable();
        } finally {
            limit.cancel();
            retry.setLong(null, before);
            assertFalse(Thread.interrupted(), "the stop did not end by itself");
        }
        return newFiles();
    }

    private List<String> newFiles() {
        String[] names = folder.toFile().list((directory, name) -> name.startsWith("unsaved-") && name.endsWith(".db"));
        return java.util.Arrays.stream(names).sorted(java.util.Comparator.comparingInt(String::length).thenComparing(name -> name)).toList();
    }

    @Test
    void aConnectionThatWasClearedIsClosed() throws Exception {
        reconnect();
        ConnectionSource before = spyConnection(Homestead.DATABASE);
        Database.clearCaches();
        reconnect();
        Mockito.verify(before).closeQuietly();
        assertEquals(1, Homestead.REGION_CACHE.size());
    }

    @Test
    void aFailedExportReplacesTheConnection() throws Exception {
        reconnect();
        Database before = Homestead.DATABASE;
        refuseWrites();
        Homestead.REGION_CACHE.get(1000L).setName("changed");
        store();
        assertNotNull(Homestead.DATABASE);
        assertNotSame(before, Homestead.DATABASE);
    }

    @Test
    void aStopWithoutAConnectionSaysNothing() {
        try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            Database.shutdown();
            log.verifyNoInteractions();
        }
    }

    @Test
    void errorsDoNotEndAStop() throws Exception {
        reconnect();
        Homestead.DATABASE = Mockito.spy(Homestead.DATABASE);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(Homestead.DATABASE).exportFromCache();
        Mockito.when(config.getString("database.sqlite")).thenThrow(new NoClassDefFoundError("test"));
        assertEquals(1, stopWithoutDatabase(400).size());

        Fixture.imported(true);
        Homestead.REGION_CACHE.putOrUpdate(new Region(1000, "a", new UUID(0, 1), 1));
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(Homestead.DATABASE).exportFromCache();
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class,
                (database, context) -> Mockito.doThrow(new NoClassDefFoundError("test")).when(database).exportFromCache())) {
            Database stopped = Homestead.DATABASE;
            assertDoesNotThrow(() -> stopWithoutDatabase(0));
            assertEquals(1, made.constructed().size());
            Mockito.verify(stopped).closeConnection();
        }
        // Nor does an error while the new file is written.
        Mockito.when(Homestead.getInstance().getDataFolder()).thenThrow(new NoClassDefFoundError("test"));
        java.lang.reflect.Method storeInNewFile = Database.class.getDeclaredMethod("storeInNewFile", Database.class);
        storeInNewFile.setAccessible(true);
        assertDoesNotThrow(() -> storeInNewFile.invoke(null, (Object) null));
    }

    @Test
    void theNewFileIsClosed() throws Exception {
        reconnect();
        refuseWrites();
        String file = stopWithoutDatabase(0).getFirst();
        // SQLite removes these two when the last connection is closed.
        assertEquals(List.of(file), java.util.Arrays.stream(folder.toFile().list()).filter(name -> name.startsWith(file)).toList());
    }

    @Test
    void aStopThatCannotStoreWritesANewFile() throws Exception {
        for (int round = 1; round <= 2; round++) {
            if (round == 1) reconnect();
            else Homestead.DATABASE = Database.open(Driver.SQLITE, null);
            Homestead.REGION_CACHE.get(1000L).setBank(5);
            refuseWrites();
            List<String> lines = new java.util.ArrayList<>();
            List<String> files;
            try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
                log.when(() -> Logger.error(Mockito.any(String[].class))).thenAnswer(call -> lines.add(call.getArgument(0)));
                files = stopWithoutDatabase(0);
            }
            assertEquals(round, files.size());
            String file = files.getLast();
            assertEquals(1, lines.stream().filter(line -> line.contains(file) && line.contains(folder.resolve("a.db").toString())).count(), lines.toString());
            assertEquals(1, regions(file));
            assertTrue(Homestead.REGION_CACHE.isEmpty());
            allowWrites();
        }

        // The next start reads it.
        use(newFiles().getLast());
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        assertEquals("changed", Homestead.REGION_CACHE.get(1000L).getName());
        assertEquals(5, Homestead.REGION_CACHE.get(1000L).getBank());
        assertEquals(1, Homestead.CHUNK_CACHE.size());
    }

    @Test
    void aFileOfAnotherStopIsNeverOverwritten() throws Exception {
        reconnect();
        refuseWrites();
        java.util.concurrent.atomic.AtomicInteger names = new java.util.concurrent.atomic.AtomicInteger();
        java.time.format.DateTimeFormatter pattern = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
        for (int second = 0; second < 5; second++) {
            java.nio.file.Files.writeString(folder.resolve("unsaved-" + pattern.format(java.time.LocalDateTime.now().plusSeconds(second)) + ".db"), "old");
        }
        stopWithoutDatabase(0);
        for (String name : newFiles()) {
            if (java.nio.file.Files.size(folder.resolve(name)) == 3) names.incrementAndGet();
        }
        assertEquals(5, names.get());
        assertEquals(6, newFiles().size());
    }

    private static void set(Class<?> type, String name, long value) throws Exception {
        java.lang.reflect.Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.setLong(null, value);
    }

    private String name(String file) throws Exception {
        try (Connection c = DriverManager.getConnection(url(file)); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT name FROM regions")) {
            return r.next() ? r.getString(1) : null;
        }
    }

    @Test
    void aRefusedRowIsInTheFileOfTheStop() throws Exception {
        reconnect();
        sql("a.db", "CREATE TRIGGER no BEFORE UPDATE ON regions WHEN NEW.name = 'changed' BEGIN SELECT RAISE(ABORT, 'no'); END");
        List<String> files = stopWithoutDatabase(0);
        assertEquals(1, files.size());
        assertEquals("changed", name(files.getFirst()));
        assertEquals("a", name("a.db"));
        assertTrue(Homestead.REGION_CACHE.isEmpty());
    }

    @Test
    void theExportCommandSaysHowManyRowsWereRefused() throws Exception {
        reconnect();
        use("b.db");
        new Database(Driver.SQLITE).closeConnection();
        sql("b.db", "CREATE TRIGGER no BEFORE INSERT ON regions WHEN NEW.id > 0 BEGIN SELECT RAISE(ABORT, 'no'); END");
        Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.when(Homestead.DATABASE.getProvider()).thenReturn(Driver.MARIADB);
        Runnable task = exportCommand();
        List<String> lines = new java.util.ArrayList<>();
        try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            log.when(() -> Logger.error(Mockito.any(String[].class))).thenAnswer(call -> lines.add(call.getArgument(0)));
            task.run();
        }
        assertEquals(1, lines.stream().filter(line -> line.startsWith("2 rows were refused")).count(), lines.toString());
    }

    @Test
    void theStopDoesNotWaitForADeadConnection() throws Exception {
        reconnect();
        Homestead.DATABASE.exportFromCache();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        set(Database.class, "shutdownWaitMillis", 500);
        CountDownLatch[] latches = slowConnection();
        Thread first = thread(() -> Database.reconnect(Driver.SQLITE));
        try {
            assertTrue(latches[0].await(5, TimeUnit.SECONDS));
            Homestead.REGION_CACHE.get(1000L).setName("changed");
            long start = System.nanoTime();
            disable();
            assertTrue(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(8), "the stop waited");
            assertTrue(first.isAlive());
            assertEquals(1, newFiles().size());
            assertEquals("changed", name(newFiles().getFirst()));
            // The other thread may still be storing them.
            assertEquals(1, Homestead.REGION_CACHE.size());
        } finally {
            set(Database.class, "shutdownWaitMillis", 20_000);
            latches[1].countDown();
            first.join(5000);
        }
        // Nothing to store: no file.
        Database.clearCaches();
        assertTrue(Database.shutdown());
        assertEquals(1, newFiles().size());
    }

    @Test
    void aStuckStopBeforeTheImportWritesNoFile() throws Exception {
        reconnect();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        set(Database.class, "shutdownWaitMillis", 500);
        CountDownLatch[] latches = slowConnection();
        Thread first = thread(() -> Database.reconnect(Driver.SQLITE));
        try {
            assertTrue(latches[0].await(5, TimeUnit.SECONDS));
            Fixture.imported(false);
            assertFalse(Database.shutdown());
            assertEquals(0, newFiles().size(), "what was not read is not written");
        } finally {
            set(Database.class, "shutdownWaitMillis", 20_000);
            latches[1].countDown();
            first.join(5000);
        }
    }

    @Test
    void theStopStoresTheStoragesFirst() {
        try (MockedStatic<Database> database = Mockito.mockStatic(Database.class);
             MockedStatic<me.tayebyassine.homestead.storage.StorageManager> storages = Mockito.mockStatic(me.tayebyassine.homestead.storage.StorageManager.class)) {
            boolean[] saved = new boolean[1];
            storages.when(me.tayebyassine.homestead.storage.StorageManager::saveAll).thenAnswer(call -> saved[0] = true);
            database.when(Database::shutdown).thenAnswer(call -> saved[0]);
            disable();
            database.verify(Database::clearCaches);
        }
    }

    private List<String> look() {
        List<String> lines = new java.util.ArrayList<>();
        try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            log.when(() -> Logger.error(Mockito.any(String[].class))).thenAnswer(call -> lines.add(call.getArgument(0)));
            Database.lookForUnsavedFiles();
        }
        return lines;
    }

    @Test
    void nothingIsChangedWhileAFileOfAStopIsThere() throws Exception {
        reconnect();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        assertTrue(look().isEmpty());
        assertTrue(Database.acceptsChanges());
        java.nio.file.Path file = folder.resolve("unsaved-20260101-000000.db");
        for (String name : List.of("unsaved-20260101-000000.db-wal", "saved.db", "unsaved.db")) {
            java.nio.file.Files.writeString(folder.resolve(name), "");
        }
        assertTrue(look().isEmpty());
        java.nio.file.Files.writeString(file, "");
        java.nio.file.Path older = folder.resolve("unsaved-20251231-000000.db");
        java.nio.file.Files.writeString(older, "");
        assertTrue(older.toFile().setLastModified(file.toFile().lastModified() - 60_000));
        List<String> lines = look();
        assertTrue(lines.stream().anyMatch(line -> line.contains(file.toString())), lines.toString());
        assertTrue(lines.stream().noneMatch(line -> line.contains(older.toString())), "the newest is named");
        java.nio.file.Files.move(older, folder.resolve("older.db"));
        assertTrue(lines.stream().anyMatch(line -> line.contains("move " + folder.resolve("a.db"))), lines.toString());
        assertTrue(look().isEmpty(), "once");
        assertFalse(Database.acceptsChanges());
        assertTrue(Database.isImported());
        CommandSender sender = Mockito.mock(CommandSender.class);
        assertTrue(Database.refusesChanges(sender));
        Mockito.verify(sender).sendMessage(Database.UNSAVED_FILES_MESSAGE);
        Homestead.DATABASE.exportFromCache();

        java.nio.file.Files.move(file, folder.resolve("seen.db"));
        assertFalse(Database.acceptsChanges());
        try (MockedStatic<Resources> resources = Mockito.mockStatic(Resources.class)) {
            new me.tayebyassine.homestead.commands.operator.subcommands.ReloadSubCmd().onExecution(sender, new String[0]);
        }
        assertTrue(Database.acceptsChanges());
    }

    /** A stop that could not store the data, up to the next start on the old database. */
    private String lostStop() throws Exception {
        reconnect();
        refuseWrites();
        String file = stopWithoutDatabase(0).getFirst();
        allowWrites();
        assertEquals("a", name("a.db"));
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        return file;
    }

    @Test
    void theRecipeForSqlite() throws Exception {
        String file = lostStop();
        java.nio.file.Path path = folder.resolve(file), used = folder.resolve("a.db");
        List<String> lines = look();
        assertTrue(lines.contains("To put it back: stop the server, move " + used + " (and the files next to it that have the same name with -wal or -shm"
                + " at the end) to another folder, move this file there under the name " + used + " and start the server."), lines.toString());
        assertFalse(Database.acceptsChanges());

        // stop the server
        disable();
        assertEquals("a", name("a.db"));
        java.nio.file.Files.createDirectory(folder.resolve("other"));
        for (String end : List.of("", "-wal", "-shm")) {
            java.nio.file.Path each = folder.resolve("a.db" + end);
            if (java.nio.file.Files.exists(each)) java.nio.file.Files.move(each, folder.resolve("other/a.db" + end));
        }
        java.nio.file.Files.move(path, used);
        // start the server
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        look();
        assertTrue(Database.acceptsChanges());
        assertEquals("changed", Homestead.REGION_CACHE.get(1000L).getName());
        assertEquals(1, Homestead.CHUNK_CACHE.size());
    }

    @Test
    void theRecipeForAnotherProvider() throws Exception {
        String file = lostStop();
        // Any other provider; a.db stands for its database.
        java.lang.reflect.Method recipe = Database.class.getDeclaredMethod("recipe", Driver.class, String.class, java.io.File.class);
        recipe.setAccessible(true);
        java.io.File path = folder.resolve(file).toFile();
        for (Driver provider : List.of(Driver.MARIADB, Driver.MYSQL, Driver.POSTGRESQL)) {
            assertEquals("To put it back: set database.provider to sqlite and database.sqlite to this file, start the server, run 'hsadmin export "
                    + provider + "' in the console and wait for \"Done!\", stop the server, set database.provider and database.sqlite back,"
                    + " move this file to another folder and start the server.", recipe.invoke(null, provider, "", path));
        }
        disable();

        use(file);
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        List<String> lines = look();
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("The plugin uses this file now.")), lines.toString());
        assertFalse(Database.acceptsChanges());
        assertEquals("changed", Homestead.REGION_CACHE.get(1000L).getName());

        Homestead.DATABASE = Mockito.spy(Homestead.DATABASE);
        Mockito.when(Homestead.DATABASE.getProvider()).thenReturn(Driver.MARIADB);
        use("a.db");
        exportCommand().run();
        assertEquals("changed", name("a.db"));
        use(file);
        disable();
        java.nio.file.Files.createDirectory(folder.resolve("other"));
        java.nio.file.Files.move(path.toPath(), folder.resolve("other/" + file));

        use("a.db");
        Homestead.DATABASE = Database.open(Driver.SQLITE, null);
        look();
        assertTrue(Database.acceptsChanges());
        assertEquals("changed", Homestead.REGION_CACHE.get(1000L).getName());
        assertEquals(1, Homestead.CHUNK_CACHE.size());
    }

    private final List<Runnable> passes = List.of(me.tayebyassine.homestead.events.MemberTaxes::trigger,
            me.tayebyassine.homestead.events.RegionUpkeep::trigger, me.tayebyassine.homestead.events.RegionRent::trigger);

    /** Three regions; the first two answer whatever a pass asks first with the step. */
    private Region[] regions(Runnable step) {
        Homestead.REGION_CACHE.clear();
        Region[] regions = new Region[3];
        for (int i = 0; i < 3; i++) {
            regions[i] = Mockito.mock(Region.class, call -> {
                if (call.getMethod().getName().matches("getTaxes|getUpkeepAt|getRent")) step.run();
                return call.getMethod().getName().equals("getUpkeepAt") ? Long.MAX_VALUE
                        : call.getMethod().getName().equals("getRent") ? new me.tayebyassine.homestead.models.serialize.SeRent()
                        : Mockito.RETURNS_DEFAULTS.answer(call);
            });
            Homestead.REGION_CACHE.put((long) i, regions[i]);
        }
        return regions;
    }

    @Test
    void aPassEndsWhenNothingMayBeChangedAnyMore() throws Exception {
        reconnect();
        for (Runnable pass : passes) {
            java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger();
            regions(() -> {
                asked.incrementAndGet();
                Database.setExportFailing(true);
            });
            pass.run();
            assertEquals(1, asked.get());
            Database.setExportFailing(false);
        }

        // The sub-areas after the regions.
        Homestead.REGION_CACHE.clear();
        me.tayebyassine.homestead.models.SubArea area = Mockito.mock(me.tayebyassine.homestead.models.SubArea.class);
        me.tayebyassine.homestead.models.serialize.SeRent none = new me.tayebyassine.homestead.models.serialize.SeRent();
        Mockito.when(area.getRent()).thenReturn(none);
        Homestead.SUBAREA_CACHE.put(7L, area);
        Mockito.clearInvocations(area);
        regions(() -> Database.setExportFailing(true));
        Homestead.REGION_CACHE.remove(1L);
        Homestead.REGION_CACHE.remove(2L);
        me.tayebyassine.homestead.events.RegionRent.trigger();
        Mockito.verifyNoInteractions(area);
        Homestead.SUBAREA_CACHE.clear();
    }

    @Test
    void theStopWaitsForAPass() throws Exception {
        reconnect();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        for (Runnable pass : passes) {
            Homestead.DATABASE = Mockito.mock(Database.class);
            CountDownLatch inside = new CountDownLatch(1), go = new CountDownLatch(1);
            java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger();
            regions(() -> {
                asked.incrementAndGet();
                inside.countDown();
                assertDoesNotThrow(() -> go.await(10, TimeUnit.SECONDS));
            });
            Thread running = thread(pass::run);
            assertTrue(inside.await(5, TimeUnit.SECONDS));
            Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(false);
            Thread stop = thread(this::disable);
            stop.join(500);
            assertTrue(stop.isAlive(), "did not wait");
            Mockito.verifyNoInteractions(Homestead.DATABASE);
            go.countDown();
            stop.join(5000);
            running.join(5000);
            assertFalse(stop.isAlive());
            assertEquals(1, asked.get(), "no other region");
            Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(true);
            Fixture.imported(true);
        }
    }

    /** The real start, with a database and an economy. */
    private void enable() {
        Homestead plugin = Homestead.getInstance();
        Mockito.when(plugin.getDataFolder()).thenReturn(folder.toFile());
        RegionsFile regions = Resources.get(ResourceType.Regions);
        Mockito.when(regions.isCleanStartupEnabled()).thenReturn(true);
        Mockito.doCallRealMethod().when(plugin).onEnable();
        Vault before = Homestead.VAULT;
        Server server = Bukkit.getServer();
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(Bukkit.getServer().getMinecraftVersion()).thenReturn("1");
        try (MockedStatic<Resources> resources = Mockito.mockStatic(Resources.class, call ->
                call.getMethod().getName().equals("load") ? null : call.callRealMethod());
             MockedStatic<me.lucko.commodore.CommodoreProvider> brigadier = Mockito.mockStatic(me.lucko.commodore.CommodoreProvider.class);
             MockedConstruction<Logger> loggers = Mockito.mockConstruction(Logger.class);
             MockedStatic<IntegrationUtility> integrations = Mockito.mockStatic(IntegrationUtility.class, call -> true);
             MockedConstruction<Vault> vaults = Mockito.mockConstruction(Vault.class, Mockito.withSettings().defaultAnswer(call ->
                     call.getMethod().getReturnType() == boolean.class ? true : Mockito.RETURNS_DEEP_STUBS.answer(call)));
             MockedStatic<me.tayebyassine.homestead.storage.StorageManager> storages = Mockito.mockStatic(me.tayebyassine.homestead.storage.StorageManager.class);
             MockedStatic<me.tayebyassine.homestead.commands.CommandRegistry> commands = Mockito.mockStatic(me.tayebyassine.homestead.commands.CommandRegistry.class)) {
            plugin.onEnable();
        } finally {
            Homestead.VAULT = before;
        }
    }

    private void sqlA(String... lines) throws Exception {
        try (Connection c = DriverManager.getConnection(url("a.db")); Statement s = c.createStatement()) {
            for (String line : lines) s.executeUpdate(line);
        }
    }

    @Test
    void whatIsNotKnownNowIsKept() throws Exception {
        // Neither the name of the owner nor the world is known.
        String place = WORLD + ",1.0,64.0,1.0,0.0,0.0";
        sqlA("UPDATE regions SET location = '" + place + "', welcomeSign = '" + place + "', bank = 7",
                "INSERT INTO region_chunks SELECT 1002, 77, worldId, 5, 5, claimedAt, 0 FROM region_chunks",
                "INSERT INTO region_chunks SELECT 1003, regionId, worldId, 6, 6, claimedAt, 0 FROM region_chunks WHERE id = 1001");
        List<String> lines = new java.util.ArrayList<>();
        try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("warning")) lines.add(call.getArguments()[0].toString());
            return null;
        })) {
            enable();
        }
        assertTrue(Database.isImported());
        assertEquals(7, Homestead.REGION_CACHE.get(1000L).getBank());
        assertEquals(java.util.Set.of(1001L, 1003L), Homestead.CHUNK_CACHE.keySet(), "only the row without a region goes");
        assertEquals(1, lines.stream().filter(line -> line.startsWith("1 owners or members") && line.contains(" 5 chunks, homes or signs")).count(), lines.toString());
        Homestead.DATABASE.exportFromCache();
        try (Connection c = DriverManager.getConnection(url("a.db")); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT location, welcomeSign FROM regions")) {
            assertTrue(r.next());
            assertEquals(place, r.getString(1));
            assertEquals(place, r.getString(2));
        }
    }

    @Test
    void peopleWhoseNameIsNotKnownAreKept() throws Exception {
        reconnect();
        UUID id = new UUID(6, 6);
        Homestead.MEMBER_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.RegionMember(1, id, me.tayebyassine.homestead.models.RegionMember.LinkageType.REGION, 1000, 0, 0, 1, 1));
        Homestead.SUBAREA_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.SubArea(40, 1000, "a", new UUID(3, 3),
                new me.tayebyassine.homestead.models.serialize.SeBlock(WORLD, 0, 0, 0), new me.tayebyassine.homestead.models.serialize.SeBlock(WORLD, 5, 9, 5), 0, null, 1));
        Homestead.MEMBER_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.RegionMember(2, id, me.tayebyassine.homestead.models.RegionMember.LinkageType.SUBAREA, 40, 0, 0, 1, 1));
        Homestead.BAN_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.RegionBan(3, 1000, id, "", 1));
        Homestead.INVITE_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.RegionInvite(4, 1000, id, 1));
        Homestead.RATE_CACHE.putOrUpdate(new me.tayebyassine.homestead.models.RegionRate(5, 1000, id, 3, 1));
        List<java.util.function.IntSupplier> passes = List.of(
                me.tayebyassine.homestead.managers.RegionManager::cleanupInvalidRegions, me.tayebyassine.homestead.managers.SubAreaManager::cleanupInvalidSubAreas,
                ChunkManager::cleanupInvalidChunks, me.tayebyassine.homestead.managers.MemberManager::cleanupInvalidMembers,
                me.tayebyassine.homestead.managers.BanManager::cleanupInvalidBans, me.tayebyassine.homestead.managers.InviteManager::cleanupInvalidInvites,
                me.tayebyassine.homestead.managers.RateManager::cleanupInvalidRatings);
        List<String> warnings = new java.util.ArrayList<>();
        try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            log.when(() -> Logger.warning(Mockito.any(String[].class))).thenAnswer(call -> warnings.add(call.getArgument(0)));
            for (java.util.function.IntSupplier pass : passes) assertEquals(0, pass.getAsInt());
        }
        assertTrue(warnings.stream().anyMatch(line -> line.startsWith("3 owners or members")), warnings.toString());
        assertEquals(2, Homestead.MEMBER_CACHE.size());

        // Without its region or its owner, it goes.
        Homestead.REGION_CACHE.putOrUpdate(new Region(1000, "a", null, 1));
        Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
        Homestead.REGION_CACHE.remove(1000L);
        Homestead.REGION_CACHE.putOrUpdate(new Region(3000, "c", null, 1));
        int[] gone = passes.stream().mapToInt(java.util.function.IntSupplier::getAsInt).toArray();
        assertArrayEquals(new int[]{1, 1, 1, 2, 1, 1, 1}, gone);
        assertEquals(java.util.Set.of(2000L), Homestead.REGION_CACHE.keySet());
        assertTrue(Homestead.MEMBER_CACHE.isEmpty());
    }

    @Test
    void aFailedExportIsTriedAgainSoon() throws Exception {
        reconnect();
        Homestead plugin = Homestead.getInstance();
        Homestead.DATABASE = Mockito.spy(Homestead.DATABASE);
        Mockito.doThrow(new SQLException("gone")).when(Homestead.DATABASE).exportFromCache();
        Database failing = Homestead.DATABASE;
        ArgumentCaptor<Runnable> again = ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Integer> seconds = ArgumentCaptor.forClass(Integer.class);
        for (int i = 0; i < 3; i++) {
            Homestead.DATABASE = failing;
            if (i == 0) store();
            else again.getValue().run();
            Mockito.verify(plugin, Mockito.times(Math.min(i + 1, 2))).runAsyncTaskLater(again.capture(), seconds.capture());
            assertFalse(Database.acceptsChanges());
        }
        assertEquals(30, seconds.getValue());
        assertEquals(10, seconds.getAllValues().getFirst());

        // A good one, then the next failure starts over.
        again.getValue().run();
        assertTrue(Database.acceptsChanges());
        Mockito.verify(plugin, Mockito.times(2)).runAsyncTaskLater(Mockito.any(), Mockito.anyInt());
        Homestead.DATABASE = failing;
        store();
        Mockito.verify(plugin, Mockito.times(2)).runAsyncTaskLater(Mockito.any(), Mockito.eq(10));
    }

    @Test
    void protectionModeSaysWhatIsRefusedAndWhy() throws Exception {
        reconnect();
        CommandSender sender = Mockito.mock(CommandSender.class);
        new ProtectionModeSubCmd().onExecution(sender, new String[0]);
        Mockito.verify(sender, Mockito.never()).sendMessage(Mockito.anyString());
        Database.setExportFailing(true);
        new ProtectionModeSubCmd().onExecution(sender, new String[0]);
        Mockito.verify(sender).sendMessage(Database.NOT_STORED_MESSAGE);
        ProtectionMode.enable();
        new ProtectionModeSubCmd().onExecution(sender, new String[]{"off"});
        assertFalse(ProtectionMode.isEnabled());
        Mockito.verify(sender, Mockito.times(2)).sendMessage(Database.NOT_STORED_MESSAGE);
        Database.setExportFailing(false);
        for (String message : new String[]{Database.NOT_IMPORTED_MESSAGE, Database.NOT_STORED_MESSAGE, Database.UNSAVED_FILES_MESSAGE}) {
            assertTrue(message.contains("changed: "), message);
        }
        // Before the import it cannot be turned off, and the operator is not told that it is.
        Fixture.imported(false);
        ProtectionMode.enable();
        new ProtectionModeSubCmd().onExecution(sender, new String[]{"off"});
        assertTrue(ProtectionMode.isEnabled());
        Mockito.verify(sender).sendMessage(Database.NOT_IMPORTED_MESSAGE);
        messages.verify(() -> me.tayebyassine.homestead.util.minecraft.chat.Messages.send(sender, "commands.op_protectionmode.2"), Mockito.times(1));
    }

    @Test
    void theStartLooksForFilesBeforeItCleansUp() throws Exception {
        java.nio.file.Path file = folder.resolve("unsaved-20260101-000000.db");
        java.nio.file.Files.writeString(file, "");
        sqlA("DELETE FROM regions");
        enable();
        assertTrue(Database.isImported());
        assertFalse(Database.acceptsChanges());
        // Its region is not there.
        assertEquals(1, Homestead.CHUNK_CACHE.size());

        ArgumentCaptor<Runnable> tasks = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(Homestead.getInstance(), Mockito.atLeastOnce()).runAsyncTimerTask(tasks.capture(), Mockito.eq(60));
        java.nio.file.Files.move(file, folder.resolve("seen.db"));
        tasks.getAllValues().forEach(Runnable::run);
        assertTrue(Database.acceptsChanges());
    }

    @Test
    void noPassRunsOnceThePluginStops() {
        int[] runs = new int[1];
        Fixture.imported(true);
        me.tayebyassine.homestead.events.RegionPass.run(() -> runs[0]++);
        assertEquals(1, runs[0]);
        Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(false);
        me.tayebyassine.homestead.events.RegionPass.run(() -> runs[0]++);
        assertEquals(1, runs[0]);
    }

    @Test
    void theStopDoesNotWaitLongForAPass() throws Exception {
        reconnect();
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        CountDownLatch inside = new CountDownLatch(1), go = new CountDownLatch(1);
        regions(() -> {
            inside.countDown();
            assertDoesNotThrow(() -> go.await(10, TimeUnit.SECONDS));
        });
        Thread running = thread(passes.getFirst()::run);
        set(me.tayebyassine.homestead.events.RegionPass.class, "waitMillis", 300);
        try {
            assertTrue(inside.await(5, TimeUnit.SECONDS));
            Thread stop = thread(this::disable);
            stop.join(8000);
            assertFalse(stop.isAlive());
        } finally {
            set(me.tayebyassine.homestead.events.RegionPass.class, "waitMillis", 10_000);
            go.countDown();
            running.join(5000);
        }
    }

    @Test
    void aStopTriesAgainBeforeItWritesANewFile() throws Exception {
        reconnect();
        Homestead.DATABASE = Mockito.spy(Homestead.DATABASE);
        Mockito.doThrow(new SQLException("gone")).when(Homestead.DATABASE).exportFromCache();
        assertTrue(stopWithoutDatabase(2000).isEmpty());
        try (Connection c = DriverManager.getConnection(url("a.db")); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT name FROM regions")) {
            assertEquals("changed", r.getString(1));
        }
    }

    @Test
    void aGoodStopWritesNoFile() throws Exception {
        reconnect();
        assertTrue(stopWithoutDatabase(0).isEmpty());
    }

    @Test
    void aStopBeforeTheImportWritesNoFile() throws Exception {
        Homestead.DATABASE = new Database(Driver.SQLITE);
        assertTrue(stopWithoutDatabase(0).isEmpty());
        assertEquals(1, regions("a.db"));
    }

    @Test
    void nothingIsOpenedOnceThePluginIsDisabled() {
        Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> Database.open(Driver.SQLITE, null));
    }

    @Test
    void disableStoresTheCaches() throws Exception {
        reconnect();
        Homestead.REGION_CACHE.putOrUpdate(new Region(2000, "b", new UUID(0, 1), 1));
        disable();
        assertEquals(2, regions("a.db"));
        assertTrue(Homestead.REGION_CACHE.isEmpty());
        assertFalse(Database.isImported());
    }

    @Test
    void disableAfterAFailedStartDeletesNothing() throws Exception {
        disable();
        assertEquals(1, regions("a.db"));
    }

    @Test
    void disableWithADatabaseThatWasNeverImportedDeletesNothing() throws Exception {
        Homestead.DATABASE = new Database(Driver.SQLITE);
        Homestead.REGION_CACHE.clear();
        disable();
        assertEquals(1, regions("a.db"));
    }

    @Test
    void disableBeforeTheCachesExist() {
        Homestead.LEVEL_CACHE = null;
        assertDoesNotThrow(this::disable);
    }

    private static final class Counting extends CommandBuilder {
        int runs;

        Counting() {
            super("counting");
        }

        @Override
        public boolean onDefaultExecution(CommandSender sender, String[] args) {
            runs++;
            return true;
        }
    }

    @Test
    void commandsAreRefusedBeforeTheImport() throws Exception {
        ConsoleCommandSender sender = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(sender.hasPermission(Mockito.anyString())).thenReturn(true);
        Counting command = new Counting();
        command.onCommand(sender, Mockito.mock(Command.class), "counting", new String[0]);
        assertEquals(0, command.runs);
        Mockito.verify(sender).sendMessage(Database.NOT_IMPORTED_MESSAGE);
        reconnect();
        command.onCommand(sender, Mockito.mock(Command.class), "counting", new String[0]);
        assertEquals(1, command.runs);
    }

    @Test
    void operatorCommandsStayBeforeTheImport() {
        ConsoleCommandSender sender = Mockito.mock(ConsoleCommandSender.class);
        Mockito.when(sender.hasPermission(Mockito.anyString())).thenReturn(true);
        new HomesteadAdminCommand().onCommand(sender, Mockito.mock(Command.class), "hsadmin", new String[0]);
        Mockito.verify(sender, Mockito.never()).sendMessage(Database.NOT_IMPORTED_MESSAGE);
    }

    @Test
    void protectionModeCannotBeTurnedOffBeforeTheImport() throws Exception {
        CommandSender sender = Mockito.mock(CommandSender.class);
        new ProtectionModeSubCmd().onExecution(sender, new String[]{"off"});
        assertTrue(ProtectionMode.isEnabled());
        Mockito.verify(sender).sendMessage(Database.NOT_IMPORTED_MESSAGE);
    }

    @Test
    void dataIsNotExportedOrImportedByCommandBeforeTheImport() {
        CommandSender sender = Mockito.mock(CommandSender.class);
        assertDoesNotThrow(() -> new ExportSubCmd().onExecution(sender, new String[]{"mariadb"}));
        Mockito.verify(Homestead.getInstance(), Mockito.never()).runAsyncTask(Mockito.any());
        new ImportSubCmd().onExecution(sender, new String[]{"GriefPrevention"});
        Mockito.verify(sender).sendMessage(Database.NOT_IMPORTED_MESSAGE);
    }

    private Runnable exportCommand() {
        new ExportSubCmd().onExecution(Mockito.mock(CommandSender.class), new String[]{"sqlite"});
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(Homestead.getInstance()).runAsyncTask(task.capture());
        return task.getValue();
    }

    @Test
    void exportCommandWorksOffTheMainThreadAndClosesTheConnection() throws Exception {
        reconnect();
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.when(Homestead.DATABASE.getProvider()).thenReturn(Driver.MARIADB);
        use("b.db");
        Runnable task = exportCommand();
        assertFalse(java.nio.file.Files.exists(folder.resolve("b.db")));
        task.run();
        assertEquals(1, regions("b.db"));
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class)) {
            task.run();
            org.mockito.InOrder order = Mockito.inOrder(made.constructed().getFirst());
            order.verify(made.constructed().getFirst()).replaceContents();
            order.verify(made.constructed().getFirst()).closeConnection();
        }
    }

    @Test
    void exportCommandClosesTheConnectionOfAFailedExport() throws Exception {
        reconnect();
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.when(Homestead.DATABASE.getProvider()).thenReturn(Driver.MARIADB);
        Runnable task = exportCommand();
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class,
                (database, context) -> Mockito.doThrow(new SQLException("full")).when(database).replaceContents())) {
            try (MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
                assertDoesNotThrow(task::run);
                log.verify(() -> Logger.error("The data could not be exported."));
            }
            Mockito.verify(made.constructed().getFirst()).replaceContents();
            Mockito.verify(made.constructed().getFirst()).closeConnection();
        }
        // A driver that cannot be loaded is an error, not an exception.
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class,
                (database, context) -> Mockito.doThrow(new NoClassDefFoundError("driver")).when(database).replaceContents());
             MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            assertDoesNotThrow(task::run);
            log.verify(() -> Logger.error("The data could not be exported."));
        }
    }

    @Test
    void nothingFailsWithoutAConnection() throws Exception {
        Homestead.DATABASE = null;
        Object[][] rows = assertDoesNotThrow(me.tayebyassine.homestead.commands.operator.subcommands.DataStats::infoRows);
        assertEquals("none", rows[4][1]);
        assertEquals("not connected", rows[5][1]);

        List<java.util.concurrent.Callable<?>> charts = new java.util.ArrayList<>();
        try (MockedConstruction<me.tayebyassine.homestead.integrations.bstats.Metrics> metrics = Mockito.mockConstruction(me.tayebyassine.homestead.integrations.bstats.Metrics.class);
             MockedConstruction<me.tayebyassine.homestead.integrations.bstats.Metrics.AdvancedPie> pies = Mockito.mockConstruction(
                     me.tayebyassine.homestead.integrations.bstats.Metrics.AdvancedPie.class, (pie, context) -> {
                         if (context.arguments().getFirst().equals("database_provider")) charts.add((java.util.concurrent.Callable<?>) context.arguments().get(1));
                     })) {
            new me.tayebyassine.homestead.integrations.bStats(Homestead.getInstance());
        }
        assertEquals(1, charts.size());
        assertEquals(java.util.Map.of(), charts.getFirst().call());
        Homestead.DATABASE = Mockito.mock(Database.class);
        Mockito.when(Homestead.DATABASE.getProvider()).thenReturn(Driver.SQLITE);
        assertEquals(java.util.Map.of("SQLite", 1), charts.getFirst().call());

        Homestead.DATABASE = null;
        Fixture.imported(true);
        assertNotNull(exportCommand());
    }

    @Test
    void autoClaimWaitsForTheImport() throws Exception {
        autoClaim();
    }

    private void autoClaim() throws Exception {
        World world = Fixture.world(WORLD);
        Chunk chunk = Mockito.mock(Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Player player = Mockito.mock(Player.class, Mockito.RETURNS_DEEP_STUBS);
        UUID id = new UUID(1, 1);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        Mockito.when(player.getLocation()).thenReturn(location);
        AutoClaimSession.newSession(player);
        PlayerMoveEvent event = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        try (MockedStatic<ChunkManager> chunks = Mockito.mockStatic(ChunkManager.class);
             MockedStatic<Limits> ignored = Mockito.mockStatic(Limits.class)) {
            new PlayerAutoClaimListener().onPlayerMove(event);
            chunks.verifyNoInteractions();
        }
        AutoClaimSession.removeSession(player);
    }
}
