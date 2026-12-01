package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.operator.HomesteadAdminCommand;
import me.tayebyassine.homestead.commands.operator.subcommands.*;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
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
        Homestead.database = Database.open(Driver.SQLITE, null);
        fill();
        Homestead.database.exportFromCache();
        Homestead.database.closeConnection();
        assertEquals(1, regions("a.db"));
        messages.close();
        start();
        Database.clearCaches();
        Homestead.database = null;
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
        Homestead.database = null;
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
        assertNotNull(Homestead.database);
        assertTrue(Database.isImported());
        assertEquals(1, Homestead.REGION_CACHE.size());
        assertFalse(ProtectionMode.isEnabled());
        Homestead.database.exportFromCache();
        assertEquals(1, regions("a.db"));
        // It can still be turned on by itself later.
        ProtectionMode.enableAutomatic();
        assertTrue(ProtectionMode.isEnabled());
    }

    @Test
    void failedReconnectKeepsProtectionModeAndDeletesNothing() throws Exception {
        use("missing/folder/a.db");
        reconnect();
        assertNull(Homestead.database);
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
        Homestead.database.exportFromCache();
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
            before[0] = spyConnection(Homestead.database);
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
        assertNotNull(Homestead.database);
        java.lang.reflect.Field closed = Database.class.getDeclaredField("closed");
        closed.setAccessible(true);
        assertTrue(closed.getBoolean(Homestead.database));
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
        ConnectionSource before = spyConnection(Homestead.database);
        Database.clearCaches();
        reconnect();
        Mockito.verify(before).closeQuietly();
        assertEquals(1, Homestead.REGION_CACHE.size());
    }

    @Test
    void aFailedExportReplacesTheConnection() throws Exception {
        reconnect();
        Database before = Homestead.database;
        refuseWrites();
        Homestead.REGION_CACHE.get(1000L).setName("changed");
        store();
        assertNotNull(Homestead.database);
        assertNotSame(before, Homestead.database);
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
        Homestead.database = Mockito.spy(Homestead.database);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(Homestead.database).exportFromCache();
        Mockito.when(config.getString("database.sqlite")).thenThrow(new NoClassDefFoundError("test"));
        assertEquals(1, stopWithoutDatabase(400).size());

        Fixture.imported(true);
        Homestead.REGION_CACHE.putOrUpdate(new Region(1000, "a", new UUID(0, 1), 1));
        Homestead.database = Mockito.mock(Database.class);
        Mockito.doThrow(new NoClassDefFoundError("test")).when(Homestead.database).exportFromCache();
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class,
                (database, context) -> Mockito.doThrow(new NoClassDefFoundError("test")).when(database).exportFromCache())) {
            Database stopped = Homestead.database;
            assertDoesNotThrow(() -> stopWithoutDatabase(0));
            assertEquals(1, made.constructed().size());
            Mockito.verify(stopped).closeConnection();
        }
    }

    @Test
    void theNewFileIsClosed() throws Exception {
        reconnect();
        Homestead.database = Mockito.spy(Homestead.database);
        Mockito.doThrow(new SQLException("gone")).when(Homestead.database).exportFromCache();
        try (MockedConstruction<Database> made = Mockito.mockConstruction(Database.class)) {
            assertEquals(1, stopWithoutDatabase(0).size());
            Mockito.verify(made.constructed().getLast()).exportFromCache();
            Mockito.verify(made.constructed().getLast()).closeConnection();
        }
    }

    @Test
    void aStopThatCannotStoreWritesANewFile() throws Exception {
        for (int round = 1; round <= 2; round++) {
            if (round == 1) reconnect();
            else Homestead.database = Database.open(Driver.SQLITE, null);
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
            assertEquals(1, lines.stream().filter(line -> line.contains(file) && line.contains("hsadmin export SQLite")).count(), lines.toString());
            assertEquals(1, regions(file));
            assertTrue(Homestead.REGION_CACHE.isEmpty());
            allowWrites();
        }

        // The next start reads it.
        use(newFiles().getLast());
        Homestead.database = Database.open(Driver.SQLITE, null);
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

    @Test
    void aStopTriesAgainBeforeItWritesANewFile() throws Exception {
        reconnect();
        Homestead.database = Mockito.spy(Homestead.database);
        Mockito.doThrow(new SQLException("gone")).when(Homestead.database).exportFromCache();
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
        Homestead.database = new Database(Driver.SQLITE);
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
        Homestead.database = new Database(Driver.SQLITE);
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
        Homestead.database = Mockito.mock(Database.class);
        Mockito.when(Homestead.database.getProvider()).thenReturn(Driver.MARIADB);
        use("b.db");
        Runnable task = exportCommand();
        assertFalse(java.nio.file.Files.exists(folder.resolve("b.db")));
        task.run();
        assertEquals(1, regions("b.db"));
    }

    @Test
    void exportCommandClosesTheConnectionOfAFailedExport() throws Exception {
        reconnect();
        Homestead.database = Mockito.mock(Database.class);
        Mockito.when(Homestead.database.getProvider()).thenReturn(Driver.MARIADB);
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
    }

    @Test
    void nothingFailsWithoutAConnection() throws Exception {
        Homestead.database = null;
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
        Homestead.database = Mockito.mock(Database.class);
        Mockito.when(Homestead.database.getProvider()).thenReturn(Driver.SQLITE);
        assertEquals(java.util.Map.of("SQLite", 1), charts.getFirst().call());

        Homestead.database = null;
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
