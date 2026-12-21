package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionLog;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages {@link RegionLog}.
 */
public final class LogManager {
    private LogManager() {
        throw new AssertionError("Uninstantiable class");
    }


    /**
     * Adds a new log to a region.
     */
    public static void addLog(Region region, String author, String message) {
        addLog(region.getUniqueId(), author, message);
    }

    /**
     * Adds a new log to a region.
     */
    public static void addLog(long regionId, String author, String message) {
        RegionLog log = new RegionLog(regionId, author, message);
        Homestead.LOG_CACHE.putOrUpdate(log);
    }

    /**
     * Adds a new log to a region using a predefined log template.
     */
    public static void addLog(Region region, @Nullable OfflinePlayer player, PredefinedLog log, Object... data) {
        addLog(region.getUniqueId(), player, log, data);
    }

    /**
     * Adds a new log to a region using a predefined log template.
     */
    public static void addLog(long regionId, @Nullable OfflinePlayer player, PredefinedLog log, Object... data) {
        String message = Resources.<LanguageFile>get(ResourceType.Language).getLogMessage(String.valueOf(log.id));

        if (log.args == data.length) {
            for (int i = 0; i < log.args; i++) {
                message = Formatter.applyPlaceholders(message, new Placeholder()
                        .add("{" + i + "}", data[i])
                );
            }
        }

        String author = player != null ? player.getName() : Resources.<LanguageFile>get(ResourceType.Language).getCommonVariable("log-author");

        addLog(regionId, author, message);
    }

    /**
     * Retrieves a specific log by its unique ID.
     */
    public static RegionLog getLog(long logId) {
        return Homestead.LOG_CACHE.get(logId);
    }

    /**
     * Returns a list of logs from a region, sorted newest first.
     */
    public static List<RegionLog> getLogs(Region region) {
        return getLogs(region.getUniqueId());
    }

    /**
     * Returns a list of logs from a region, sorted newest first.
     */
    public static List<RegionLog> getLogs(long regionId) {
        return Homestead.LOG_CACHE.getAll().stream()
                .filter(l -> l.getRegionId() == regionId)
                .sorted(Comparator.comparingLong(RegionLog::getSentAt).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of logs in the server.
     */
    public static int getLogCount() {
        return Homestead.LOG_CACHE.getAll().size();
    }

    /**
     * Returns the total number of logs in a region.
     */
    public static int getLogCount(Region region) {
        return getLogCount(region.getUniqueId());
    }

    /**
     * Returns the total number of logs in a region.
     */
    public static int getLogCount(long regionId) {
        return (int) Homestead.LOG_CACHE.getAll().stream()
                .filter(l -> l.getRegionId() == regionId)
                .count();
    }

    /**
     * Returns the oldest log in a region.
     */
    public static RegionLog getOldestLog(Region region) {
        return getOldestLog(region.getUniqueId());
    }

    /**
     * Returns the oldest log in a region.
     */
    public static RegionLog getOldestLog(long regionId) {
        return getLogs(regionId).stream()
                .min(Comparator.comparingLong(RegionLog::getSentAt))
                .orElse(null);
    }

    /**
     * Returns the most recent log in a region.
     */
    public static RegionLog getLatestLog(Region region) {
        return getLatestLog(region.getUniqueId());
    }

    /**
     * Returns the most recent log in a region.
     */
    public static RegionLog getLatestLog(long regionId) {
        return getLogs(regionId).stream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns logs from a specific author in a region.
     */
    public static List<RegionLog> getLogsByAuthor(Region region, String author) {
        return getLogsByAuthor(region.getUniqueId(), author);
    }

    /**
     * Returns logs from a specific author in a region.
     */
    public static List<RegionLog> getLogsByAuthor(long regionId, String author) {
        return getLogs(regionId).stream()
                .filter(l -> l.getAuthor().equalsIgnoreCase(author))
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent before a specific timestamp.
     */
    public static List<RegionLog> getLogsBefore(Region region, long timestamp) {
        return getLogsBefore(region.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent before a specific timestamp.
     */
    public static List<RegionLog> getLogsBefore(long regionId, long timestamp) {
        return getLogs(regionId).stream()
                .filter(l -> l.getSentAt() < timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent after a specific timestamp.
     */
    public static List<RegionLog> getLogsAfter(Region region, long timestamp) {
        return getLogsAfter(region.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent after a specific timestamp.
     */
    public static List<RegionLog> getLogsAfter(long regionId, long timestamp) {
        return getLogs(regionId).stream()
                .filter(l -> l.getSentAt() > timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns only unread logs from a region.
     */
    public static List<RegionLog> getUnreadLogs(Region region) {
        return getUnreadLogs(region.getUniqueId());
    }

    /**
     * Returns only unread logs from a region.
     */
    public static List<RegionLog> getUnreadLogs(long regionId) {
        return getLogs(regionId).stream()
                .filter(l -> !l.isRead())
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of unread logs in a region.
     */
    public static int getUnreadCount(Region region) {
        return getUnreadCount(region.getUniqueId());
    }

    /**
     * Returns the number of unread logs in a region.
     */
    public static int getUnreadCount(long regionId) {
        return (int) getLogs(regionId).stream()
                .filter(l -> !l.isRead())
                .count();
    }

    /**
     * Checks if a region has any unread logs.
     */
    public static boolean hasUnreadLogs(Region region) {
        return hasUnreadLogs(region.getUniqueId());
    }

    /**
     * Checks if a region has any unread logs.
     */
    public static boolean hasUnreadLogs(long regionId) {
        return getUnreadCount(regionId) > 0;
    }

    /**
     * Marks a specific log as read.
     */
    public static boolean markAsRead(long logId) {
        RegionLog log = getLog(logId);
        if (log == null) return false;
        log.setRead(true);
        return true;
    }

    /**
     * Marks a specific log as unread.
     */
    public static boolean markAsUnread(long logId) {
        RegionLog log = getLog(logId);
        if (log == null) return false;
        log.setRead(false);
        return true;
    }

    /**
     * Mark all logs as read.
     */
    public static void markAllAsRead(Region region) {
        markAllAsRead(region.getUniqueId());
    }

    /**
     * Mark all logs as read.
     */
    public static void markAllAsRead(long regionId) {
        getLogs(regionId).forEach(l -> l.setRead(true));
    }

    /**
     * Mark all logs as unread.
     */
    public static void markAllAsUnread(Region region) {
        markAllAsUnread(region.getUniqueId());
    }

    /**
     * Mark all logs as unread.
     */
    public static void markAllAsUnread(long regionId) {
        getLogs(regionId).forEach(l -> l.setRead(false));
    }

    /**
     * Deletes a log.
     */
    public static void deleteLog(RegionLog log) {
        deleteLog(log.getUniqueId());
    }

    /**
     * Deletes a log.
     */
    public static void deleteLog(long logId) {
        Homestead.LOG_CACHE.remove(logId);
    }

    /**
     * Deletes all logs from a region.
     */
    public static void deleteLogsOfRegion(Region region) {
        deleteLogsOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all logs from a region.
     */
    public static void deleteLogsOfRegion(long regionId) {
        for (RegionLog log : getLogs(regionId)) {
            deleteLog(log.getUniqueId());
        }
    }

    /**
     * Deletes all read logs from a region.
     */
    public static int deleteReadLogs(Region region) {
        return deleteReadLogs(region.getUniqueId());
    }

    /**
     * Deletes all read logs from a region.
     */
    public static int deleteReadLogs(long regionId) {
        List<Long> toRemove = getLogs(regionId).stream()
                .filter(RegionLog::isRead)
                .map(RegionLog::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all logs older than the specified timestamp.
     */
    public static int deleteLogsOlderThan(long timestamp) {
        List<Long> toRemove = Homestead.LOG_CACHE.getAll().stream()
                .filter(l -> l.getSentAt() < timestamp)
                .map(RegionLog::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every log in the cache.
     */
    public static int deleteAllLogs() {
        List<Long> ids = Homestead.LOG_CACHE.getAll().stream()
                .map(RegionLog::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteLog(id);
        }
        return ids.size();
    }

    /**
     * Removes all logs with invalid references: - Regions that no longer exist.
     */
    public static int cleanupInvalidLogs() {
        List<Long> toRemove = new ArrayList<>();

        for (RegionLog log : Homestead.LOG_CACHE.getAll()) {
            boolean invalidRegion = log.getRegion() == null;

            if (invalidRegion) {
                toRemove.add(log.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /* Built in region log actions. */
    public enum PredefinedLog {
        UPDATE_REGION_NAME(0, 1),
        UPDATE_REGION_DISPLAYNAME(1, 1),
        UPDATE_REGION_DESCRIPTION(2, 1),
        BAN_PLAYER(3, 1),
        UNBAN_PLAYER(4, 1),
        INVITE_PLAYER(5, 1),
        UNTRUST_PLAYER(6, 1),
        ADD_PLAYER_SUBAREA(7, 2),
        REMOVE_PLAYER_SUBAREA(8, 2),
        UPDATE_FLAG_STATE(9, 3),
        CLAIM_CHUNK(10, 0),
        UNCLAIM_CHUNK(11, 0),
        PURGE_BANS(12, 0),
        UPDATE_WEATHER(13, 1),
        UPDATE_TIME(14, 1),
        UPDATE_REGION_SPAWN(15, 0),
        CREATE_SUBAREA(16, 0),
        DELETE_SUBAREA(17, 0),
        PURGE_INVITES(18, 0),
        JOIN_REGION(19, 0);

        public final int id;
        public final int args;

        /* Creates a new PredefinedLog instance. */
        PredefinedLog(int id, int args) {
            this.id = id;
            this.args = args;
        }
    }
}
