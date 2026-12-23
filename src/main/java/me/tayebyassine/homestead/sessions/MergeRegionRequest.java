package me.tayebyassine.homestead.sessions;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.models.Region;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks pending merge requests between regions. A merge request is created when a region owner
 * initiates a merge with another region.
 */
public final class MergeRegionRequest {

    /**
     * Maps source region ID to target region ID.
     */
    public static final Map<Long, Long> REQUESTS = new ConcurrentHashMap<>();
    private static final Map<Long, UUID> OWNERS = new ConcurrentHashMap<>();

    private MergeRegionRequest() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new merge request from one region to another.
     *
     * @param from the from
     * @param to the to
     */
    public static void newMergeRequest(Region from, Region to) {
        long fromId = from.getUniqueId();
        long toId = to.getUniqueId();

        if (REQUESTS.containsValue(toId) || REQUESTS.containsValue(fromId) || REQUESTS.containsKey(toId) || REQUESTS.containsKey(fromId)) {
            return;
        }

        OWNERS.put(fromId, from.getOwnerId());
        REQUESTS.put(fromId, toId);
        startTimer(from);
    }

    /**
     * Checks whether the given region has a pending merge request as the source.
     *
     * @param from the from
     * @return the result
     */
    public static boolean isFromHaveRequest(Region from) {
        return REQUESTS.containsKey(from.getUniqueId());
    }

    /**
     * Checks whether the given region has a pending merge request as the target.
     *
     * @param to the to
     * @return the result
     */
    public static boolean isToHaveRequest(Region to) {
        return REQUESTS.containsValue(to.getUniqueId());
    }

    /**
     * Checks whether the region still has the owner it had when the merge was requested.
     *
     * @param from the from
     * @return the result
     */
    public static boolean isOwnerUnchanged(Region from) {
        return from.getOwnerId().equals(OWNERS.get(from.getUniqueId()));
    }

    /**
     * Returns the source region ID for a merge request targeting the given region.
     *
     * @param to the to
     * @return the from
     */
    public static long getFrom(Region to) {
        for (Map.Entry<Long, Long> e : REQUESTS.entrySet()) {
            if (e.getValue() == to.getUniqueId()) {
                return e.getKey();
            }
        }
        return -1L;
    }

    /**
     * Returns the target region ID for a merge request originating from the given region.
     *
     * @param from the from
     * @return the to
     */
    public static long getTo(Region from) {
        return REQUESTS.get(from.getUniqueId());
    }

    /* Starts the timer. */
    private static void startTimer(Region fromRegion) {
        final long id = fromRegion.getUniqueId();

        Homestead.getInstance().runAsyncTaskLater(() -> {
            REQUESTS.remove(id);
            OWNERS.remove(id);
        }, 60);
    }
}
