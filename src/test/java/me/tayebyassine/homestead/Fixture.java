package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.cache.*;
import me.tayebyassine.homestead.resources.ResourceFile;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.*;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Empty caches and a server without any world, so that the managers run without a real server.
 */
public final class Fixture {

    private static final Server SERVER = Mockito.mock(Server.class, Mockito.RETURNS_DEEP_STUBS);

    private static final java.io.File FOLDER = folder();

    private static Homestead plugin;

    private Fixture() {
    }

    public static Server reset() {
        Mockito.reset(SERVER);
        Mockito.when(SERVER.getLogger()).thenReturn(Logger.getLogger("test"));
        Mockito.when(SERVER.getWorld(Mockito.any(UUID.class))).thenReturn(null);
        Mockito.when(SERVER.getPlayer(Mockito.any(UUID.class))).thenReturn(null);

        if (Bukkit.getServer() == null) {
            try {
                Field server = Bukkit.class.getDeclaredField("server");
                server.setAccessible(true);
                server.set(null, SERVER);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        // The models keep the first instance they saw.
        if (plugin == null) plugin = Mockito.mock(Homestead.class);
        Mockito.reset(plugin);
        Mockito.when(plugin.getName()).thenReturn("homestead");
        Mockito.when(plugin.namespace()).thenReturn("homestead");
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        Mockito.when(SERVER.isPrimaryThread()).thenReturn(true);
        Mockito.when(SERVER.getOnlinePlayers()).thenReturn(java.util.List.of());
        Mockito.doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(plugin).runSyncTask(Mockito.any());
        Mockito.doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(plugin).runPlayerTask(Mockito.any(), Mockito.any());
        try {
            Field instance = Homestead.class.getDeclaredField("INSTANCE");
            instance.setAccessible(true);
            instance.set(null, plugin);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        Homestead.VAULT = Mockito.mock(me.tayebyassine.homestead.integrations.Vault.class);
        Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(true);

        resource(ResourceType.Config, ConfigFile.class);
        resource(ResourceType.Language, LanguageFile.class);
        resource(ResourceType.Menus, MenusFile.class);
        resource(ResourceType.Flags, FlagsFile.class);
        resource(ResourceType.Levels, LevelsFile.class);
        resource(ResourceType.Limits, LimitsFile.class);
        resource(ResourceType.Regions, RegionsFile.class);

        Homestead.LAND_CACHE = new LandCache();
        Homestead.LAND_MEMBER_CACHE = new LandMemberCache();
        Homestead.LAND_BAN_CACHE = new LandBanCache();
        Homestead.LAND_CHUNK_CACHE = new LandChunkCache();
        Homestead.LAND_INDEXED_CHUNK_CACHE = new LandIndexedChunkCache();
        Homestead.POSITION_INDEXED_CHUNK_CACHE = new PositionIndexedChunkCache();
        Homestead.LAND_INVITE_CACHE = new LandInviteCache();
        Homestead.AUDIT_LOGS_CACHE = new AuditLogsCache();
        Homestead.LAND_RATE_CACHE = new LandRateCache();
        Homestead.WAR_CACHE = new WarsCache();
        Homestead.SUBSET_AREA_CACHE = new SubsetAreasCache();
        Homestead.LEVEL_CACHE = new LevelsCache();
        Homestead.GROUP_CACHE = new GroupCache();
        Homestead.MAILS_CACHE = new MailsCache();
        Homestead.LAND_AREA_CACHE = new LandAreaCache();

        imported(true);
        unsavedFiles(false);
        Mockito.when(plugin.getDataFolder()).thenReturn(FOLDER);
        nothingOwed();
        me.tayebyassine.homestead.database.Database.setExportFailing(false);

        return SERVER;
    }

    private static java.io.File folder() {
        try {
            java.io.File folder = java.nio.file.Files.createTempDirectory("homestead").toFile();
            folder.deleteOnExit();
            new java.io.File(folder, "owed.yml").deleteOnExit();
            return folder;
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Without reading the file of another test. */
    private static void nothingOwed() {
        try {
            Field field = Class.forName("me.tayebyassine.homestead.util.minecraft.players.OwedMoney").getDeclaredField("owed");
            field.setAccessible(true);
            field.set(null, new org.bukkit.configuration.file.YamlConfiguration());
        } catch (ClassNotFoundException e) {
            // Nothing is kept.
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static void unsavedFiles(boolean value) {
        try {
            Field field = Class.forName("me.tayebyassine.homestead.database.Database").getDeclaredField("unsavedFiles");
            field.setAccessible(true);
            field.set(null, value);
        } catch (NoSuchFieldException e) {
            // Nothing to set without the files.
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Set whether the caches count as completely imported, without a database. */
    public static void imported(boolean value) {
        try {
            Field field = Class.forName("me.tayebyassine.homestead.database.Database").getDeclaredField("imported");
            field.setAccessible(true);
            field.set(null, value);
        } catch (NoSuchFieldException e) {
            // Nothing to set without the import check.
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends ResourceFile> void resource(ResourceType type, Class<T> file) {
        try {
            Field registry = Resources.class.getDeclaredField("REGISTRY");
            registry.setAccessible(true);
            ((Map<ResourceType, ResourceFile>) registry.get(null)).put(type, Mockito.mock(file));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static World world(UUID id) {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(id);
        Mockito.when(SERVER.getWorld(id)).thenReturn(world);
        return world;
    }
}
