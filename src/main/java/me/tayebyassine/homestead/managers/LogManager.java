package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.AuditLog;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages {@link AuditLog}.
 */
public final class LogManager {
    private LogManager() {
        throw new AssertionError("Uninstantiable class");
    }


    /**
     * Adds a new log to a land.
     *
     * @param land Target land.
     * @param author Name of the author.
     * @param message Message text.
     */
    public static void addLog(@NotNull Land land, @NotNull String author, @NotNull String message) {
        addLog(land.getUniqueId(), author, message);
    }

    /**
     * Adds a new log to a land.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @param message Message text.
     */
    public static void addLog(long landId, @NotNull String author, @NotNull String message) {
        final AuditLog log = new AuditLog(landId, author, message);
        Homestead.AUDIT_LOG_CACHE.putOrUpdate(log);
    }

    /**
     * Adds a new log to a land using a predefined log template.
     *
     * @param land Target land.
     * @param player Player to add.
     * @param log Target log entry.
     * @param data Data to process.
     */
    public static void addLog(@NotNull Land land, @Nullable OfflinePlayer player, @NotNull PredefinedLog log, @NotNull Object... data) {
        addLog(land.getUniqueId(), player, log, data);
    }

    /**
     * Adds a new log to a land using a predefined log template.
     *
     * @param landId ID of the land.
     * @param player Player to add.
     * @param log Target log entry.
     * @param data Data to process.
     */
    public static void addLog(long landId, @Nullable OfflinePlayer player, @NotNull PredefinedLog log, @NotNull Object... data) {
        String message = Resources.<LanguageFile>get(ResourceType.Language).getLogMessage(String.valueOf(log.id));

        if (log.args == data.length) {
            for (int i = 0; i < log.args; i++) {
                message = Formatter.applyPlaceholders(message, new Placeholder()
                        .add("{" + i + "}", data[i])
                );
            }
        }

        String author = player != null ? player.getName() : Resources.<LanguageFile>get(ResourceType.Language).getCommonVariable("log-author");

        if (author == null) author = "?";

        addLog(landId, author, message);
    }

    /**
     * Retrieves a specific log by its unique ID.
     *
     * @param logId ID of the log entry.
     * @return Specific log by its unique ID.
     */
    public static AuditLog getLog(long logId) {
        return Homestead.AUDIT_LOG_CACHE.get(logId);
    }

    /**
     * Returns a list of logs from a land, sorted newest first.
     *
     * @param land Target land.
     * @return List of logs from a land, sorted newest first.
     */
    public static List<AuditLog> getLogs(@NotNull Land land) {
        return getLogs(land.getUniqueId());
    }

    /**
     * Returns a list of logs from a land, sorted newest first.
     *
     * @param landId ID of the land.
     * @return List of logs from a land, sorted newest first.
     */
    public static List<AuditLog> getLogs(long landId) {
        return Homestead.AUDIT_LOG_CACHE.getAll().stream()
                .filter(l -> l.getLandId() == landId)
                .sorted(Comparator.comparingLong(AuditLog::getSentAt).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of logs in the server.
     *
     * @return Total number of logs in the server.
     */
    public static int getLogCount() {
        return Homestead.AUDIT_LOG_CACHE.getAll().size();
    }

    /**
     * Returns the total number of logs in a land.
     *
     * @param land Target land.
     * @return Total number of logs in a land.
     */
    public static int getLogCount(@NotNull Land land) {
        return getLogCount(land.getUniqueId());
    }

    /**
     * Returns the total number of logs in a land.
     *
     * @param landId ID of the land.
     * @return Total number of logs in a land.
     */
    public static int getLogCount(long landId) {
        return (int) Homestead.AUDIT_LOG_CACHE.getAll().stream()
                .filter(l -> l.getLandId() == landId)
                .count();
    }

    /**
     * Returns the oldest log in a land.
     *
     * @param land Target land.
     * @return Oldest log in a land.
     */
    public static AuditLog getOldestLog(@NotNull Land land) {
        return getOldestLog(land.getUniqueId());
    }

    /**
     * Returns the oldest log in a land.
     *
     * @param landId ID of the land.
     * @return Oldest log in a land.
     */
    public static AuditLog getOldestLog(long landId) {
        return getLogs(landId).stream()
                .min(Comparator.comparingLong(AuditLog::getSentAt))
                .orElse(null);
    }

    /**
     * Returns the most recent log in a land.
     *
     * @param land Target land.
     * @return Most recent log in a land.
     */
    public static AuditLog getLatestLog(@NotNull Land land) {
        return getLatestLog(land.getUniqueId());
    }

    /**
     * Returns the most recent log in a land.
     *
     * @param landId ID of the land.
     * @return Most recent log in a land.
     */
    public static AuditLog getLatestLog(long landId) {
        return getLogs(landId).stream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Returns logs from a specific author in a land.
     *
     * @param land Target land.
     * @param author Name of the author.
     * @return Logs from a specific author in a land.
     */
    public static List<AuditLog> getLogsByAuthor(@NotNull Land land, @NotNull String author) {
        return getLogsByAuthor(land.getUniqueId(), author);
    }

    /**
     * Returns logs from a specific author in a land.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @return Logs from a specific author in a land.
     */
    public static List<AuditLog> getLogsByAuthor(long landId, @NotNull String author) {
        return getLogs(landId).stream()
                .filter(l -> l.getAuthor().equalsIgnoreCase(author))
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent before a specific timestamp.
     *
     * @param land Target land.
     * @param timestamp Timestamp in epoch milliseconds.
     * @return Logs sent before a specific timestamp.
     */
    public static List<AuditLog> getLogsBefore(@NotNull Land land, long timestamp) {
        return getLogsBefore(land.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent before a specific timestamp.
     *
     * @param landId ID of the land.
     * @param timestamp Timestamp in epoch milliseconds.
     * @return Logs sent before a specific timestamp.
     */
    public static List<AuditLog> getLogsBefore(long landId, long timestamp) {
        return getLogs(landId).stream()
                .filter(l -> l.getSentAt() < timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns logs sent after a specific timestamp.
     *
     * @param land Target land.
     * @param timestamp Timestamp in epoch milliseconds.
     * @return Logs sent after a specific timestamp.
     */
    public static List<AuditLog> getLogsAfter(@NotNull Land land, long timestamp) {
        return getLogsAfter(land.getUniqueId(), timestamp);
    }

    /**
     * Returns logs sent after a specific timestamp.
     *
     * @param landId ID of the land.
     * @param timestamp Timestamp in epoch milliseconds.
     * @return Logs sent after a specific timestamp.
     */
    public static List<AuditLog> getLogsAfter(long landId, long timestamp) {
        return getLogs(landId).stream()
                .filter(l -> l.getSentAt() > timestamp)
                .collect(Collectors.toList());
    }

    /**
     * Returns only unread logs from a land.
     *
     * @param land Target land.
     * @return Only unread logs from a land.
     */
    public static List<AuditLog> getUnreadLogs(@NotNull Land land) {
        return getUnreadLogs(land.getUniqueId());
    }

    /**
     * Returns only unread logs from a land.
     *
     * @param landId ID of the land.
     * @return Only unread logs from a land.
     */
    public static List<AuditLog> getUnreadLogs(long landId) {
        return getLogs(landId).stream()
                .filter(l -> !l.isRead())
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of unread logs in a land.
     *
     * @param land Target land.
     * @return Number of unread logs in a land.
     */
    public static int getUnreadCount(@NotNull Land land) {
        return getUnreadCount(land.getUniqueId());
    }

    /**
     * Returns the number of unread logs in a land.
     *
     * @param landId ID of the land.
     * @return Number of unread logs in a land.
     */
    public static int getUnreadCount(long landId) {
        return (int) getLogs(landId).stream()
                .filter(l -> !l.isRead())
                .count();
    }

    /**
     * Checks if a land has any unread logs.
     *
     * @param land Target land.
     * @return Whether a land has any unread logs.
     */
    public static boolean hasUnreadLogs(@NotNull Land land) {
        return hasUnreadLogs(land.getUniqueId());
    }

    /**
     * Checks if a land has any unread logs.
     *
     * @param landId ID of the land.
     * @return Whether a land has any unread logs.
     */
    public static boolean hasUnreadLogs(long landId) {
        return getUnreadCount(landId) > 0;
    }

    /**
     * Marks a specific log as read.
     *
     * @param logId ID of the log entry.
     * @return Whether the message was marked as read.
     */
    public static boolean markAsRead(long logId) {
        final AuditLog log = getLog(logId);
        if (log == null) return false;
        log.setRead(true);
        return true;
    }

    /**
     * Marks a specific log as unread.
     *
     * @param logId ID of the log entry.
     * @return Whether the message was marked as unread.
     */
    public static boolean markAsUnread(long logId) {
        final AuditLog log = getLog(logId);
        if (log == null) return false;
        log.setRead(false);
        return true;
    }

    /**
     * Mark all logs as read.
     *
     * @param land Target land.
     */
    public static void markAllAsRead(@NotNull Land land) {
        markAllAsRead(land.getUniqueId());
    }

    /**
     * Mark all logs as read.
     *
     * @param landId ID of the land.
     */
    public static void markAllAsRead(long landId) {
        getLogs(landId).forEach(l -> l.setRead(true));
    }

    /**
     * Mark all logs as unread.
     *
     * @param land Target land.
     */
    public static void markAllAsUnread(@NotNull Land land) {
        markAllAsUnread(land.getUniqueId());
    }

    /**
     * Mark all logs as unread.
     *
     * @param landId ID of the land.
     */
    public static void markAllAsUnread(long landId) {
        getLogs(landId).forEach(l -> l.setRead(false));
    }

    /**
     * Deletes a log.
     *
     * @param log Target log entry.
     */
    public static void deleteLog(@NotNull AuditLog log) {
        deleteLog(log.getUniqueId());
    }

    /**
     * Deletes a log.
     *
     * @param logId ID of the log entry.
     */
    public static void deleteLog(long logId) {
        Homestead.AUDIT_LOG_CACHE.remove(logId);
    }

    /**
     * Deletes all logs from a land.
     *
     * @param land Land to remove.
     */
    public static void deleteLogsOfLand(@NotNull Land land) {
        deleteLogsOfLand(land.getUniqueId());
    }

    /**
     * Deletes all logs from a land.
     *
     * @param landId ID of the land.
     */
    public static void deleteLogsOfLand(long landId) {
        for (AuditLog log : getLogs(landId)) {
            deleteLog(log.getUniqueId());
        }
    }

    /**
     * Deletes all read logs from a land.
     *
     * @param land Land to remove.
     * @return Number of deleted All read logs.
     */
    public static int deleteReadLogs(@NotNull Land land) {
        return deleteReadLogs(land.getUniqueId());
    }

    /**
     * Deletes all read logs from a land.
     *
     * @param landId ID of the land.
     * @return Number of deleted All read logs.
     */
    public static int deleteReadLogs(long landId) {
        final List<Long> toRemove = getLogs(landId).stream()
                .filter(AuditLog::isRead)
                .map(AuditLog::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes all logs older than the specified timestamp.
     *
     * @param timestamp Timestamp in epoch milliseconds.
     * @return Number of deleted All logs older than the specified timestamps.
     */
    public static int deleteLogsOlderThan(long timestamp) {
        final List<Long> toRemove = Homestead.AUDIT_LOG_CACHE.getAll().stream()
                .filter(l -> l.getSentAt() < timestamp)
                .map(AuditLog::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every log in the cache.
     *
     * @return Number of deleted Every logs.
     */
    public static int deleteAllLogs() {
        final List<Long> ids = Homestead.AUDIT_LOG_CACHE.getAll().stream()
                .map(AuditLog::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteLog(id);
        }
        return ids.size();
    }

    /**
     * Removes all logs with invalid references: - Lands that no longer exist.
     *
     * @return Number of removed All logs.
     */
    public static int cleanupInvalidLogs() {
        final List<Long> toRemove = new ArrayList<>();

        for (AuditLog log : Homestead.AUDIT_LOG_CACHE.getAll()) {
            final boolean invalidLand = log.getLand() == null;

            if (invalidLand) {
                toRemove.add(log.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteLog(id);
        }
        return toRemove.size();
    }

    /* Built in land log actions. */
    public enum PredefinedLog {
        UPDATE_LAND_NAME(0, 1),
        UPDATE_LAND_DISPLAYNAME(1, 1),
        UPDATE_LAND_DESCRIPTION(2, 1),
        BAN_PLAYER(3, 1),
        UNBAN_PLAYER(4, 1),
        INVITE_PLAYER(5, 1),
        UNTRUST_PLAYER(6, 1),
        ADD_PLAYER_SUBSETAREA(7, 2),
        REMOVE_PLAYER_SUBSETAREA(8, 2),
        UPDATE_FLAG_STATE(9, 3),
        CLAIM_CHUNK(10, 0),
        UNCLAIM_CHUNK(11, 0),
        PURGE_BANS(12, 0),
        UPDATE_WEATHER(13, 1),
        UPDATE_TIME(14, 1),
        UPDATE_LAND_SPAWN(15, 0),
        CREATE_SUBSETAREA(16, 0),
        DELETE_SUBSETAREA(17, 0),
        PURGE_INVITES(18, 0),
        JOIN_LAND(19, 0),
        CLAIM_AREA(20, 0),
        UNCLAIM_AREA(21, 0);

        public final int id;
        public final int args;

        /* Creates a new PredefinedLog instance. */
        PredefinedLog(int id, int args) {
            this.id = id;
            this.args = args;
        }
    }
}
