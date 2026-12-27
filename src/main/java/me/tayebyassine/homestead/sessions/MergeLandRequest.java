package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks pending merge requests between lands. A merge request is created when a land owner
 * initiates a merge with another land.
 */
public final class MergeLandRequest {

    /**
     * Maps source land ID to target land ID.
     */
    public static final Map<Long, Long> REQUESTS = new ConcurrentHashMap<>();
    private static final Map<Long, UUID> OWNERS = new ConcurrentHashMap<>();

    private MergeLandRequest() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new merge request from one land to another.
     *
     * @param from Source land.
     * @param to Target land.
     */
    public static void newMergeRequest(Land from, Land to) {
        final long fromId = from.getUniqueId();
        final long toId = to.getUniqueId();

        if (REQUESTS.containsValue(toId) || REQUESTS.containsValue(fromId) || REQUESTS.containsKey(toId) || REQUESTS.containsKey(fromId)) {
            return;
        }

        OWNERS.put(fromId, from.getOwnerId());
        REQUESTS.put(fromId, toId);
        startTimer(from);
    }

    /**
     * Checks whether the given land has a pending merge request as the source.
     *
     * @param from Land to check as the source.
     * @return Whether the given land has a pending merge request as the source.
     */
    public static boolean isFromHaveRequest(Land from) {
        return REQUESTS.containsKey(from.getUniqueId());
    }

    /**
     * Checks whether the given land has a pending merge request as the target.
     *
     * @param to Land to check as the target.
     * @return Whether the given land has a pending merge request as the target.
     */
    public static boolean isToHaveRequest(Land to) {
        return REQUESTS.containsValue(to.getUniqueId());
    }

    /**
     * Checks whether the land still has the owner it had when the merge was requested.
     *
     * @param from Land to check as the source.
     * @return Whether the land still has the owner it had when the merge was requested.
     */
    public static boolean isOwnerUnchanged(Land from) {
        return from.getOwnerId().equals(OWNERS.get(from.getUniqueId()));
    }

    /**
     * Returns the source land ID for a merge request targeting the given land.
     *
     * @param to Target land.
     * @return Source land ID for a merge request targeting the given land.
     */
    public static long getFrom(Land to) {
        for (Map.Entry<Long, Long> e : REQUESTS.entrySet()) {
            if (e.getValue() == to.getUniqueId()) {
                return e.getKey();
            }
        }
        return -1L;
    }

    /**
     * Returns the target land ID for a merge request originating from the given land.
     *
     * @param from Source land.
     * @return Target land ID for a merge request originating from the given land.
     */
    public static long getTo(Land from) {
        return REQUESTS.get(from.getUniqueId());
    }

    /* Starts the timer. */
    private static void startTimer(Land fromLand) {
        final long id = fromLand.getUniqueId();

        Homestead.getInstance().runAsyncTaskLater(() -> {
            REQUESTS.remove(id);
            OWNERS.remove(id);
        }, 60);
    }
}
