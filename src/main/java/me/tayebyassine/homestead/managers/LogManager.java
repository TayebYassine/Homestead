package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.AuditLogs;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages {@link AuditLogs}.
 */
public final class LogManager {
    private LogManager() {
        throw new AssertionError("Uninstantiable class");
    }


    /**
     * Adds a new log to a region.
     *
     * @param region the region
     * @param author the author
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void addLog(@NotNull Land region, @NotNull String author, @NotNull String message) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        addLog(region.getUniqueId(), author, message);
    }

    /**
     * Adds a new log to a region.
     *
     * @param landId the region id
     * @param author the author
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void addLog(long landId, @NotNull String author, @NotNull String message) {
        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        AuditLogs log = new AuditLogs(landId, author, message);
        Homestead.AUDIT_LOGS_CACHE.putOrUpdate(log);
    }

    /**
     * Adds a new log to a region using a predefined log template.
     *
     * @param region the region
     * @param player the player
     * @param log the log
     * @param data the data
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void addLog(@NotNull Land region, @Nullable OfflinePlayer player, @NotNull PredefinedLog log, @NotNull Object... data) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (log == null) {
            throw new IllegalArgumentException("Parameter 'log' must not be null.");
        }

        if (data == null) {
            throw new IllegalArgumentException("Parameter 'data' must not be null.");
        }

        addLog(region.getUniqueId(), player, log, data);
    }

    /**
     * Adds a new log to a region using a predefined log template.
     *
     * @param landId the region id
     * @param player the player
     * @param log the log
     * @param data the data
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void addLog(long landId, @Nullable OfflinePlayer player, @NotNull PredefinedLog log, @NotNull Object... data) {
        if (log == null) {
            throw new IllegalArgumentException("Parameter 'log' must not be null.");
        }

        if (data == null) {
            throw new IllegalArgumentException("Parameter 'data' must not be null.");
        }

        String message = Resources.<LanguageFile>get(ResourceType.Language).getLogMessage(String.valueOf(log.id));

        if (log.args == data.length) {
            for (int i = 0; i < log.args; i++) {
                message = Formatter.applyPlaceholders(message, new Placeholder()
                        .add("{" + i + "}", data[i])
                );
            }
        }

        String author = player != null ? player.getName() : Resources.<LanguageFile>get(ResourceType.Language).getCommonVariable("log-author");

        addLog(landId, author, message);
    }

    /**
     * Retrieves a specific log by its unique ID.
     *
     * @param logId the log id
     * @return the log
     */
    public static AuditLogs getLog(long logId) {
        return Homestead.AUDIT_LOGS_CACHE.get(logId);
    }

    /**
     * Returns a list of logs from a region, sorted newest first.
     *
     * @param region the region
     * @return the logs
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getLogs(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLogs(region.getUniqueId());
    }

    /**
     * Returns a list of logs from a region, sorted newest first.
     *
     * @param landId the region id
     * @return the logs
     */
    public static List<AuditLogs> getLogs(long landId) {
        return Homestead.AUDIT_LOGS_CACHE.getAll().stream()
                .filter(l -> l.getLandId() == landId)
                .sorted(Comparator.comparingLong(AuditLogs::getSentAt).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of logs in the server.
     *
     * @return the log count
     */
    public static int getLogCount() {
        return Homestead.AUDIT_LOGS_CACHE.getAll().size();
    }

    /**
     * Returns the total number of logs in a region.
     *
     * @param region the region
     * @return the log count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getLogCount(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLogCount(region.getUniqueId());
    }

    /**
     * Returns the total number of logs in a region.
     *
     * @param landId the region id
     * @return the log count
     */
    public static int getLogCount(long landId) {
        return (int) Homestead.AUDIT_LOGS_CACHE.getAll().stream()
                .filter(l -> l.getLandId() == landId)
                .count();
    }

    /**
     * Returns the oldest log in a region.
     *
     * @param region the region
     * @return the oldest log
     * @throws IllegalArgumentException if a parameter is null
     */
    public static AuditLogs getOldestLog(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getOldestLog(region.getUniqueId());
    }

    /**
     * Returns the oldest log in a region.
     *
     * @param landId the region id
     * @return the oldest log
     */
    public static AuditLogs getOldestLog(long landId) {
        return getLogs(landId).stream()
                .min(Comparator.comparingLong(AuditLogs::getSentAt))
                .orElse(null);
    }

    /**
     * Returns the most recent log in a region.
     *
     * @param region the region
     * @return the latest log
     * @throws IllegalArgumentException if a parameter is null
     */
    public static AuditLogs getLatestLog(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLatestLog(region.getUniqueId());
    }

    /**
     * Returns the most recent log in a region.
     *
     * @param landId the region id
     * @return the latest log
     */
    public static AuditLogs getLatestLog(long landId) {
        return getLogs(landId).stream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns logs from a specific author in a region.
     *
     * @param region the region
     * @param author the author
     * @return the logs by author
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getLogsByAuthor(@NotNull Land region, @NotNull String author) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        return getLogsByAuthor(region.getUniqueId(), author);
    }

    /**
     * Returns logs from a specific author in a region.
     *
     * @param landId the region id
     * @param author the author
     * @return the logs by author
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getLogsByAuthor(long landId, @NotNull String author) {
        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        return getLogs(landId).stream()
                .filter(l -> l.getAuthor().equalsIgnoreCase(author))
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent before a specific timestamp.
     *
     * @param region the region
     * @param timestamp the timestamp
     * @return the logs before
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getLogsBefore(@NotNull Land region, long timestamp) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLogsBefore(region.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent before a specific timestamp.
     *
     * @param landId the region id
     * @param timestamp the timestamp
     * @return the logs before
     */
    public static List<AuditLogs> getLogsBefore(long landId, long timestamp) {
        return getLogs(landId).stream()
                .filter(l -> l.getSentAt() < timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent after a specific timestamp.
     *
     * @param region the region
     * @param timestamp the timestamp
     * @return the logs after
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getLogsAfter(@NotNull Land region, long timestamp) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getLogsAfter(region.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent after a specific timestamp.
     *
     * @param landId the region id
     * @param timestamp the timestamp
     * @return the logs after
     */
    public static List<AuditLogs> getLogsAfter(long landId, long timestamp) {
        return getLogs(landId).stream()
                .filter(l -> l.getSentAt() > timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns only unread logs from a region.
     *
     * @param region the region
     * @return the unread logs
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<AuditLogs> getUnreadLogs(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getUnreadLogs(region.getUniqueId());
    }

    /**
     * Returns only unread logs from a region.
     *
     * @param landId the region id
     * @return the unread logs
     */
    public static List<AuditLogs> getUnreadLogs(long landId) {
        return getLogs(landId).stream()
                .filter(l -> !l.isRead())
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of unread logs in a region.
     *
     * @param region the region
     * @return the unread count
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getUnreadCount(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return getUnreadCount(region.getUniqueId());
    }

    /**
     * Returns the number of unread logs in a region.
     *
     * @param landId the region id
     * @return the unread count
     */
    public static int getUnreadCount(long landId) {
        return (int) getLogs(landId).stream()
                .filter(l -> !l.isRead())
                .count();
    }

    /**
     * Checks if a region has any unread logs.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean hasUnreadLogs(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return hasUnreadLogs(region.getUniqueId());
    }

    /**
     * Checks if a region has any unread logs.
     *
     * @param landId the region id
     * @return the result
     */
    public static boolean hasUnreadLogs(long landId) {
        return getUnreadCount(landId) > 0;
    }

    /**
     * Marks a specific log as read.
     *
     * @param logId the log id
     * @return the result
     */
    public static boolean markAsRead(long logId) {
        AuditLogs log = getLog(logId);
        if (log == null) return false;
        log.setRead(true);
        return true;
    }

    /**
     * Marks a specific log as unread.
     *
     * @param logId the log id
     * @return the result
     */
    public static boolean markAsUnread(long logId) {
        AuditLogs log = getLog(logId);
        if (log == null) return false;
        log.setRead(false);
        return true;
    }

    /**
     * Mark all logs as read.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void markAllAsRead(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        markAllAsRead(region.getUniqueId());
    }

    /**
     * Mark all logs as read.
     *
     * @param landId the region id
     */
    public static void markAllAsRead(long landId) {
        getLogs(landId).forEach(l -> l.setRead(true));
    }

    /**
     * Mark all logs as unread.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void markAllAsUnread(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        markAllAsUnread(region.getUniqueId());
    }

    /**
     * Mark all logs as unread.
     *
     * @param landId the region id
     */
    public static void markAllAsUnread(long landId) {
        getLogs(landId).forEach(l -> l.setRead(false));
    }

    /**
     * Deletes a log.
     *
     * @param log the log
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteLog(@NotNull AuditLogs log) {
        if (log == null) {
            throw new IllegalArgumentException("Parameter 'log' must not be null.");
        }

        deleteLog(log.getUniqueId());
    }

    /**
     * Deletes a log.
     *
     * @param logId the log id
     */
    public static void deleteLog(long logId) {
        Homestead.AUDIT_LOGS_CACHE.remove(logId);
    }

    /**
     * Deletes all logs from a region.
     *
     * @param region the region
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void deleteLogsOfRegion(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        deleteLogsOfRegion(region.getUniqueId());
    }

    /**
     * Deletes all logs from a region.
     *
     * @param landId the region id
     */
    public static void deleteLogsOfRegion(long landId) {
        for (AuditLogs log : getLogs(landId)) {
            deleteLog(log.getUniqueId());
        }
    }

    /**
     * Deletes all read logs from a region.
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int deleteReadLogs(@NotNull Land region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return deleteReadLogs(region.getUniqueId());
    }

    /**
     * Deletes all read logs from a region.
     *
     * @param landId the region id
     * @return the result
     */
    public static int deleteReadLogs(long landId) {
        List<Long> toRemove = getLogs(landId).stream()
                .filter(AuditLogs::isRead)
                .map(AuditLogs::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all logs older than the specified timestamp.
     *
     * @param timestamp the timestamp
     * @return the result
     */
    public static int deleteLogsOlderThan(long timestamp) {
        List<Long> toRemove = Homestead.AUDIT_LOGS_CACHE.getAll().stream()
                .filter(l -> l.getSentAt() < timestamp)
                .map(AuditLogs::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every log in the cache.
     *
     * @return the result
     */
    public static int deleteAllLogs() {
        List<Long> ids = Homestead.AUDIT_LOGS_CACHE.getAll().stream()
                .map(AuditLogs::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteLog(id);
        }
        return ids.size();
    }

    /**
     * Removes all logs with invalid references: - Regions that no longer exist.
     *
     * @return the result
     */
    public static int cleanupInvalidLogs() {
        List<Long> toRemove = new ArrayList<>();

        for (AuditLogs log : Homestead.AUDIT_LOGS_CACHE.getAll()) {
            boolean invalidRegion = log.getLand() == null;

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
