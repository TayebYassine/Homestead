package me.tayebyassine.homestead;

import com.j256.ormlite.logger.LogBackendType;
import com.j256.ormlite.logger.LoggerFactory;
import me.lucko.commodore.Commodore;
import me.lucko.commodore.CommodoreProvider;
import me.tayebyassine.homestead.api.events.APIEvent;
import me.tayebyassine.homestead.borders.glow.ChunkGlowSpawner;
import me.tayebyassine.homestead.borders.glow.GlowEntityCleanup;
import me.tayebyassine.homestead.borders.glow.SelectedAreaGlowSpawner;
import me.tayebyassine.homestead.commands.CommandRegistry;
import me.tayebyassine.homestead.commands.brigadier.BrigadierCommands;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
import me.tayebyassine.homestead.database.cache.*;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.discord.DiscordWebhookClient;
import me.tayebyassine.homestead.events.LandPass;
import me.tayebyassine.homestead.events.LandRent;
import me.tayebyassine.homestead.events.LandUpkeep;
import me.tayebyassine.homestead.events.MemberTaxes;
import me.tayebyassine.homestead.integrations.*;
import me.tayebyassine.homestead.listeners.borders.BorderBreakListener;
import me.tayebyassine.homestead.listeners.borders.GlowEntityEntitiesLoadListener;
import me.tayebyassine.homestead.listeners.entities.ItemTransportingEntityValidateTargetListener;
import me.tayebyassine.homestead.listeners.player.*;
import me.tayebyassine.homestead.listeners.protection.*;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.listeners.signs.CustomSignsListener;
import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.*;
import me.tayebyassine.homestead.sessions.listeners.SessionQuitListener;
import me.tayebyassine.homestead.snowflake.SnowflakeGenerator;
import me.tayebyassine.homestead.storage.StorageManager;
import me.tayebyassine.homestead.utility.chunk.ProtectionMode;
import me.tayebyassine.homestead.utility.http.UpdateChecker;
import me.tayebyassine.homestead.utility.java.ListUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.plugin.IntegrationUtility;
import me.tayebyassine.homestead.utility.plugin.MapIcon;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Entry point of Homestead plugin.
 */
public class Homestead extends JavaPlugin {

    private static final String VERSION = "6.2.0.0";
    private static final boolean SNAPSHOT = false;
    private static final ReentrantLock STORING = new ReentrantLock();
    // After how many seconds a failed export is tried again, then at the interval. Guarded by STORING.
    private static final int[] RETRY_SECONDS = {10, 30};
    public static LandCache LAND_CACHE;
    public static MemberCache MEMBER_CACHE;
    public static BanCache BAN_CACHE;
    public static ChunkCache CHUNK_CACHE;
    public static LandIndexedChunkCache LAND_INDEXED_CHUNK_CACHE;
    public static PositionIndexedChunkCache POSITION_INDEXED_CHUNK_CACHE;
    public static InviteCache INVITE_CACHE;
    public static AuditLogCache AUDIT_LOG_CACHE;
    public static RateCache RATE_CACHE;
    public static WarsCache WAR_CACHE;
    public static SubsetAreasCache SUBSET_AREA_CACHE;
    public static LevelsCache LEVEL_CACHE;
    public static GroupCache GROUP_CACHE;
    public static MailCache MAILS_CACHE;
    public static AreaCache AREA_CACHE;
    public static volatile LandType CLAIM_TYPE = LandType.CHUNK;
    public static volatile Database DATABASE;
    public static Vault VAULT;
    /**
     * Whether the caches hold a complete import of lands, members and chunks. Safe to read on any thread.
     */
    public static volatile boolean landReady = false;
    private static Homestead INSTANCE;
    private static DiscordWebhookClient DISCORD_WEBHOOK;
    private static boolean IS_FOLIA = false;
    private static boolean IS_PAPER = false;
    private static long STARTED_AT;
    private static TaskHandle MOVE_CHECK_TASK;
    private final List<TaskHandle> periodicTasks = new ArrayList<>();
    private int failedExports = 0;

    /**
     * Returns the snowflake ID generator used for unique land, chunk, and subset-area identifiers.
     *
     * @return Snowflake ID generator used for unique land, chunk, and subset-area identifiers.
     */
    public static SnowflakeGenerator getSnowflake() {
        return SnowflakeHolder.INSTANCE;
    }

    /**
     * Returns the current plugin version string.
     *
     * @return Current plugin version string.
     */
    public static String getVersion() {
        return VERSION;
    }

    /**
     * Whether this build is a snapshot (pre-release) version.
     *
     * @return Whether this build is a snapshot (pre-release) version.
     */
    public static boolean isSnapshot() {
        return SNAPSHOT;
    }

    /**
     * Returns the singleton plugin instance.
     *
     * @return Singleton plugin instance.
     */
    public static Homestead getInstance() {
        return INSTANCE;
    }

    /**
     * Detect whether the server software is Folia by checking for the {@code RegionizedServer} class at
     * runtime.
     *
     * @return Whether the server software is Folia by checking for the {@code RegionizedServer} class at runtime.
     */
    public static boolean checkSoftwareIfFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Whether the server is running on Folia.
     *
     * @return Whether the server is running on Folia.
     */
    public static boolean isFolia() {
        return IS_FOLIA;
    }

    /**
     * Detect whether the server software is Paper by checking for the {@code Configuration} class at
     * runtime.
     *
     * @return Whether the server software is Paper by checking for the {@code Configuration} class at runtime.
     */
    public static boolean checkSoftwareIfPaper() {
        try {
            Class.forName("io.papermc.paper.configuration.Configuration");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Whether the server is running on Paper.
     *
     * @return Whether the server is running on Paper.
     */
    public static boolean isPaper() {
        return IS_PAPER;
    }

    /**
     * Fire an {@link APIEvent} synchronously and forward it to the Discord webhook if configured.
     *
     * @param event Event to handle.
     */
    public static void callEvent(APIEvent event) {
        Homestead.getInstance().runSyncTask(() -> Bukkit.getPluginManager().callEvent(event));

        if (DISCORD_WEBHOOK != null) {
            DISCORD_WEBHOOK.callEventDiscordWebhook(event);
        }
    }

    /**
     * Called when the plugin is enabled by the server.
     */
    public void onEnable() {
        Homestead.INSTANCE = this;
        Homestead.STARTED_AT = System.currentTimeMillis();

        Homestead.IS_FOLIA = checkSoftwareIfFolia();
        Homestead.IS_PAPER = checkSoftwareIfPaper();

        LoggerFactory.setLogBackendFactory(LogBackendType.NULL);

        new Logger();

        if (MinecraftVersion.isOlderThan(MinecraftVersion.V26_1) || MinecraftVersion.isNewerThan(MinecraftVersion.V26_4_1)) {
            Logger.warning("You are currently using an unsupported Minecraft version!");
            Logger.warning("Homestead will likely face some issues. Update the plugin as soon as possible!");
        }

        try {
            if (!getDataFolder().exists()) {
                if (!getDataFolder().mkdirs()) {
                    throw new IOException("Unable to create Bukkit data directory");
                }
            }
        } catch (IOException | SecurityException e) {
            endInstance(e);
            return;
        }

        saveDefaultConfig();

        try {
            Resources.load(this);
        } catch (Exception e) {
            endInstance(e);
            return;
        }

        Logger.debug("Debug mode is enabled.");

        Homestead.CLAIM_TYPE = getClaimType();

        Homestead.LAND_CACHE = new LandCache();
        Homestead.MEMBER_CACHE = new MemberCache();
        Homestead.BAN_CACHE = new BanCache();
        Homestead.CHUNK_CACHE = new ChunkCache();
        Homestead.LAND_INDEXED_CHUNK_CACHE = new LandIndexedChunkCache();
        Homestead.POSITION_INDEXED_CHUNK_CACHE = new PositionIndexedChunkCache();
        Homestead.INVITE_CACHE = new InviteCache();
        Homestead.AUDIT_LOG_CACHE = new AuditLogCache();
        Homestead.RATE_CACHE = new RateCache();
        Homestead.WAR_CACHE = new WarsCache();
        Homestead.SUBSET_AREA_CACHE = new SubsetAreasCache();
        Homestead.LEVEL_CACHE = new LevelsCache();
        Homestead.GROUP_CACHE = new GroupCache();
        Homestead.MAILS_CACHE = new MailCache();
        Homestead.AREA_CACHE = new AreaCache();

        try {
            final Driver provider = Driver.parse(Resources.<ConfigFile>get(ResourceType.Config).getDatabaseProvider());

            if (provider == null) {
                throw new IllegalStateException("Database provider not found.");
            }

            Homestead.DATABASE = Database.open(provider, null);
        } catch (Exception | Error e) {
            Logger.error("A critical database error occurred while starting up. The plugin will NOT be disabled.");
            Logger.error("The plugin will enter protection mode to keep all claims safe from griefing and land theft.");
            Logger.error(e);

            ProtectionMode.enableAutomatic();
            Homestead.DATABASE = null;
        }

        Database.lookForUnsavedFiles();

        if (!IntegrationUtility.isEnabled(IntegrationUtility.Integration.VAULT)) {
            Logger.error("Unable to start the plugin; \"Vault\" is required. Shutting down plugin instance...");

            endInstance();
            return;
        } else {
            Logger.info("Loading service providers with Vault... (Target: " + (isFolia() || Vault.isVaultUnlockedDetected() ? "VaultUnlocked" : "Legacy Vault") + ")");
        }

        if (isFolia() && !Vault.isVaultUnlockedDetected()) {
            Logger.error("Your server is running on Folia! Please use VaultUnlocked instead of Vault!");
            Logger.error("The original Vault plugin doesn't support Folia servers! Shutting down plugin...");

            endInstance();
            return;
        }

        Homestead.VAULT = new Vault(this);

        if (!Homestead.VAULT.setupEconomy()) {
            Logger.warning("No Economy service provider found.");
            Logger.warning("Any feature requiring an Economy service will be skipped.");
        } else {
            Logger.info("Loaded service provider: Economy [" + Homestead.VAULT.getEconomy().getName() + "]");
        }

        if (!Homestead.VAULT.setupPermissions()) {
            if (Limits.getLimitsMethod() == Limits.LimitMethod.GROUPS || Limits.getLimitsMethod() == Limits.LimitMethod.PERMISSIONS) {
                Logger.error("No Permissions service provider found.");
                Logger.error("You are using 'groups' or 'permissions' as a limit method, and a permission plugin is required for this feature to work.");
                Logger.error("Change the limit method in the limits.yml file. Shutting down plugin...");
                endInstance();
                return;
            } else {
                Logger.warning("No Permission service provider found.");
                Logger.warning("The plugin is using 'static' permissions; operator and non-operator.");
            }
        } else {
            Logger.info("Loaded service provider: Permissions [" + Homestead.VAULT.getPermissions().getPermissionsName() + "]");
        }

        StorageManager.init();

        if (Homestead.DATABASE != null && !Database.hasUnsavedFiles() && Resources.<LandsFile>get(ResourceType.Lands).isCleanStartupEnabled()) {
            Logger.info("Cleaning up corrupted data... This may take a while!");

            final int lands = LandManager.cleanupInvalidLands();
            final int subsetareas = SubsetAreaManager.cleanupInvalidSubsetAreas();
            final int wars = WarManager.cleanupInvalidWars();
            final int levels = LevelManager.cleanupInvalidLevels();

            final int bans = BanManager.cleanupInvalidBans();
            final int chunks = ChunkManager.cleanupInvalidChunks();
            final int invites = InviteManager.cleanupInvalidInvites();
            final int logs = LogManager.cleanupInvalidLogs();
            final int members = MemberManager.cleanupInvalidMembers();
            final int rates = RateManager.cleanupInvalidRatings();

            ChunkManager.cleanupOrphanedForceLoadedChunks();

            Logger.info("Done repairing corrupted data.");

            if (Resources.<ConfigFile>get(ResourceType.Config).isDebugEnabled()) {
                final String[] headers = {"Model", "Fixed/Removed"};

                final Object[][] data = {
                        {"Lands", lands},
                        {"Members", members},
                        {"Chunks", chunks},
                        {"Invites", invites},
                        {"Logs", logs},
                        {"Rates", rates},
                        {"Bans", bans},
                        {"Levels", levels},
                        {"Wars", wars},
                        {"SubsetAreas", subsetareas},
                };

                ListUtility.printTable(headers, data);
            }
        }

        ChunkManager.reregisterForceLoadedChunks();

        registerCommands();
        registerEvents();
        registerBrigadier();

        if (Resources.<ConfigFile>get(ResourceType.Config).isMetricsEnabled()) {
            new bStats(this);

            Logger.info("bStats metrics is enabled, anonymous data is being sent to the servers.");

            try {
                new FastStats(this);

                Logger.info("FastStats metrics is enabled, anonymous data is being sent to the servers.");
            } catch (Exception e) {
                Logger.error(e);
            }
        }

        runSyncTask(() -> {
            Logger.debug("Loading Copper Golem spawn locations... This may take a while.");

            for (World world : Bukkit.getWorlds()) {
                for (Entity entity : world.getEntities()) {
                    if (entity instanceof CopperGolem golem) {
                        CopperGolemTracker.recordSpawnLand(golem);
                    }
                }
            }

            Logger.debug("Done recording Copper Golems spawn locations.");
        });

        runSyncTask(() -> {
            final int removed = GlowEntityCleanup.sweepLoadedWorlds();

            if (removed > 0) {
                Logger.info("Removed " + removed + " leftover glowing border entities from a previous session.");
            }
        });

        Logger.info("Ready, took " + (System.currentTimeMillis() - STARTED_AT) + " ms to load.");

        if (Resources.<ConfigFile>get(ResourceType.Config).isDiscordEnabled()) {
            Logger.info("Initializing new Discord webhook client...");

            Homestead.DISCORD_WEBHOOK = new DiscordWebhookClient(Resources.<ConfigFile>get(ResourceType.Config).getDiscordWebhookURL());

            Logger.info("Discord webhook instance is ready.");
        }

        if (Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled() && Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled()) {
            if (DynamicMaps.isPl3xMapInstalled() || DynamicMaps.isSquaremapInstalled()) {
                runAsyncTask(() -> {
                    MapIcon.downloadAllIcons();
                    Logger.info("Successfully downloaded all icons!");
                });
            } else {
                Logger.warning("Cannot download land icons due to 'Pl3xMap' or 'Squaremap' plugins not being installed/enabled on the server.");
            }
        }

        startPeriodicTasks();

        registerExternalPlugins();

        // Copper golems interaction platform bridge for SpigotMC and Paper.
        // Since the event ItemTransportingEntityValidateTargetEvent only exists in the PaperMC API, we will need
        // to check if the class exists or not. If the class is found, then the plugin will use it. Otherwise, if
        // the class was not found, then the plugin will use a custom entity moving listener to capture Copper
        // golem locations.
        if (ItemTransportingEntityValidateTargetListener.isClassFound()) {
            registerEvent(new ItemTransportingEntityValidateTargetListener());
        } else {
            if (!isFolia()) {
                Homestead.MOVE_CHECK_TASK = new TaskHandle(Bukkit.getScheduler().runTaskTimer(this, () -> {
                    for (World world : Bukkit.getWorlds()) {
                        for (Entity entity : world.getEntities()) {
                            EntityProtectionHandler.onEntityMove(entity);
                        }
                    }
                }, 0L, 1L));
            }
        }
    }

    /**
     * Called when the plugin is disabled by the server.
     */
    public void onDisable() {
        Homestead.landReady = false;

        stopPeriodicTasks();

        ChunkGlowSpawner.shutdownAll();
        SelectedAreaGlowSpawner.shutdownAll();

        LandPass.awaitEnd();

        Logger.info("Saving storage...");

        StorageManager.saveAll();

        final boolean closed = Database.shutdown();

        if (Homestead.MOVE_CHECK_TASK != null) {
            Homestead.MOVE_CHECK_TASK.cancel();
        }

        Logger.info("Cleaning cache...");

        // A thread that is still busy with the database keeps its data.
        if (closed && Homestead.LEVEL_CACHE != null) {
            Database.clearCaches();
        }

        Logger.info("Cleaning sessions...");
        AutoClaimSession.SESSIONS.clear();
        ClaimFlySession.cleanupAll();
        MergeLandRequest.REQUESTS.clear();
        PrivateChatSession.SESSIONS.clear();
        SelectedLandSession.SESSIONS.clear();

        DelayedTeleport.cleanup();

        Logger.info("Homestead has been disabled.");
    }

    /* Stops all periodic tasks that are running. */
    private void stopPeriodicTasks() {
        for (TaskHandle task : periodicTasks) {
            task.cancel();
        }

        periodicTasks.clear();
    }

    /**
     * Restarts all periodic tasks with the current resource settings after a reload.
     */
    public void restartPeriodicTasks() {
        Logger.debug("Restarting periodic tasks...");

        startPeriodicTasks();

        Logger.debug("Periodic tasks restarted.");
    }

    /* Starts all periodic tasks using the current resource settings. */
    private void startPeriodicTasks() {
        stopPeriodicTasks();

        final int cacheInterval = Resources.<ConfigFile>get(ResourceType.Config).getCacheInterval();

        periodicTasks.add(runAsyncTimerTask(this::storeData, 10, cacheInterval));
        periodicTasks.add(runAsyncTimerTask(Database::lookForUnsavedFiles, 60));
        periodicTasks.add(runAsyncTimerTask(() -> LandPass.run(OwedMoney::payAll), 60));

        if (Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()) {
            periodicTasks.add(runAsyncTimerTask(() -> {
                Logger.debug("Updating web-rendering plugin markers...");

                DynamicMaps.trigger(this);

                Logger.debug("Updated " + LandManager.getAll().size() + " land markers.");
            }, Resources.<ConfigFile>get(ResourceType.Config).getDynamicMapsUpdateInterval()));
        }

        if (Homestead.VAULT.isEconomyReady() && Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
            periodicTasks.add(runAsyncTimerTask(MemberTaxes::trigger, 10));
        }

        if (Homestead.VAULT.isEconomyReady() && Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled()) {
            periodicTasks.add(runAsyncTimerTask(LandUpkeep::trigger, 10));
        }

        if (Homestead.VAULT.isEconomyReady() && Resources.<LandsFile>get(ResourceType.Lands).isRentingEnabled()) {
            periodicTasks.add(runAsyncTimerTask(LandRent::trigger, 10));
        }

        periodicTasks.add(runAsyncTimerTask(() -> {
            final UpdateChecker.FetchedUpdateData data = UpdateChecker.fetch();

            if (data.errored()) {
                Logger.error(Logger.PredefinedMessage.UPDATE_FETCH_FAILURE);
                return;
            }

            if (data.current().equals(data.latest())) {
                Logger.info(Logger.PredefinedMessage.UPDATE_LATEST);
            } else {
                Logger.warning(Logger.PredefinedMessage.UPDATE_FOUND);
            }
        }, 86400));
    }

    /**
     * Registers all plugin commands defined in {@code plugin.yml}.
     */
    private void registerCommands() {
        CommandRegistry.registerAll();
    }

    /**
     * Registers all Bukkit event listeners.
     */
    private void registerEvents() {
        registerEvent(new PlayerJoinListener());
        registerEvent(new PlayerEnterEndExitPortalListener());
        registerEvent(new DelayedTeleportListener());
        registerEvent(new EntityDeathListener());
        registerEvent(new BorderBreakListener());
        registerEvent(new PlayerDeathListener());
        registerEvent(new PlayerAutoClaimListener());
        registerEvent(new CustomSignsListener());
        registerEvent(new CommandsCooldownListener());
        registerEvent(new SelectionToolListener());
        registerEvent(new BlockProtectionHandler());
        registerEvent(new EntityProtectionHandler());
        registerEvent(new PlayerActionHandler());
        registerEvent(new InventoryProtectionHandler());
        registerEvent(new PlayerLandEnterAndExitListener());
        registerEvent(new PrivateLandChatListener());
        registerEvent(new SessionQuitListener());

        if (EntityPushListener.isClassFound()) {
            registerEvent(new EntityPushListener());
        }

        if (GlowEntityEntitiesLoadListener.isClassFound()) {
            registerEvent(new GlowEntityEntitiesLoadListener());
        }
    }

    /**
     * Registers a single Bukkit event listener.
     *
     * @param listener Event listener to register.
     */
    private void registerEvent(Listener listener) {
        try {
            getServer().getPluginManager().registerEvents(listener, this);
        } catch (Exception e) {
            Logger.error(e);
        }
    }

    /**
     * Registers Brigadier command completions and argument types via Commodore, if the server supports
     * Mojang Brigadier.
     */
    private void registerBrigadier() {
        try {
            if (CommodoreProvider.isSupported()) {
                final Commodore commodore = CommodoreProvider.getCommodore(this);
                new BrigadierCommands(commodore);
            } else {
                Logger.warning("Mojang Brigadier is not supported on this server software.");
            }
        } catch (NoClassDefFoundError e) {
            Logger.warning("Commodore/Brigadier classes not present. Skipping Brigadier command registration.");
        }
    }

    /**
     * Registers external plugin integrations (e.g.
     */
    public void registerExternalPlugins() {
        if (IntegrationUtility.isEnabled(IntegrationUtility.Integration.PAPI)) {
            final boolean registered = new PlaceholderAPI().register();

            if (!registered) {
                Logger.error("Failed to register hooks.");
            }
        }
    }

    /**
     * Runs a task on the land thread that owns the given player.
     *
     * @param player   Player whose land thread runs the task.
     * @param callable Task to run.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runPlayerTask(Player player, Runnable callable) {
        if (isFolia()) {
            return new TaskHandle(player.getScheduler().run(this, task -> callable.run(), null));
        }

        return new TaskHandle(Bukkit.getScheduler().runTask(this, callable));
    }

    /**
     * Runs a task on the land thread that owns the given player after a delay.
     *
     * @param player   Player whose land thread runs the task.
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runPlayerTaskLater(Player player, Runnable callable, int delay) {
        if (isFolia()) {
            final long delayTicks = delay * 20L;
            return new TaskHandle(player.getScheduler().runDelayed(this, task -> callable.run(), null, delayTicks));
        }

        final long delayTicks = delay * 20L;
        return new TaskHandle(Bukkit.getScheduler().runTaskLater(this, callable, delayTicks));
    }

    /**
     * Runs a repeating task on the land thread that owns the given player.
     *
     * @param player   Player whose land thread runs the task.
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @param period   Repeat period.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runPlayerTaskTimer(Player player, Runnable callable, long delay, long period) {
        if (isFolia()) {
            return new TaskHandle(player.getScheduler().runAtFixedRate(this, task -> callable.run(), null, delay, period));
        }

        return new TaskHandle(Bukkit.getScheduler().runTaskTimer(this, callable, delay, period));
    }

    /**
     * Runs a task synchronously on the main thread.
     *
     * @param callable Task to run.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runSyncTask(Runnable callable) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getGlobalRegionScheduler().run(this, task -> callable.run()));
        }

        return new TaskHandle(Bukkit.getScheduler().runTask(this, callable));
    }

    /**
     * Runs a task synchronously after a delay.
     *
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runSyncTaskLater(Runnable callable, int delay) {
        if (isFolia()) {
            final long delayTicks = delay * 20L;
            return new TaskHandle(Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> callable.run(), delayTicks));
        }

        final long delayTicks = delay * 20L;

        return new TaskHandle(Bukkit.getScheduler().runTaskLater(this, callable, delayTicks));
    }

    /**
     * Runs a repeating task synchronously with interval in ticks.
     *
     * @param callable Task to run.
     * @param ticks    Interval in ticks.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runSyncTimerTask(Runnable callable, long ticks) {
        if (isFolia()) {
            // Folia requires initial delay >= 1; global land scheduler uses ticks
            return new TaskHandle(Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, task -> callable.run(), 1L, ticks));
        }

        return new TaskHandle(Bukkit.getScheduler().runTaskTimer(this, callable, 0L, ticks));
    }

    /**
     * Runs a task asynchronously.
     *
     * @param callable Task to run.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runAsyncTask(Runnable callable) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getAsyncScheduler().runNow(this, task -> callable.run()));
        }

        return new TaskHandle(Bukkit.getScheduler().runTaskAsynchronously(this, callable));
    }

    /**
     * Runs a task asynchronously after a delay.
     *
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runAsyncTaskLater(Runnable callable, int delay) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getAsyncScheduler().runDelayed(this, task -> callable.run(), delay, TimeUnit.SECONDS));
        }

        final long delayTicks = delay * 20L;

        return new TaskHandle(Bukkit.getScheduler().runTaskLaterAsynchronously(this, callable, delayTicks));
    }

    /**
     * Runs a repeating task asynchronously with interval in seconds.
     *
     * @param callable Task to run.
     * @param interval Interval in seconds.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runAsyncTimerTask(Runnable callable, int interval) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getAsyncScheduler().runAtFixedRate(this, task -> callable.run(), 0, interval, TimeUnit.SECONDS));
        }

        final long intervalTicks = interval * 20L;

        return new TaskHandle(Bukkit.getScheduler().runTaskTimerAsynchronously(this, callable, 0L, intervalTicks));
    }

    /**
     * Runs a repeating task asynchronously with a delay and interval in seconds.
     *
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @param interval Interval in seconds.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runAsyncTimerTask(Runnable callable, int delay, int interval) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getAsyncScheduler().runAtFixedRate(this, task -> callable.run(), delay, interval, TimeUnit.SECONDS));
        }

        final long delayTicks = delay * 20L;
        final long intervalTicks = interval * 20L;

        return new TaskHandle(Bukkit.getScheduler().runTaskTimerAsynchronously(this, callable, delayTicks, intervalTicks));
    }

    /**
     * Runs a task on the land thread that owns the given location.
     *
     * @param location Target location.
     * @param callable Task to run.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runLocationTask(Location location, Runnable callable) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getRegionScheduler().run(this, location, task -> callable.run()));
        }

        return new TaskHandle(Bukkit.getScheduler().runTask(this, callable));
    }

    /**
     * Runs a repeating task on the land thread that owns the given location.
     *
     * @param location Target location.
     * @param callable Task to run.
     * @param delay    Delay before the task runs.
     * @param period   Repeat period.
     * @return Handle of the scheduled task.
     */
    public TaskHandle runLocationTaskTimer(Location location, Runnable callable, long delay, long period) {
        if (isFolia()) {
            return new TaskHandle(Bukkit.getRegionScheduler().runAtFixedRate(this, location, task -> callable.run(), delay, period));
        }

        return new TaskHandle(Bukkit.getScheduler().runTaskTimer(this, callable, delay, period));
    }

    /**
     * Returns a list of all offline players (including those who have never logged in).
     *
     * @return List of all offline players (including those who have never logged in).
     */
    public List<OfflinePlayer> getOfflinePlayersSync() {
        final OfflinePlayer[] offlinePlayers = Bukkit.getOfflinePlayers();

        return Arrays.asList(offlinePlayers);
    }

    /**
     * Returns a list of all currently online players.
     *
     * @return List of all currently online players.
     */
    public List<Player> getOnlinePlayersSync() {
        return new ArrayList<>(Bukkit.getOnlinePlayers());
    }

    /**
     * Returns the names of all offline players synchronously.
     *
     * @return Names of all offline players synchronously.
     */
    public List<String> getOfflinePlayerNamesSync() {
        return Homestead.getInstance().getOfflinePlayersSync().stream()
                .map(OfflinePlayer::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns the names of all currently online players synchronously.
     *
     * @return Names of all currently online players synchronously.
     */
    public List<String> getOnlinePlayerNamesSync() {
        return Homestead.getInstance().getOnlinePlayersSync().stream()
                .map(Player::getName)
                .collect(Collectors.toList());
    }

    /**
     * Look up an offline player by UUID, using a safe method that checks online players first, then the
     * offline cache.
     *
     * @param playerId UUID of the player.
     * @return Offline player, fetched synchronously.
     */
    public @Nullable OfflinePlayer getOfflinePlayerSync(UUID playerId) {
        final Player onlinePlayer = Bukkit.getPlayer(playerId);

        if (onlinePlayer != null) {
            return onlinePlayer;
        }

        final OfflinePlayer player = Bukkit.getOfflinePlayer(playerId);

        return player.getName() != null && (player.hasPlayedBefore() || player.isOnline()) ? player : null;
    }

    /**
     * Look up an offline player by name, using a safe method that checks online players, the cached player
     * list, and a full scan.
     *
     * @param playerName Name of the player.
     * @return Offline player, fetched synchronously.
     */
    public @Nullable OfflinePlayer getOfflinePlayerSync(String playerName) {
        final Player onlinePlayer = Bukkit.getPlayer(playerName);

        if (onlinePlayer != null) {
            return onlinePlayer;
        }

        final OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(playerName);

        if (cached != null) {
            return cached;
        }

        final OfflinePlayer player = Arrays.stream(Bukkit.getOfflinePlayers())
                .filter(offlinePlayer -> playerName.equals(offlinePlayer.getName()))
                .findFirst()
                .orElse(null);

        return player != null && player.getName() != null && (player.hasPlayedBefore() || player.isOnline()) ? player : null;
    }

    /**
     * Disable the plugin instance through the server's plugin manager.
     */
    public void endInstance() {
        getServer().getPluginManager().disablePlugin(this);
    }

    /**
     * Log the given throwable and then disable the plugin instance.
     *
     * @param e Throwable to log.
     */
    public void endInstance(Throwable e) {
        Logger.error(e);

        endInstance();
    }

    /**
     * Minecraft server versions supported by Homestead, ordered from oldest to newest.
     */
    public enum MinecraftVersion {
        VUNKNOWN("?", -1),
        V26_1("26.1", 0),
        V26_1_1("26.1.1", 1),
        V26_1_2("26.1.2", 2),
        V26_2("26.2", 3),
        V26_3("26.3", 4),
        V26_4("26.4", 5),
        V26_4_1("26.4.1", 6);

        private final String str;
        private final int index;

        MinecraftVersion(String str, int index) {
            this.str = str;
            this.index = index;
        }

        /**
         * Returns the version text, for example {@code "26.4"}.
         *
         * @return Version text.
         */
        public String getString() {
            return this.str;
        }

        private int getIndex() {
            return this.index;
        }

        /**
         * Returns the version of the running server, or {@link #VUNKNOWN} when the version is not listed.
         *
         * @return Version of the running server.
         */
        public static @NotNull MinecraftVersion getServerVersion() {
            for (MinecraftVersion version : MinecraftVersion.values()) {
                if (version.getString().equals(Bukkit.getMinecraftVersion())) {
                    return version;
                }
            }

            return VUNKNOWN;
        }

        /**
         * Checks whether the running server is newer than the given version.
         *
         * @param v Version to compare with.
         * @return Whether the running server is newer than the given version.
         */
        public static boolean isNewerThan(MinecraftVersion v) {
            if (v == VUNKNOWN) return false;

            return getServerVersion().getIndex() > v.getIndex();
        }

        /**
         * Checks whether the running server is the given version or newer.
         *
         * @param v Version to compare with.
         * @return Whether the running server is the given version or newer.
         */
        public static boolean isExactOrNewerThan(MinecraftVersion v) {
            if (v == VUNKNOWN) return false;

            return getServerVersion().getIndex() >= v.getIndex();
        }

        /**
         * Checks whether the running server is older than the given version.
         *
         * @param v Version to compare with.
         * @return Whether the running server is older than the given version.
         */
        public static boolean isOlderThan(MinecraftVersion v) {
            if (v == VUNKNOWN) return false;

            return getServerVersion().getIndex() < v.getIndex();
        }

        /**
         * Checks whether the running server is the given version or older.
         *
         * @param v Version to compare with.
         * @return Whether the running server is the given version or older.
         */
        public static boolean isExactOrOlderThan(MinecraftVersion v) {
            if (v == VUNKNOWN) return false;

            return getServerVersion().getIndex() <= v.getIndex();
        }
    }

    /**
     * One run of the export timer. A run that starts while another one is still
     * busy is skipped.
     */
    private void storeData() {
        if (!isEnabled() || !STORING.tryLock()) {
            return;
        }

        try {
            if (Homestead.DATABASE == null) {
                tryReconnectDatabase();
                return;
            }

            try {
                Homestead.DATABASE.exportFromCache();
                ProtectionMode.clearManualOverride();

                Database.setExportFailing(false);
                failedExports = 0;
                ProtectionMode.endAutomatic();
            } catch (Exception | Error e) {
                // The plugin was disabled while this run was waiting.
                if (!isEnabled()) {
                    return;
                }

                Logger.error("A critical database error occurred while exporting data. The plugin will NOT be disabled.");
                Logger.error("The plugin will enter protection mode to keep all claims safe from griefing and land theft.");
                Logger.error(e);

                Database.setExportFailing(true);
                ProtectionMode.enable();
                tryReconnectDatabase();

                // Players can change nothing now: not only at the next run of the timer.
                if (failedExports < RETRY_SECONDS.length) {
                    runAsyncTaskLater(this::storeData, RETRY_SECONDS[failedExports++]);
                }
            }
        } finally {
            STORING.unlock();
        }
    }

    /**
     * Attempt to (re)establish the database connection.
     *
     * <p>If the data was never imported, it is imported now and protection mode ends; otherwise the caches are
     * kept and protection mode stays on until the next good export.</p>
     */
    private void tryReconnectDatabase() {
        try {
            final Driver provider = Driver.parse(Resources.<ConfigFile>get(ResourceType.Config).getDatabaseProvider());

            if (provider == null) {
                Logger.error("Unable to reconnect: database provider not found in config.");
                return;
            }

            final boolean firstImport = Database.reconnect(provider);

            Logger.info("Database connection re-established successfully.");

            if (firstImport) {
                runSyncTask(ChunkManager::reregisterForceLoadedChunks);
                ProtectionMode.endAutomatic();
            }
        } catch (Exception e) {
            Logger.error("Unable to re-establish the database connection. The plugin will remain in protection mode and retry on the next cycle.");
        }
    }

    /* Reads the claim type from config.yml. An unknown value uses 'chunks'. */
    private static LandType getClaimType() {
        final String value = Resources.<ConfigFile>get(ResourceType.Config).getString("claim-type", "chunks").trim().toLowerCase(Locale.ROOT);

        return switch (value) {
            case "area" -> LandType.AREA;
            case "chunks" -> LandType.CHUNK;
            default -> {
                Logger.warning("Unknown claim-type '" + value + "' in config.yml. Using 'chunks'.");
                yield LandType.CHUNK;
            }
        };
    }

    /* Lazily creates the shared snowflake generator. */
    private static class SnowflakeHolder {
        static final SnowflakeGenerator INSTANCE = new SnowflakeGenerator();
    }
}
