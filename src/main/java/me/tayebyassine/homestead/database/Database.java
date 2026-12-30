package me.tayebyassine.homestead.database;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.db.DatabaseType;
import com.j256.ormlite.field.FieldType;
import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.jdbc.JdbcConnectionSource;
import com.j256.ormlite.jdbc.db.MariaDbDatabaseType;
import com.j256.ormlite.jdbc.db.MysqlDatabaseType;
import com.j256.ormlite.jdbc.db.PostgresDatabaseType;
import com.j256.ormlite.jdbc.db.SqliteDatabaseType;
import com.j256.ormlite.misc.TransactionManager;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.support.DatabaseConnection;
import com.j256.ormlite.table.DatabaseTableConfig;
import com.j256.ormlite.table.TableUtils;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.entities.*;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import org.bukkit.command.CommandSender;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.io.File;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.jetbrains.annotations.Nullable;

/* Handles database connections, tables and queries. */
public final class Database {
    public static final String NOT_IMPORTED_MESSAGE = "§c[HOMESTEAD] No land can be used or changed: the land data has not been loaded yet. Claims stay locked, loading is tried again by itself.";
    public static final String UNSAVED_FILES_MESSAGE = "§c[HOMESTEAD] Nothing can be changed: the last stop left data that has to be put back first. The console says how.";
    public static final String NOT_STORED_MESSAGE = "§c[HOMESTEAD] Nothing can be claimed, unclaimed or changed: the land data cannot be stored in the database at the moment. Claims stay protected, storing is tried again by itself.";
    private static final List<String> TABLES = List.of(
            "lands", "members", "chunks", "bans",
            "invites", "rates", "groups", "areas",
            "subset_areas", "audit_logs", "mails", "levels", "wars", "war_lands");
    // Lengths of the columns of the strings that players write. A TEXT column holds 65535 bytes.
    private static final int VARCHAR_LENGTH = 255;
    private static final int TEXT_LENGTH = 65535 / 4;

    /**
     * Guards imports, exports and reconnects across every instance.
     */
    private static final ReentrantLock LOCK = new ReentrantLock();

    // Stored rents that could not be read (completely) during the import.
    private static final Map<Long, UnresolvedRent> UNRESOLVED_RENTS = new ConcurrentHashMap<>();
    private static final Map<Long, UnresolvedRent> UNRESOLVED_AREA_RENTS = new ConcurrentHashMap<>();

    // Rows the database refused, so that each one is logged once.
    private static final Set<String> REFUSED_ROWS = ConcurrentHashMap.newKeySet();

    private static volatile boolean imported = false;
    private static volatile boolean exportFailing = false;

    // Whether a stop left a file that nobody put back yet.
    private static volatile boolean unsavedFiles = false;

    // How long a failing export is tried again when the plugin stops.
    private static final long shutdownRetryMillis = 10_000L;

    // How long a stop waits for an export, import or reconnect that is still running.
    private static final long shutdownWaitMillis = 20_000L;

    /**
     * Per table, the identifiers this instance loaded or stored. Only these may be deleted by an export.
     */
    private final Map<String, Set<Long>> knownIds = new HashMap<>();

    /**
     * Per table, the fingerprints of the rows that the last committed export or the import left in the
     * database. Rows that still have the same fingerprint are not written again. Another connection,
     * also to the same database, starts without any.
     */
    private final Map<String, Map<Long, Long>> storedRows = new HashMap<>();

    private final Driver provider;
    private final ConnectionSource connectionSource;
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String tablePrefix;

    private final DatabaseTableConfig<LandEntity> landTableConfig;
    private final DatabaseTableConfig<MemberEntity> memberTableConfig;
    private final DatabaseTableConfig<ChunkEntity> chunkTableConfig;
    private final DatabaseTableConfig<AuditLogEntity> auditLogTableConfig;
    private final DatabaseTableConfig<RateEntity> rateTableConfig;
    private final DatabaseTableConfig<InviteEntity> inviteTableConfig;
    private final DatabaseTableConfig<BanEntity> banTableConfig;
    private final DatabaseTableConfig<SubsetAreaEntity> subsetAreaTableConfig;
    private final DatabaseTableConfig<LevelEntity> levelTableConfig;
    private final DatabaseTableConfig<WarEntity> warTableConfig;
    private final DatabaseTableConfig<GroupEntity> groupTableConfig;
    private final DatabaseTableConfig<MailsEntity> mailsTableConfig;
    private final DatabaseTableConfig<AreaEntity> areaTableConfig;

    private final Dao<LandEntity, Long> landDao;
    private final Dao<MemberEntity, Long> memberDao;
    private final Dao<ChunkEntity, Long> chunkDao;
    private final Dao<AuditLogEntity, Long> auditLogDao;
    private final Dao<RateEntity, Long> rateDao;
    private final Dao<InviteEntity, Long> inviteDao;
    private final Dao<BanEntity, Long> banDao;
    private final Dao<SubsetAreaEntity, Long> subsetAreaDao;
    private final Dao<LevelEntity, Long> levelDao;
    private final Dao<WarEntity, Long> warDao;
    private final Dao<GroupEntity, Long> groupDao;
    private final Dao<MailsEntity, Long> mailsDao;
    private final Dao<AreaEntity, Long> areaDao;

    private boolean closed = false;

    /* Creates a new Database instance. */
    public Database(Driver provider) throws Exception {
        this(provider,
                resolveJdbcUrl(provider),
                provider == Driver.SQLITE ? null : resolveUsername(provider),
                provider == Driver.SQLITE ? null : resolvePassword(provider),
                provider == Driver.SQLITE ? "" : resolveTablePrefix(provider));
    }

    /* Creates a new Database instance. */
    Database(Driver provider, String jdbcUrl, String username, String password, String tablePrefix) throws Exception {
        this.provider = provider;
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        this.tablePrefix = sanitizePrefix(tablePrefix);

        this.connectionSource = createConnectionSource();
        try {
            this.landTableConfig = tableConfig(LandEntity.class, "lands");
            this.memberTableConfig = tableConfig(MemberEntity.class, "members");
            this.chunkTableConfig = tableConfig(ChunkEntity.class, "chunks");
            this.auditLogTableConfig = tableConfig(AuditLogEntity.class, "audit_logs");
            this.rateTableConfig = tableConfig(RateEntity.class, "rates");
            this.inviteTableConfig = tableConfig(InviteEntity.class, "invites");
            this.banTableConfig = tableConfig(BanEntity.class, "bans");
            this.subsetAreaTableConfig = tableConfig(SubsetAreaEntity.class, "areas");
            this.levelTableConfig = tableConfig(LevelEntity.class, "levels");
            this.warTableConfig = tableConfig(WarEntity.class, "wars");
            this.groupTableConfig = tableConfig(GroupEntity.class, "groups");
            this.mailsTableConfig = tableConfig(MailsEntity.class, "mails");
            this.areaTableConfig = tableConfig(AreaEntity.class, "areas");

            this.landDao = DaoManager.createDao(connectionSource, landTableConfig);
            this.memberDao = DaoManager.createDao(connectionSource, memberTableConfig);
            this.chunkDao = DaoManager.createDao(connectionSource, chunkTableConfig);
            this.auditLogDao = DaoManager.createDao(connectionSource, auditLogTableConfig);
            this.rateDao = DaoManager.createDao(connectionSource, rateTableConfig);
            this.inviteDao = DaoManager.createDao(connectionSource, inviteTableConfig);
            this.banDao = DaoManager.createDao(connectionSource, banTableConfig);
            this.subsetAreaDao = DaoManager.createDao(connectionSource, subsetAreaTableConfig);
            this.levelDao = DaoManager.createDao(connectionSource, levelTableConfig);
            this.warDao = DaoManager.createDao(connectionSource, warTableConfig);
            this.groupDao = DaoManager.createDao(connectionSource, groupTableConfig);
            this.mailsDao = DaoManager.createDao(connectionSource, mailsTableConfig);
            this.areaDao = DaoManager.createDao(connectionSource, areaTableConfig);

            prepareTables();
        } catch (Exception | Error e) {
            connectionSource.closeQuietly();
            throw e;
        }
    }

    /**
     * Open a database and make sure the caches hold a complete import.
     *
     * <p>If the caches already hold one, they are kept and only the connection is
     * replaced. Otherwise, all the data is imported into empty caches.</p>
     *
     * @param provider Database driver provider.
     * @param previous Instance to replace, or {@code null}.
     * @return Open database.
     * @throws Exception If the connection or the import fails.
     */
    public static Database open(Driver provider, Database previous) throws Exception {
        return open(() -> {
            // Checked under the lock: a cycle that waited for the shutdown must not start over.
            if (!Homestead.getInstance().isEnabled()) {
                throw new IllegalStateException("The plugin is disabled.");
            }
            return new Database(provider);
        }, previous);
    }

    /**
     * Replace the connection of the plugin, and import the data if that was never done.
     *
     * @param provider Database driver provider.
     * @return {@code true} if the data was imported now.
     * @throws Exception If the connection or the import fails; the current connection is kept then.
     */
    public static boolean reconnect(Driver provider) throws Exception {
        LOCK.lock();
        try {
            final boolean firstImport = !imported;

            Homestead.DATABASE = open(provider, Homestead.DATABASE);

            return firstImport;
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Store the caches a last time and close the connection of the plugin.
     *
     * @return {@code false} if another thread is still busy with the database; it is left alone then.
     */
    public static boolean shutdown() {
        final long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(shutdownWaitMillis);
        boolean free = false;

        // Under the lock, so that a reconnect in progress cannot replace the connection afterwards.
        try {
            free = LOCK.tryLock(shutdownWaitMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        if (!free) {
            Logger.error("The database does not answer, the stop does not wait any longer.");

            if (imported && Homestead.DATABASE != null) {
                storeInNewFile(Homestead.DATABASE);
            }

            return false;
        }

        try {
            if (Homestead.DATABASE == null) {
                return true;
            }

            Logger.info("Closing database connection...");

            if (imported && !storeLastTime(until)) {
                storeInNewFile(Homestead.DATABASE);
            }

            try {
                Homestead.DATABASE.closeConnection();
            } catch (Exception e) {
                Logger.error(e);
            }
        } finally {
            LOCK.unlock();
        }

        return true;
    }

    /* Stores the last time. */
    private static boolean storeLastTime(long end) {
        final long until = Math.min(end, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(shutdownRetryMillis));

        while (true) {
            try {
                // Rows that are refused are in the new file at least.
                return Homestead.DATABASE.exportFromCache() == 0;
            } catch (Exception | Error e) {
                Logger.error(e);
            }

            if (System.nanoTime() >= until) {
                return false;
            }

            try {
                Thread.sleep(Math.min(1000L, shutdownRetryMillis / 4));

                final Driver provider = Homestead.DATABASE.provider;
                Homestead.DATABASE = open(() -> new Database(provider), Homestead.DATABASE);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (Exception | Error e) {
                Logger.debug("Unable to reconnect for the last export.");
            }
        }
    }

    /**
     * Store the caches in a new SQLite file in the plugin folder, for the next start.
     *
     * @param refusing Database that refused the export.
     */
    private static void storeInNewFile(Database refusing) {
        try {
            final File folder = Homestead.getInstance().getDataFolder();
            final String name = "unsaved-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
            File file = new File(folder, name + ".db");
            for (int i = 2; !file.createNewFile(); i++) {
                file = new File(folder, name + "-" + i + ".db");
            }

            final Database database = new Database(Driver.SQLITE, "jdbc:sqlite:" + file.getAbsolutePath(), null, null, "");
            final int refused;
            try {
                // Without the lock, it may be the one that is missing.
                refused = database.store();
            } finally {
                database.connectionSource.closeQuietly();
            }

            Logger.error("The land data could not be stored in the database, everything was written to "
                    + file.getAbsolutePath() + " instead." + (refused > 0 ? " " + refused + " rows are missing in it." : "")
                    + " " + recipe(refusing.provider, refusing.jdbcUrl, file));
        } catch (Exception | Error e) {
            Logger.error("The land data could not be stored, neither in the database nor in a new file.");
            Logger.error(e);
        }
    }

    /**
     * @return How to put the data of a new file back.
     * @param provider Database driver provider.
     * @param jdbcUrl JDBC URL.
     * @param file File to use.
     */
    private static String recipe(Driver provider, String jdbcUrl, File file) {
        if (provider != Driver.SQLITE) {
            return "To put it back: set database.provider to sqlite and database.sqlite to this file, start the server, run 'hsadmin export "
                    + provider + "' in the console and wait for \"Done!\", stop the server, set database.provider and database.sqlite back,"
                    + " move this file to another folder and start the server.";
        }

        final File used = new File(jdbcUrl.substring("jdbc:sqlite:".length())).getAbsoluteFile();

        if (used.equals(file.getAbsoluteFile())) {
            return "The plugin uses this file now. If it was set only to put the data back: run 'hsadmin export' with the name of the other provider"
                    + " in the console and wait for \"Done!\", stop the server, set database.provider and database.sqlite back,"
                    + " move this file to another folder and start the server. To keep using it: stop the server, give this file another name,"
                    + " set database.sqlite to that name and start the server.";
        }

        return "To put it back: stop the server, move " + used + " (and the files next to it that have the same name with -wal or -shm"
                + " at the end) to another folder, move this file there under the name " + used + " and start the server.";
    }

    /**
     * Look for files of a stop that could not store the data. As long as there is one, the database is older than it and
     * nothing is changed.
     */
    public static void lookForUnsavedFiles() {
        final File[] files = Homestead.getInstance().getDataFolder()
                .listFiles((folder, name) -> name.startsWith("unsaved-") && name.endsWith(".db"));

        if (files == null) {
            return;
        }

        final boolean found = files.length > 0;

        if (found && !unsavedFiles) {
            final Driver provider = Homestead.DATABASE != null ? Homestead.DATABASE.provider
                    : Driver.parse(Resources.<ConfigFile>get(ResourceType.Config).getDatabaseProvider());
            final File newest = Arrays.stream(files).max(Comparator.comparingLong(File::lastModified).thenComparing(File::getName)).orElseThrow();

            Logger.error("============================================================");
            Logger.error("A STOP COULD NOT STORE THE LAND DATA");
            Logger.error("The plugin folder holds " + files.length + " files of such stops, the newest one is " + newest.getAbsolutePath() + ".");
            Logger.error("It holds everything that the database misses. Claims stay protected, but nothing can be changed until");
            Logger.error("no file whose name starts with unsaved- is left in the plugin folder.");
            if (provider != null) {
                Logger.error(recipe(provider, resolveJdbcUrl(provider), newest));
            }
            Logger.error("If the data of the files is not needed: move them to another folder.");
            Logger.error("============================================================");
        } else if (!found && unsavedFiles) {
            Logger.info("No unsaved land data is left in the plugin folder, changes are accepted again.");
        }

        unsavedFiles = found;
    }

    /* Checks whether it has unsaved files. */
    public static boolean hasUnsavedFiles() {
        return unsavedFiles;
    }

    /* Opens a database connection. */
    static Database open(Callable<Database> opener, Database previous) throws Exception {
        LOCK.lock();
        try {
            final Database database = opener.call();

            if (imported) {
                if (previous != null) {
                    // What another database had says nothing about this one.
                    if (database.provider == previous.provider && database.jdbcUrl.equals(previous.jdbcUrl)
                            && database.tablePrefix.equals(previous.tablePrefix)) {
                        database.knownIds.putAll(previous.knownIds);
                    }
                    previous.connectionSource.closeQuietly();
                }

                return database;
            }

            try {
                database.importToCache();
            } catch (Exception | Error e) {
                database.connectionSource.closeQuietly();
                throw e;
            }

            // A connection whose import failed, or that was cleared afterwards.
            if (previous != null) {
                previous.connectionSource.closeQuietly();
            }

            return database;
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Check whether the caches hold a complete import of the database.
     *
     * @return {@code true} if one import succeeded and the caches were not cleared since.
     */
    public static boolean isImported() {
        return imported;
    }

    /**
     * Check whether anything may be changed: the data was imported, the last export could store it, no older stop left
     * data that was not put back, and the plugin is not being stopped.
     *
     * @return {@code true} if changes are accepted.
     */
    public static boolean acceptsChanges() {
        return imported && !exportFailing && !unsavedFiles && Homestead.getInstance().isEnabled();
    }

    /**
     * Like {@link #acceptsChanges()}, and tells the sender when they are not accepted.
     *
     * @return {@code true} if the change must not be made.
     * @param sender Sender to notify.
     */
    public static boolean refusesChanges(CommandSender sender) {
        if (acceptsChanges()) {
            return false;
        }

        sender.sendMessage(getRefusalMessage());

        return true;
    }

    /**
     * @return What to tell a player whose change is not accepted.
     */
    public static String getRefusalMessage() {
        return !imported ? NOT_IMPORTED_MESSAGE : unsavedFiles ? UNSAVED_FILES_MESSAGE : NOT_STORED_MESSAGE;
    }

    /**
     * Set whether the last export of the timer failed.
     *
     * @param failing {@code true} to refuse changes until the next good export.
     */
    public static void setExportFailing(boolean failing) {
        exportFailing = failing;
    }

    /**
     * Clear every cache. Nothing is exported until the next complete import.
     */
    public static void clearCaches() {
        LOCK.lock();
        try {
            Homestead.landReady = false;
            imported = false;
            exportFailing = false;

            UNRESOLVED_RENTS.clear();
            UNRESOLVED_AREA_RENTS.clear();

            Homestead.LAND_CACHE.clear();
            Homestead.MEMBER_CACHE.clear();
            Homestead.BAN_CACHE.clear();
            Homestead.CHUNK_CACHE.clear();
            Homestead.LAND_INDEXED_CHUNK_CACHE.clear();
            Homestead.POSITION_INDEXED_CHUNK_CACHE.clear();
            Homestead.INVITE_CACHE.clear();
            Homestead.AUDIT_LOG_CACHE.clear();
            Homestead.RATE_CACHE.clear();
            Homestead.WAR_CACHE.clear();
            Homestead.SUBSET_AREA_CACHE.clear();
            Homestead.LEVEL_CACHE.clear();
            Homestead.GROUP_CACHE.clear();
            Homestead.MAILS_CACHE.clear();
            Homestead.AREA_CACHE.clear();
        } finally {
            LOCK.unlock();
        }
    }

    /* Resolves the jdbc URL. */
    private static String resolveJdbcUrl(Driver provider) {
        final ConfigFile config = Resources.get(ResourceType.Config);

        return withTimeouts(provider, switch (provider) {
            case POSTGRESQL -> "jdbc:postgresql://" + config.getString("database.postgresql.host")
                    + ":" + config.getInt("database.postgresql.port")
                    + "/" + config.getString("database.postgresql.database")
                    + config.getString("database.postgresql.jdbc_url_parameters");
            case MARIADB -> "jdbc:mariadb://" + config.getString("database.mariadb.host")
                    + ":" + config.getInt("database.mariadb.port")
                    + "/" + config.getString("database.mariadb.database")
                    + config.getString("database.mariadb.jdbc_url_parameters");
            case MYSQL -> "jdbc:mysql://" + config.getString("database.mysql.host")
                    + ":" + config.getInt("database.mysql.port")
                    + "/" + config.getString("database.mysql.database")
                    + config.getString("database.mysql.jdbc_url_parameters");
            case SQLITE -> "jdbc:sqlite:" + config.getString("database.sqlite");
        });
    }

    /**
     * Add the time a connection may take (10 s) and an answer may take (60 s), unless the URL names them. Without them, a
     * connection that died is waited for without end.
     *
     * @param provider Database driver provider.
     * @param url URL to use.
     * @return Newly added string.
     */
    static String withTimeouts(Driver provider, String url) {
        if (provider == Driver.SQLITE) {
            return url;
        }

        final int unit = provider == Driver.POSTGRESQL ? 1 : 1000;
        final Map<String, Integer> seconds = new LinkedHashMap<>();
        seconds.put("connectTimeout", 10);
        seconds.put("socketTimeout", 60);

        for (Map.Entry<String, Integer> each : seconds.entrySet()) {
            if (!url.toLowerCase(Locale.ROOT).matches(".*[?&]" + each.getKey().toLowerCase(Locale.ROOT) + "=.*")) {
                final String separator = !url.contains("?") ? "?" : url.endsWith("?") || url.endsWith("&") ? "" : "&";
                url += separator + each.getKey() + "=" + each.getValue() * unit;
            }
        }

        return url;
    }

    /* Resolves the username. */
    private static String resolveUsername(Driver provider) {
        final ConfigFile config = Resources.get(ResourceType.Config);

        return switch (provider) {
            case POSTGRESQL -> config.getString("database.postgresql.username");
            case MARIADB -> config.getString("database.mariadb.username");
            case MYSQL -> config.getString("database.mysql.username");
            case SQLITE -> null;
        };
    }

    /* Resolves the password. */
    private static String resolvePassword(Driver provider) {
        final ConfigFile config = Resources.get(ResourceType.Config);

        return switch (provider) {
            case POSTGRESQL -> config.getString("database.postgresql.password");
            case MARIADB -> config.getString("database.mariadb.password");
            case MYSQL -> config.getString("database.mysql.password");
            case SQLITE -> null;
        };
    }

    /* Resolves the table prefix. */
    private static String resolveTablePrefix(Driver provider) {
        final ConfigFile config = Resources.get(ResourceType.Config);

        return switch (provider) {
            case POSTGRESQL -> config.getString("database.postgresql.table_prefix");
            case MARIADB -> config.getString("database.mariadb.table_prefix");
            case MYSQL -> config.getString("database.mysql.table_prefix");
            case SQLITE -> "";
        };
    }

    /* Returns the cache latency. */
    public static long getCacheLatency() {
        return Homestead.LAND_CACHE.getLatency()
                + Homestead.SUBSET_AREA_CACHE.getLatency()
                + Homestead.WAR_CACHE.getLatency()
                + Homestead.LEVEL_CACHE.getLatency()
                + Homestead.MEMBER_CACHE.getLatency()
                + Homestead.CHUNK_CACHE.getLatency()
                + Homestead.BAN_CACHE.getLatency()
                + Homestead.INVITE_CACHE.getLatency()
                + Homestead.AUDIT_LOG_CACHE.getLatency()
                + Homestead.RATE_CACHE.getLatency()
                + Homestead.GROUP_CACHE.getLatency()
                + Homestead.MAILS_CACHE.getLatency()
                + Homestead.AREA_CACHE.getLatency();
    }

    // Serialization helpers
    private static String cut(String text, int length) {
        if (text == null) {
            return null;
        }

        if (text.codePointCount(0, text.length()) > length) {
            text = text.substring(0, text.offsetByCodePoints(0, length));
        }

        // Half a character, where another limit has cut the text before.
        if (!text.isEmpty() && Character.isHighSurrogate(text.charAt(text.length() - 1))) {
            text = text.substring(0, text.length() - 1);
        }

        return text;
    }

    /* Parses the SE location. */
    private static SeLocation parseSeLocation(String value) {
        return value == null || value.isBlank() ? null : SeLocation.parse(value);
    }

    /* Serializes a stored location. */
    private static String serializeSeLocation(SeLocation location) {
        return location == null ? null : location.serialize();
    }

    /* Parses the SE rent. */
    private static SeRent parseSeRent(String value, long id, Map<Long, UnresolvedRent> unresolved) {
        if (value == null || value.isBlank()) {
            return null;
        }

        final SeRent rent = SeRent.deserialize(value);
        final String parsed = rent.serialize();

        if (!parsed.equals(value)) {
            unresolved.put(id, new UnresolvedRent(value, parsed));
        }

        return rent;
    }

    /**
     * @return Text of a rent, or the stored text as long as a rent that could not be read (completely) is unchanged.
     * @param rent Target rent.
     * @param id ID of the rent.
     * @param unresolved Map of stored rents that could not be read.
     */
    private static String serializeRent(SeRent rent, long id, Map<Long, UnresolvedRent> unresolved) {
        final String text = rent.serialize();
        final UnresolvedRent stored = unresolved.get(id);

        if (stored == null) {
            return text;
        }

        if (stored.parsed().equals(text)) {
            return stored.text();
        }

        unresolved.remove(id);

        return text;
    }

    /**
     * A 64-bit FNV-1a hash of every column of a row.
     *
     * @param <T> Generic type argument.
     * @param dao Data access object for the table.
     * @param entity Target entity.
     * @param landIds IDs of the lands.
     * @return A 64-bit FNV-1a hash of every column of a row.
     * @throws SQLException If the operation fails.
     */
    private static <T> long fingerprint(Dao<T, Long> dao, T entity, List<Long> landIds) throws SQLException {
        long hash = 0xcbf29ce484222325L;
        for (FieldType field : dao.getTableInfo().getFieldTypes()) {
            final Object value = field.extractRawJavaFieldValue(entity);
            hash = fingerprint(hash, value == null ? null : value.toString());
        }
        for (long landId : new TreeSet<>(landIds)) {
            hash = fingerprint(hash, String.valueOf(landId));
        }
        return hash;
    }

    /* Returns a short value derived from the data. */
    private static long fingerprint(long hash, String text) {
        final int length = text == null ? -1 : text.length();
        for (int i = 0; i < length; i++) {
            hash = (hash ^ text.charAt(i)) * 0x100000001b3L;
        }
        return (hash ^ length) * 0x100000001b3L;
    }

    /* Creates the connection source. */
    private ConnectionSource createConnectionSource() throws Exception {
        if (provider == Driver.SQLITE) {
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("SQLite JDBC driver not found", e);
            }

            final SQLiteConfig sqliteConfig = new SQLiteConfig();
            sqliteConfig.setJournalMode(SQLiteConfig.JournalMode.WAL);
            sqliteConfig.setBusyTimeout(30000);

            final SQLiteDataSource dataSource = new SQLiteDataSource(sqliteConfig);
            dataSource.setUrl(jdbcUrl);

            return new DataSourceConnectionSource(dataSource, databaseType());
        }

        if (username == null || username.isBlank()) {
            return new JdbcConnectionSource(jdbcUrl, databaseType());
        }

        return new JdbcConnectionSource(jdbcUrl, username, password, databaseType());
    }

    /* Returns the database type for the provider. */
    private DatabaseType databaseType() {
        return switch (provider) {
            case POSTGRESQL -> new PostgresDatabaseType();
            case MARIADB -> new MariaDbDatabaseType();
            case MYSQL -> new MysqlDatabaseType();
            case SQLITE -> new SqliteDatabaseType();
        };
    }

    /* Removes unsupported characters from the prefix. */
    private String sanitizePrefix(String prefix) {
        return prefix == null ? "" : prefix.replaceAll("[^A-Za-z0-9_]", "");
    }

    /* Builds the table config for an entity class. */
    private <T> DatabaseTableConfig<T> tableConfig(Class<T> entityClass, String baseName) throws SQLException {
        final DatabaseTableConfig<T> config = DatabaseTableConfig.fromClass(databaseType(), entityClass);
        config.setTableName(tablePrefix + baseName);
        return config;
    }

    /* Quotes a table or column name. */
    private String quote(String name) {
        final StringBuilder sb = new StringBuilder();
        databaseType().appendEscapedEntityName(sb, name);
        return sb.toString();
    }

    /* Creates the database tables when missing. */
    private void prepareTables() throws SQLException {
        TableUtils.createTableIfNotExists(connectionSource, landTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, memberTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, chunkTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, auditLogTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, rateTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, inviteTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, banTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, subsetAreaTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, levelTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, warTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, groupTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, mailsTableConfig);
        TableUtils.createTableIfNotExists(connectionSource, areaTableConfig);

        final String warLands = tablePrefix + "war_lands";
        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement()) {
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS " + quote(warLands)
                    + " (" + quote("warId") + " BIGINT NOT NULL, "
                    + quote("landId") + " BIGINT NOT NULL, "
                    + "PRIMARY KEY (" + quote("warId") + ", " + quote("landId") + "))");
        }

        migrateWarTable();
        migrateSubsetAreaTable();
    }

    /* Adds missing subset-area columns to older tables. */
    private void migrateSubsetAreaTable() throws SQLException {
        final String subsetAreasTable = tablePrefix + "areas";
        final Set<String> existingColumns = new HashSet<>();
        try (Connection raw = rawConnection();
             ResultSet rs = raw.getMetaData().getColumns(null, null, subsetAreasTable, null)) {
            while (rs.next()) {
                existingColumns.add(rs.getString("COLUMN_NAME").toLowerCase());
            }
        }

        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement()) {
            if (!existingColumns.contains("groupids")) {
                stmt.executeUpdate("ALTER TABLE " + quote(subsetAreasTable) + " ADD COLUMN " + quote("groupIds") + " TEXT");
            }
        } catch (SQLException e) {
            Logger.debug("Subset-area table migration skipped (columns may already exist): " + e.getMessage());
        }
    }

    /* Adds missing war columns to older tables. */
    private void migrateWarTable() throws SQLException {
        final String warsTable = tablePrefix + "wars";
        final Set<String> existingColumns = new HashSet<>();
        try (Connection raw = rawConnection();
             ResultSet rs = raw.getMetaData().getColumns(null, null, warsTable, null)) {
            while (rs.next()) {
                existingColumns.add(rs.getString("COLUMN_NAME").toLowerCase());
            }
        }

        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement()) {
            if (!existingColumns.contains("wagertype")) {
                stmt.executeUpdate("ALTER TABLE " + quote(warsTable) + " ADD COLUMN " + quote("wagerType") + " VARCHAR DEFAULT 'MONEY'");
            }
            if (!existingColumns.contains("killstowin")) {
                stmt.executeUpdate("ALTER TABLE " + quote(warsTable) + " ADD COLUMN " + quote("killsToWin") + " INTEGER DEFAULT 0");
            }
            if (!existingColumns.contains("attackerkills")) {
                stmt.executeUpdate("ALTER TABLE " + quote(warsTable) + " ADD COLUMN " + quote("attackerKills") + " INTEGER DEFAULT 0");
            }
            if (!existingColumns.contains("defenderkills")) {
                stmt.executeUpdate("ALTER TABLE " + quote(warsTable) + " ADD COLUMN " + quote("defenderKills") + " INTEGER DEFAULT 0");
            }
            if (!existingColumns.contains("timeout")) {
                stmt.executeUpdate("ALTER TABLE " + quote(warsTable) + " ADD COLUMN " + quote("timeout") + " BIGINT DEFAULT 0");
            }
        } catch (SQLException e) {
            Logger.debug("War table migration skipped (columns may already exist): " + e.getMessage());
        }
    }

    /* Opens a plain JDBC connection. */
    private Connection rawConnection() throws SQLException {
        if (provider == Driver.SQLITE) {
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("SQLite JDBC driver not found", e);
            }
        }
        return username == null || username.isBlank()
                ? DriverManager.getConnection(jdbcUrl)
                : DriverManager.getConnection(jdbcUrl, username, password);
    }

    /* Returns the provider. */
    public Driver getProvider() {
        return provider;
    }

    /**
     * Replace the contents of every cache with the contents of the database.
     *
     * @throws Exception If any table fails to load; the caches are empty in that case.
     */
    public void importToCache() throws Exception {
        LOCK.lock();
        try {
            clearCaches();
            knownIds.clear();
            storedRows.clear();

            try {
                final List<Land> lands = importLands();
                final Set<Long> landIds = new HashSet<>();
                for (Land land : lands) {
                    landIds.add(land.getUniqueId());
                }
                final List<Member> members = importMembers();
                final List<Chunk> chunks = importChunks(landIds);
                final List<AuditLog> logs = importAuditLogs();
                final List<Invite> invites = importInvites();
                final List<Ban> bans = importBans();
                final List<Rate> rates = importRates();
                final List<SubsetArea> subsetAreas = importSubsetAreas();
                final List<War> wars = importWars();
                final List<Level> levels = importLevels();
                final List<Group> groups = importGroups();
                final List<Mail> mails = importMails();
                final List<Area> areas = importAreas(landIds);

                Homestead.MEMBER_CACHE.putAll(members);
                Homestead.LAND_CACHE.putAll(lands);
                Homestead.CHUNK_CACHE.putAll(chunks);
                Homestead.LAND_INDEXED_CHUNK_CACHE.putAll(chunks);
                Homestead.POSITION_INDEXED_CHUNK_CACHE.putAll(chunks);
                Homestead.AUDIT_LOG_CACHE.putAll(logs);
                Homestead.INVITE_CACHE.putAll(invites);
                Homestead.BAN_CACHE.putAll(bans);
                Homestead.RATE_CACHE.putAll(rates);
                Homestead.SUBSET_AREA_CACHE.putAll(subsetAreas);
                Homestead.WAR_CACHE.putAll(wars);
                Homestead.LEVEL_CACHE.putAll(levels);
                Homestead.GROUP_CACHE.putAll(groups);
                Homestead.MAILS_CACHE.putAll(mails);
                Homestead.AREA_CACHE.putAll(areas);

                knownIds.put(landDao.getTableName(), new HashSet<>(Homestead.LAND_CACHE.keySet()));
                knownIds.put(memberDao.getTableName(), new HashSet<>(Homestead.MEMBER_CACHE.keySet()));
                knownIds.put(chunkDao.getTableName(), new HashSet<>(Homestead.CHUNK_CACHE.keySet()));
                knownIds.put(auditLogDao.getTableName(), new HashSet<>(Homestead.AUDIT_LOG_CACHE.keySet()));
                knownIds.put(inviteDao.getTableName(), new HashSet<>(Homestead.INVITE_CACHE.keySet()));
                knownIds.put(banDao.getTableName(), new HashSet<>(Homestead.BAN_CACHE.keySet()));
                knownIds.put(rateDao.getTableName(), new HashSet<>(Homestead.RATE_CACHE.keySet()));
                knownIds.put(subsetAreaDao.getTableName(), new HashSet<>(Homestead.SUBSET_AREA_CACHE.keySet()));
                knownIds.put(warDao.getTableName(), new HashSet<>(Homestead.WAR_CACHE.keySet()));
                knownIds.put(levelDao.getTableName(), new HashSet<>(Homestead.LEVEL_CACHE.keySet()));
                knownIds.put(groupDao.getTableName(), new HashSet<>(Homestead.GROUP_CACHE.keySet()));
                knownIds.put(mailsDao.getTableName(), new HashSet<>(Homestead.MAILS_CACHE.keySet()));
                knownIds.put(areaDao.getTableName(), new HashSet<>(Homestead.AREA_CACHE.keySet()));

                imported = true;

                // The plugin may have been disabled while the import was running.
                Homestead.landReady = Homestead.getInstance().isEnabled();
            } catch (Exception | Error e) {
                clearCaches();
                throw e;
            }
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Store the contents of every cache in the database, in one transaction.
     *
     * @return How many rows the database refused.
     * @throws Exception If no import has completed yet, or if the export fails.
     */
    public int exportFromCache() throws Exception {
        LOCK.lock();
        try {
            return store();
        } finally {
            LOCK.unlock();
        }
    }

    /* Exports the caches to the database. */
    private int store() throws Exception {
        if (!imported) {
            throw new IllegalStateException("Nothing to export: the data has not been imported completely.");
        }

        Logger.debug("Started exporting data from cache to the database...");

        // All the snapshots are taken before the first row is written, so that no row is
        // changed between two tables while the database is slow.
        final List<War> warList = Homestead.WAR_CACHE.getAll();
        final Map<Long, List<Long>> warLands = new HashMap<>();
        for (War war : warList) {
            warLands.put(war.getUniqueId(), List.copyOf(new LinkedHashSet<>(war.getLandIds())));
        }

        final List<Rows<?>> tables = List.of(
                landRows(Homestead.LAND_CACHE.getAll()),
                memberRows(Homestead.MEMBER_CACHE.getAll()),
                chunkRows(Homestead.CHUNK_CACHE.getAll()),
                auditLogRows(Homestead.AUDIT_LOG_CACHE.getAll()),
                inviteRows(Homestead.INVITE_CACHE.getAll()),
                banRows(Homestead.BAN_CACHE.getAll()),
                rateRows(Homestead.RATE_CACHE.getAll()),
                subsetAreaRows(Homestead.SUBSET_AREA_CACHE.getAll()),
                warRows(warList, warLands),
                levelRows(Homestead.LEVEL_CACHE.getAll()),
                groupRows(Homestead.GROUP_CACHE.getAll()),
                mailsRows(Homestead.MAILS_CACHE.getAll()),
                areaRows(Homestead.AREA_CACHE.getAll()));

        final Map<String, Map<Long, SQLException>> refusedRows = new HashMap<>();

        try {
            try {
                exportAll(tables, null);
            } catch (SQLException e) {
                // Maybe only because of one row: once more, each row on its own.
                Logger.debug("The export failed, trying every row on its own: " + e.getSQLState());
                exportAll(tables, refusedRows);
            }
        } catch (Exception | Error e) {
            // Nobody knows how far it came, the next export writes everything.
            storedRows.clear();
            throw e;
        }

        for (Rows<?> rows : tables) {
            final Set<Long> refused = refusedRows.getOrDefault(rows.dao.getTableName(), Map.of()).keySet();
            final Set<Long> known = new HashSet<>(rows.entities.keySet());
            known.addAll(refused);
            rows.fingerprints.keySet().removeAll(refused);
            knownIds.put(rows.dao.getTableName(), known);
            storedRows.put(rows.dao.getTableName(), rows.fingerprints);
        }

        logRefusedRows(refusedRows);

        Logger.debug("Done exporting data.");

        return refusedRows.values().stream().mapToInt(Map::size).sum();
    }

    /**
     * Store the contents of every cache in a database of another provider. Rows that are there
     * but not in the caches are removed in the same transaction.
     *
     * @return How many rows the database refused.
     * @throws Exception If no import has completed yet, or if the export fails.
     */
    public int replaceContents() throws Exception {
        LOCK.lock();
        try {
            final List<Dao<?, Long>> daos = new ArrayList<>(List.of(landDao, memberDao, auditLogDao, inviteDao,
                    banDao, rateDao, subsetAreaDao, warDao, levelDao, groupDao, mailsDao));
            // Rows of the other claim type are left alone.
            daos.add(Homestead.CLAIM_TYPE == LandType.AREA ? areaDao : chunkDao);
            for (Dao<?, Long> dao : daos) {
                knownIds.put(dao.getTableName(), storedIds(dao.getTableName(), "id"));
            }
            knownIds.put(landDao.getTableName(), storedLandIds());
            knownIds.get(warDao.getTableName()).addAll(storedIds(tablePrefix + "war_lands", "warId"));

            return exportFromCache();
        } finally {
            LOCK.unlock();
        }
    }

    /* Returns the IDs of the stored lands of the active claim type. */
    private Set<Long> storedLandIds() throws SQLException {
        final Set<Long> ids = new HashSet<>();
        // A land of an unknown type counts as a chunk land.
        final String condition = Homestead.CLAIM_TYPE == LandType.AREA ? "=" : "<>";
        final int other = Homestead.CLAIM_TYPE == LandType.AREA ? LandType.CHUNK.getValue() : LandType.AREA.getValue();
        try (Connection raw = rawConnection();
             PreparedStatement stmt = raw.prepareStatement("SELECT " + quote("id") + " FROM " + quote(tablePrefix + "lands")
                     + " WHERE " + quote("type") + condition + "?")) {
            stmt.setInt(1, other);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    /* Returns the IDs stored in a table column. */
    private Set<Long> storedIds(String table, String column) throws SQLException {
        final Set<Long> ids = new HashSet<>();
        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT " + quote(column) + " FROM " + quote(table))) {
            while (rs.next()) {
                ids.add(rs.getLong(1));
            }
        }
        return ids;
    }

    /* Closes the connection. */
    public void closeConnection() throws Exception {
        LOCK.lock();
        try {
            if (closed) return;

            connectionSource.close();
            closed = true;

            Logger.warning("Connection closed for " + provider + ".");
        } finally {
            LOCK.unlock();
        }
    }

    /* Returns the latency. */
    public synchronized long getLatency() {
        if (closed) {
            return -1L;
        }

        final String warLands = tablePrefix + "war_lands";
        final long start = System.currentTimeMillis();
        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement()) {
            for (String table : TABLES) {
                final String name = table.equals("war_lands") ? warLands : tablePrefix + table;
                final ResultSet rs = stmt.executeQuery("SELECT 1 FROM " + quote(name) + " LIMIT 1");
                rs.close();
            }
            return System.currentTimeMillis() - start;
        } catch (Exception ignored) {
            return -1L;
        }
    }

    /* Imports all rows from a table. */
    private <T> List<T> importAll(Dao<T, Long> dao) throws SQLException {
        final List<T> entities = dao.queryForAll();
        for (T entity : entities) {
            stored(dao, entity, List.of());
        }
        return entities;
    }

    /* Records the fingerprint of a stored row. */
    private <T> void stored(Dao<T, Long> dao, T entity, List<Long> landIds) throws SQLException {
        storedRows.computeIfAbsent(dao.getTableName(), key -> new HashMap<>())
                .put(dao.extractId(entity), fingerprint(dao, entity, landIds));
    }

    /* Checks whether it is stored. */
    private boolean isStored(Rows<?> rows, long id) {
        final Long fingerprint = storedRows.getOrDefault(rows.dao.getTableName(), Map.of()).get(id);
        return fingerprint != null && fingerprint.equals(rows.fingerprints.get(id));
    }

    /**
     * Write every table in one transaction.
     *
     * @param refusedRows {@code null} to fail with the first row that is refused, otherwise the refused rows are left out and added to it.
     * @param tables Tables to export.
     * @throws SQLException If the operation fails.
     */
    private void exportAll(List<Rows<?>> tables, Map<String, Map<Long, SQLException>> refusedRows) throws SQLException {
        TransactionManager.callInTransaction(connectionSource, () -> {
            try {
                for (Rows<?> rows : tables) {
                    exportAll(rows, refusedRows);
                }
            } catch (Error e) {
                // The transaction is only rolled back after an exception.
                throw new SQLException(e);
            }
            return null;
        });
    }

    /* Exports all tables. */
    private <T> void exportAll(Rows<T> rows, Map<String, Map<Long, SQLException>> refusedRows) throws SQLException {
        final Dao<T, Long> dao = rows.dao;
        final String table = dao.getTableName();

        // Known before they are written, so that a failed export can still be cleaned up later.
        knownIds.computeIfAbsent(table, key -> new HashSet<>()).addAll(rows.entities.keySet());

        // The connection of the transaction that is running.
        final DatabaseConnection connection = connectionSource.getReadWriteConnection(table);
        try {
            final Map<Long, SQLException> refused = new HashMap<>();
            SQLException error = null;
            int written = 0;

            for (Map.Entry<Long, T> row : rows.entities.entrySet()) {
                if (isStored(rows, row.getKey())) {
                    continue;
                }

                final SQLException failure = attempt(connection, refusedRows != null, () -> {
                    write(dao, row.getKey(), row.getValue());
                    writeLandsOfWar(connection, row.getKey(), rows.landIds.get(row.getKey()));
                });
                if (failure == null) {
                    written++;
                } else {
                    error = failure;
                    refused.put(row.getKey(), failure);
                }
            }

            final List<Long> removedIds = new ArrayList<>(removedIds(dao, rows.entities.keySet()));
            // In parts, the databases limit the number of identifiers in one statement.
            final int size = refusedRows == null ? 500 : 1;
            for (int i = 0; i < removedIds.size(); i += size) {
                final List<Long> ids = removedIds.subList(i, Math.min(i + size, removedIds.size()));

                final SQLException failure = attempt(connection, refusedRows != null, () -> {
                    if (dao == warDao) {
                        for (long id : ids) {
                            writeLandsOfWar(connection, id, List.of());
                        }
                    }
                    dao.deleteIds(ids);
                });
                if (failure != null) {
                    error = failure;
                    ids.forEach(id -> refused.put(id, failure));
                }
            }

            // Only rows may be left out. A table that takes no row at all is a failed export.
            if (error != null && written == 0 && !canWrite(dao, connection)) {
                throw error;
            }

            if (!refused.isEmpty()) {
                refusedRows.put(table, refused);
            }
        } finally {
            connectionSource.releaseConnection(connection);
        }
    }

    /**
     * @return Error of the step, or {@code null} if it succeeded; without a savepoint it is thrown.
     * @param connection Database connection.
     * @param savepoint {@code true} to run the step in a savepoint.
     * @param step Step to run.
     * @throws SQLException If the operation fails.
     */
    @Nullable
    private SQLException attempt(DatabaseConnection connection, boolean savepoint, Step step) throws SQLException {
        if (!savepoint) {
            step.run();
            return null;
        }

        final Savepoint before = connection.setSavePoint("row");
        try {
            step.run();
        } catch (SQLException e) {
            connection.rollback(before);
            return e;
        }
        connection.releaseSavePoint(before);
        return null;
    }

    /* Writes the data. */
    private <T> void write(Dao<T, Long> dao, long id, T entity) throws SQLException {
        // One query is enough for a row that is already there.
        if (!storedRows.getOrDefault(dao.getTableName(), Map.of()).containsKey(id) || dao.update(entity) == 0) {
            dao.createOrUpdate(entity);
        }
    }

    /**
     * Check whether a table takes any row, with one that is taken back.
     *
     * @param <T> Generic type argument.
     * @param dao Data access object for the table.
     * @param connection Database connection.
     * @return Whether a table takes any row, with one that is taken back.
     * @throws SQLException If the operation fails.
     */
    private <T> boolean canWrite(Dao<T, Long> dao, DatabaseConnection connection) throws SQLException {
        final T entity = dao.createObjectInstance();
        for (FieldType field : dao.getTableInfo().getFieldTypes()) {
            if (field.isId()) {
                field.assignField(connectionSource, entity, Long.MIN_VALUE, false, null);
            } else if (field.getType() == String.class) {
                field.assignField(connectionSource, entity, "", false, null);
            }
        }

        final Savepoint before = connection.setSavePoint("probe");
        try {
            dao.create(entity);
            return true;
        } catch (SQLException e) {
            return false;
        } finally {
            connection.rollback(before);
        }
    }

    /* Logs the rows that the database refused. */
    private void logRefusedRows(Map<String, Map<Long, SQLException>> refusedRows) {
        final Set<String> names = new HashSet<>();
        refusedRows.forEach((table, rows) -> rows.forEach((id, error) -> {
            final String name = table + " " + id;
            names.add(name);

            if (REFUSED_ROWS.add(name)) {
                Throwable cause = error;
                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }

                Logger.error("The database refuses this row, it was left out of the export (table and id): " + name + ": " + cause.getMessage());
            }
        }));

        REFUSED_ROWS.retainAll(names);
    }

    /* Returns the known IDs that are no longer cached. */
    private Set<Long> removedIds(Dao<?, Long> dao, Set<Long> cacheIds) {
        final Set<Long> removedIds = new HashSet<>(knownIds.getOrDefault(dao.getTableName(), Set.of()));
        removedIds.removeAll(cacheIds);
        return removedIds;
    }

    // Lands
    private List<Land> importLands() throws SQLException {
        final List<Land> list = new ArrayList<>();
        for (LandEntity entity : importAll(landDao)) {
            final Land land = fromEntity(entity);
            // Lands of the other claim type stay in the database.
            if (land.getLandType() != Homestead.CLAIM_TYPE) {
                continue;
            }
            list.add(land);
        }
        return list;
    }

    /* Builds the rows for lands. */
    private Rows<LandEntity> landRows(List<Land> lands) throws SQLException {
        final Rows<LandEntity> rows = new Rows<>(landDao, Map.of());
        for (Land land : lands) {
            rows.add(land.getUniqueId(), toEntity(land));
        }
        return rows;
    }

    /* Converts a land to its database entity. */
    private LandEntity toEntity(Land land) {
        final LandEntity entity = new LandEntity();
        entity.id = land.getUniqueId();
        entity.name = cut(land.getName(), VARCHAR_LENGTH);
        entity.type = land.getLandType().getValue();
        entity.displayName = cut(land.getDisplayName(), VARCHAR_LENGTH);
        entity.description = cut(land.getDescription(), TEXT_LENGTH);
        entity.ownerId = land.getOwnerId().toString();
        entity.location = serializeSeLocation(land.getStoredLocation());
        entity.playerFlags = land.getPlayerFlags();
        entity.worldFlags = land.getWorldFlags();
        entity.taxes = land.getTaxes();
        entity.bank = land.getBank();
        entity.mapColor = land.getMapColor();
        entity.mapIcon = cut(land.getMapIcon(), VARCHAR_LENGTH);
        entity.rent = serializeRent(land.getRent(), entity.id, UNRESOLVED_RENTS);
        entity.weather = land.getWeather();
        entity.time = land.getTime();
        entity.welcomeSign = serializeSeLocation(land.getStoredWelcomeSign());
        entity.upkeepAt = land.getUpkeepAt();
        entity.createdAt = land.getCreatedAt();
        return entity;
    }

    /* Restores a land from its database entity. */
    private Land fromEntity(LandEntity entity) {
        final Land land = new Land(entity.id, entity.name, UUID.fromString(entity.ownerId), entity.createdAt,
                LandType.fromValue(entity.type));
        land.setDisplayName(entity.displayName);
        land.setDescription(entity.description);
        land.setLocation(parseSeLocation(entity.location));
        land.setPlayerFlags(entity.playerFlags);
        land.setWorldFlags(entity.worldFlags);
        land.setTaxes(entity.taxes);
        land.setBank(entity.bank);
        land.setMapColor(entity.mapColor);
        land.setMapIcon(entity.mapIcon);
        land.setRent(parseSeRent(entity.rent, entity.id, UNRESOLVED_RENTS));
        land.setWeather(entity.weather);
        land.setTime(entity.time);
        land.setWelcomeSign(parseSeLocation(entity.welcomeSign));
        land.setUpkeepAt(entity.upkeepAt);
        return land;
    }

    // Land members
    private List<Member> importMembers() throws SQLException {
        final List<Member> list = new ArrayList<>();
        for (MemberEntity entity : importAll(memberDao)) {
            final Member.LinkageType type =
                    entity.linkageType == Member.LinkageType.LAND.getValue()
                            ? Member.LinkageType.LAND
                            : Member.LinkageType.SUBSET_AREA;
            final long linkageId = type == Member.LinkageType.LAND ? entity.landId : entity.subsetAreaId;
            list.add(new Member(entity.id, UUID.fromString(entity.playerId), type, linkageId,
                    entity.groupId, entity.taxesAt, entity.joinedAt));
        }
        return list;
    }

    /* Builds the rows for land members. */
    private Rows<MemberEntity> memberRows(List<Member> members) throws SQLException {
        final Rows<MemberEntity> rows = new Rows<>(memberDao, Map.of());
        for (Member member : members) {
            final MemberEntity entity = new MemberEntity();
            entity.id = member.getUniqueId();
            entity.playerId = member.getPlayerId().toString();
            entity.linkageType = member.getLinkageType().getValue();
            entity.landId = member.getLandId();
            entity.subsetAreaId = member.getSubsetAreaId();
            entity.groupId = member.getGroupId();
            entity.joinedAt = member.getJoinedAt();
            entity.taxesAt = member.getTaxesAt();
            rows.add(member.getUniqueId(), entity);
        }
        return rows;
    }

    // Land chunks
    private List<Chunk> importChunks(Set<Long> landIds) throws SQLException {
        final List<Chunk> list = new ArrayList<>();
        if (Homestead.CLAIM_TYPE != LandType.CHUNK) {
            return list;
        }
        for (ChunkEntity entity : importAll(chunkDao)) {
            if (!landIds.contains(entity.landId)) {
                continue;
            }
            list.add(new Chunk(entity.id, entity.landId, UUID.fromString(entity.worldId),
                    entity.x, entity.z, entity.claimedAt, entity.forceLoaded));
        }
        return list;
    }

    /* Builds the rows for claimed chunks. */
    private Rows<ChunkEntity> chunkRows(List<Chunk> chunks) throws SQLException {
        final Rows<ChunkEntity> rows = new Rows<>(chunkDao, Map.of());
        for (Chunk chunk : chunks) {
            final ChunkEntity entity = new ChunkEntity();
            entity.id = chunk.getUniqueId();
            entity.landId = chunk.getLandId();
            entity.worldId = chunk.getWorldId().toString();
            entity.x = chunk.getX();
            entity.z = chunk.getZ();
            entity.claimedAt = chunk.getClaimedAt();
            entity.forceLoaded = chunk.isForceLoaded();
            rows.add(chunk.getUniqueId(), entity);
        }
        return rows;
    }

    // Land logs
    private List<AuditLog> importAuditLogs() throws SQLException {
        final List<AuditLog> list = new ArrayList<>();
        for (AuditLogEntity entity : importAll(auditLogDao)) {
            list.add(new AuditLog(entity.id, entity.landId, entity.author,
                    entity.message, entity.sentAt, entity.read));
        }
        return list;
    }

    /* Builds the rows for land logs. */
    private Rows<AuditLogEntity> auditLogRows(List<AuditLog> logs) throws SQLException {
        final Rows<AuditLogEntity> rows = new Rows<>(auditLogDao, Map.of());
        for (AuditLog log : logs) {
            final AuditLogEntity entity = new AuditLogEntity();
            entity.id = log.getUniqueId();
            entity.landId = log.getLandId();
            entity.author = cut(log.getAuthor(), VARCHAR_LENGTH);
            entity.message = cut(log.getMessage(), TEXT_LENGTH);
            entity.sentAt = log.getSentAt();
            entity.read = log.isRead();
            rows.add(log.getUniqueId(), entity);
        }
        return rows;
    }

    // Land rates
    private List<Rate> importRates() throws SQLException {
        final List<Rate> list = new ArrayList<>();
        for (RateEntity entity : importAll(rateDao)) {
            list.add(new Rate(entity.id, entity.landId, UUID.fromString(entity.playerId),
                    entity.rate, entity.ratedAt));
        }
        return list;
    }

    /* Builds the rows for land ratings. */
    private Rows<RateEntity> rateRows(List<Rate> rates) throws SQLException {
        final Rows<RateEntity> rows = new Rows<>(rateDao, Map.of());
        for (Rate rate : rates) {
            final RateEntity entity = new RateEntity();
            entity.id = rate.getUniqueId();
            entity.landId = rate.getLandId();
            entity.playerId = rate.getPlayerId().toString();
            entity.rate = rate.getRate();
            entity.ratedAt = rate.getRatedAt();
            rows.add(rate.getUniqueId(), entity);
        }
        return rows;
    }

    // Land invites
    private List<Invite> importInvites() throws SQLException {
        final List<Invite> list = new ArrayList<>();
        for (InviteEntity entity : importAll(inviteDao)) {
            list.add(new Invite(entity.id, entity.landId, UUID.fromString(entity.playerId),
                    entity.invitedAt));
        }
        return list;
    }

    /* Builds the rows for land invites. */
    private Rows<InviteEntity> inviteRows(List<Invite> invites) throws SQLException {
        final Rows<InviteEntity> rows = new Rows<>(inviteDao, Map.of());
        for (Invite invite : invites) {
            final InviteEntity entity = new InviteEntity();
            entity.id = invite.getUniqueId();
            entity.landId = invite.getLandId();
            entity.playerId = invite.getPlayerId().toString();
            entity.invitedAt = invite.getInvitedAt();
            rows.add(invite.getUniqueId(), entity);
        }
        return rows;
    }

    // Land banned players
    private List<Ban> importBans() throws SQLException {
        final List<Ban> list = new ArrayList<>();
        for (BanEntity entity : importAll(banDao)) {
            list.add(new Ban(entity.id, entity.landId, UUID.fromString(entity.playerId),
                    entity.reason, entity.bannedAt));
        }
        return list;
    }

    /* Builds the rows for land bans. */
    private Rows<BanEntity> banRows(List<Ban> bans) throws SQLException {
        final Rows<BanEntity> rows = new Rows<>(banDao, Map.of());
        for (Ban ban : bans) {
            final BanEntity entity = new BanEntity();
            entity.id = ban.getUniqueId();
            entity.landId = ban.getLandId();
            entity.playerId = ban.getPlayerId().toString();
            entity.reason = cut(ban.getReason(), TEXT_LENGTH);
            entity.bannedAt = ban.getBannedAt();
            rows.add(ban.getUniqueId(), entity);
        }
        return rows;
    }

    // Subset-areas
    private List<SubsetArea> importSubsetAreas() throws SQLException {
        final List<SubsetArea> list = new ArrayList<>();
        for (SubsetAreaEntity entity : importAll(subsetAreaDao)) {
            final SeBlock point1 = SeBlock.deserialize(entity.point1);
            final SeBlock point2 = SeBlock.deserialize(entity.point2);
            if (point1 == null || point2 == null) {
                continue;
            }
            list.add(new SubsetArea(entity.id, entity.landId, entity.name,
                    UUID.fromString(entity.worldId), point1, point2,
                    entity.playerFlags, SubsetArea.parseGroupIds(entity.groupIds),
                    parseSeRent(entity.rent, entity.id, UNRESOLVED_AREA_RENTS), entity.createdAt));
        }
        return list;
    }

    /* Builds the rows for subset areas. */
    private Rows<SubsetAreaEntity> subsetAreaRows(List<SubsetArea> subsetAreas) throws SQLException {
        final Rows<SubsetAreaEntity> rows = new Rows<>(subsetAreaDao, Map.of());
        for (SubsetArea subsetArea : subsetAreas) {
            final SubsetAreaEntity entity = new SubsetAreaEntity();
            entity.id = subsetArea.getUniqueId();
            entity.landId = subsetArea.getLandId();
            entity.name = cut(subsetArea.getName(), VARCHAR_LENGTH);
            entity.worldId = subsetArea.getWorldId().toString();
            entity.point1 = subsetArea.getPoint1().serialize();
            entity.point2 = subsetArea.getPoint2().serialize();
            entity.playerFlags = subsetArea.getPlayerFlags();
            entity.groupIds = subsetArea.serializeGroupIds();
            entity.rent = serializeRent(subsetArea.getRent(), entity.id, UNRESOLVED_AREA_RENTS);
            entity.createdAt = subsetArea.getCreatedAt();
            rows.add(subsetArea.getUniqueId(), entity);
        }
        return rows;
    }

    // Groups
    private List<Group> importGroups() throws SQLException {
        final List<Group> list = new ArrayList<>();
        for (GroupEntity entity : importAll(groupDao)) {
            list.add(new Group(entity.id, entity.landId, entity.name, entity.priority,
                    entity.playerFlags, entity.controlFlags, entity.createdAt));
        }
        return list;
    }

    /* Builds the rows for groups. */
    private Rows<GroupEntity> groupRows(List<Group> groups) throws SQLException {
        final Rows<GroupEntity> rows = new Rows<>(groupDao, Map.of());
        for (Group group : groups) {
            final GroupEntity entity = new GroupEntity();
            entity.id = group.getUniqueId();
            entity.landId = group.getLandId();
            entity.name = cut(group.getName(), VARCHAR_LENGTH);
            entity.priority = group.getPriority();
            entity.playerFlags = group.getPlayerFlags();
            entity.controlFlags = group.getControlFlags();
            entity.createdAt = group.getCreatedAt();
            rows.add(group.getUniqueId(), entity);
        }
        return rows;
    }

    // Mails
    private List<Mail> importMails() throws SQLException {
        final List<Mail> list = new ArrayList<>();
        for (MailsEntity entity : importAll(mailsDao)) {
            list.add(new Mail(entity.id, entity.landId, entity.author,
                    entity.message, entity.sentAt, entity.read));
        }
        return list;
    }

    /* Builds the rows for mails. */
    private Rows<MailsEntity> mailsRows(List<Mail> mails) throws SQLException {
        final Rows<MailsEntity> rows = new Rows<>(mailsDao, Map.of());
        for (Mail mail : mails) {
            final MailsEntity entity = new MailsEntity();
            entity.id = mail.getUniqueId();
            entity.landId = mail.getLandId();
            entity.author = cut(mail.getAuthor(), VARCHAR_LENGTH);
            entity.message = cut(mail.getMessage(), TEXT_LENGTH);
            entity.sentAt = mail.getSentAt();
            entity.read = mail.isRead();
            rows.add(mail.getUniqueId(), entity);
        }
        return rows;
    }

    // Land areas
    private List<Area> importAreas(Set<Long> landIds) throws SQLException {
        final List<Area> list = new ArrayList<>();
        if (Homestead.CLAIM_TYPE != LandType.AREA) {
            return list;
        }
        for (AreaEntity entity : importAll(areaDao)) {
            if (!landIds.contains(entity.landId)) {
                continue;
            }
            list.add(new Area(entity.id, entity.landId, UUID.fromString(entity.worldId),
                    entity.minX, entity.minZ, entity.maxX, entity.maxZ, entity.claimedAt));
        }
        return list;
    }

    /* Builds the rows for land areas. */
    private Rows<AreaEntity> areaRows(List<Area> areas) throws SQLException {
        final Rows<AreaEntity> rows = new Rows<>(areaDao, Map.of());
        for (Area area : areas) {
            final AreaEntity entity = new AreaEntity();
            entity.id = area.getUniqueId();
            entity.landId = area.getLandId();
            entity.worldId = area.getWorldId().toString();
            entity.minX = area.getMinX();
            entity.minZ = area.getMinZ();
            entity.maxX = area.getMaxX();
            entity.maxZ = area.getMaxZ();
            entity.claimedAt = area.getClaimedAt();
            rows.add(area.getUniqueId(), entity);
        }
        return rows;
    }

    // Levels
    private List<Level> importLevels() throws SQLException {
        final List<Level> list = new ArrayList<>();
        for (LevelEntity entity : importAll(levelDao)) {
            list.add(new Level(entity.id, entity.landId, entity.level,
                    entity.experience, entity.totalExperience, entity.createdAt));
        }
        return list;
    }

    /* Builds the rows for levels. */
    private Rows<LevelEntity> levelRows(List<Level> levels) throws SQLException {
        final Rows<LevelEntity> rows = new Rows<>(levelDao, Map.of());
        for (Level level : levels) {
            final LevelEntity entity = new LevelEntity();
            entity.id = level.getUniqueId();
            entity.landId = level.getLandId();
            entity.level = level.getLevel();
            entity.experience = level.getExperience();
            entity.totalExperience = level.getTotalExperience();
            entity.createdAt = level.getCreatedAt();
            rows.add(level.getUniqueId(), entity);
        }
        return rows;
    }

    // Wars
    private List<War> importWars() throws SQLException {
        final Map<Long, List<Long>> warLands = new java.util.HashMap<>();
        final String warLandsTable = tablePrefix + "war_lands";
        try (Connection raw = rawConnection();
             Statement stmt = raw.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT " + quote("warId") + ", " + quote("landId")
                     + " FROM " + quote(warLandsTable))) {
            while (rs.next()) {
                warLands.computeIfAbsent(rs.getLong("warId"), k -> new ArrayList<>())
                        .add(rs.getLong("landId"));
            }
        }

        final List<War> list = new ArrayList<>();
        for (WarEntity entity : warDao.queryForAll()) {
            stored(warDao, entity, warLands.getOrDefault(entity.id, List.of()));
            War.WagerType wagerType;
            try {
                wagerType = War.WagerType.valueOf(entity.wagerType);
            } catch (Exception e) {
                wagerType = War.WagerType.MONEY;
            }

            list.add(new War(entity.id, entity.name, entity.displayName, entity.description,
                    warLands.getOrDefault(entity.id, new ArrayList<>()),
                    entity.prize, entity.startedAt,
                    wagerType, entity.killsToWin,
                    entity.attackerKills, entity.defenderKills, entity.timeout));
        }
        return list;
    }

    /* Builds the rows for wars. */
    private Rows<WarEntity> warRows(List<War> wars, Map<Long, List<Long>> warLands) throws SQLException {
        final Rows<WarEntity> rows = new Rows<>(warDao, warLands);
        for (War war : wars) {
            final WarEntity entity = new WarEntity();
            entity.id = war.getUniqueId();
            entity.name = cut(war.getName(), VARCHAR_LENGTH);
            entity.displayName = cut(war.getDisplayName(), VARCHAR_LENGTH);
            entity.description = cut(war.getDescription(), TEXT_LENGTH);
            entity.prize = war.getPrize();
            entity.startedAt = war.getStartedAt();
            entity.wagerType = war.getWagerType().name();
            entity.killsToWin = war.getKillsToWin();
            entity.attackerKills = war.getAttackerKills();
            entity.defenderKills = war.getDefenderKills();
            entity.timeout = war.getTimeout();
            rows.add(war.getUniqueId(), entity);
        }
        return rows;
    }

    /* Writes the lands of war. */
    private void writeLandsOfWar(DatabaseConnection connection, long warId, List<Long> landIds) throws SQLException {
        if (landIds == null) {
            return;
        }

        final Connection raw = connection.getUnderlyingConnection();
        final String table = quote(tablePrefix + "war_lands");

        try (PreparedStatement delete = raw.prepareStatement("DELETE FROM " + table + " WHERE " + quote("warId") + "=?")) {
            delete.setLong(1, warId);
            delete.executeUpdate();
        }

        try (PreparedStatement insert = raw.prepareStatement("INSERT INTO " + table
                + " (" + quote("warId") + ", " + quote("landId") + ") VALUES (?,?)")) {
            for (long landId : landIds) {
                insert.setLong(1, warId);
                insert.setLong(2, landId);
                insert.executeUpdate();
            }
        }
    }

    /**
     * One step of an export, for one row.
     */
    @FunctionalInterface
    private interface Step {
        /* Runs the step. */
        void run() throws SQLException;
    }

    /**
     * A stored rent that differs from what was read of it.
     *
     * @param text Text to process.
     * @param parsed Text of the rent that was read.
     */
    private record UnresolvedRent(String text, String parsed) {
    }

    /**
     * The rows of one table, as they were when the export started.
     */
    private record Rows<T>(Dao<T, Long> dao, Map<Long, T> entities, Map<Long, Long> fingerprints,
                           Map<Long, List<Long>> landIds) {
        /* Creates a new Rows instance. */
        Rows(Dao<T, Long> dao, Map<Long, List<Long>> landIds) {
            this(dao, new LinkedHashMap<>(), new HashMap<>(), landIds);
        }

        /* Adds a row with its fingerprint. */
        void add(long id, T entity) throws SQLException {
            entities.put(id, entity);
            fingerprints.put(id, fingerprint(dao, entity, landIds.getOrDefault(id, List.of())));
        }
    }
}
