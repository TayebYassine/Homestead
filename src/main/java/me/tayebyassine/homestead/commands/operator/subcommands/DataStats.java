package me.tayebyassine.homestead.commands.operator.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.managers.*;
import org.bukkit.Bukkit;

import java.util.Arrays;

/**
 * Builds the "property / value" tables printed by the admin sub-commands, so that the underlying data
 * summary is defined in a single place.
 */
public final class DataStats {

    /* Creates a new DataStats instance. */
    private DataStats() {
    }

    /**
     * Returns rows describing the server software and the plugin's database status.
     */
    public static Object[][] infoRows() {
        final Database database = Homestead.DATABASE;
        final long databaseLatency = database == null ? -1 : database.getLatency();
        final long cacheLatency = Database.getCacheLatency();

        return new Object[][]{
                {"Software", Bukkit.getName()},
                {"Version", Bukkit.getVersion()},
                {"Players", Bukkit.getOnlinePlayers().size()},
                {"Homestead", "v" + Homestead.getVersion()},
                {"Database Provider", database == null ? "none" : database.getProvider().toString()},
                {"Database Latency", database == null ? "not connected" : databaseLatency + " ms (" + getLatencyStatus(databaseLatency) + ")"},
                {"Cache Latency", cacheLatency + " ms (" + getLatencyStatus(cacheLatency) + ")"},
        };
    }

    /**
     * Returns rows describing the amount of data stored for each model.
     */
    public static Object[][] dataRows() {
        return new Object[][]{
                {"Lands", LandManager.getLandCount()},
                {"Members", MemberManager.getMemberCount()},
                {"Chunks", ChunkManager.getChunkCount()},
                {"Invites", InviteManager.getInviteCount()},
                {"Logs", LogManager.getLogCount()},
                {"Rates", RateManager.getRateCount()},
                {"Bans", BanManager.getBanCount()},
                {"Levels", LevelManager.getLevelCount()},
                {"Wars", WarManager.getWarCount()},
                {"SubsetAreas", SubsetAreaManager.getSubsetAreaCount()},
        };
    }

    /**
     * Concatenates multiple row sections into a single two-column table.
     */
    public static Object[][] combine(Object[][]... sections) {
        final int totalRows = Arrays.stream(sections).mapToInt(section -> section.length).sum();

        final Object[][] combined = new Object[totalRows][2];
        int index = 0;

        for (Object[][] section : sections) {
            for (Object[] row : section) {
                combined[index++] = row;
            }
        }

        return combined;
    }

    /* Returns the latency status. */
    private static String getLatencyStatus(long latencyMs) {
        if (latencyMs < 50) {
            return "Excellent";
        }

        if (latencyMs < 250) {
            return "Good";
        }

        if (latencyMs < 500) {
            return "Bad";
        }

        if (latencyMs < 1000) {
            return "Very Bad";
        }

        return "Unusable";
    }
}



