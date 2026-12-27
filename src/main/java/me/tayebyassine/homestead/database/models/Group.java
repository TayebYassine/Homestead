package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A group of trusted players of a land with its own permissions. Members get a group instead of
 * their own flags. A smaller priority is a lower rank, so a newly trusted player gets the group
 * with the lowest priority.
 */
public final class Group implements Comparable<Group> {
    private final long id;
    private final long createdAt;
    private final long landId;
    private String name;
    private int priority;
    private long playerFlags = 0L;
    private long controlFlags = 0L;

    /**
     * Creates a new group with a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param name Name of the new group.
     * @param priority Priority value.
     */
    public Group(long landId, @NotNull String name, int priority) {
        this(landId, name, priority, 0L, 0L);
    }

    /**
     * Creates a new group with flags and a generated snowflake ID.
     *
     * @param landId ID of the land.
     * @param name Name of the new group.
     * @param priority Priority value.
     * @param playerFlags Player flag bitmask.
     * @param controlFlags Control flag bitmask.
     */
    public Group(long landId, @NotNull String name, int priority, long playerFlags, long controlFlags) {
        this.id = Homestead.getSnowflake().nextId();
        this.createdAt = System.currentTimeMillis();
        this.landId = landId;
        this.name = name;
        this.priority = priority;
        this.playerFlags = playerFlags;
        this.controlFlags = controlFlags;
    }

    /**
     * Restores a group from stored data.
     *
     * @param id ID of the group.
     * @param landId ID of the land.
     * @param name Name of the new group.
     * @param priority Priority value.
     * @param playerFlags Player flag bitmask.
     * @param controlFlags Control flag bitmask.
     * @param createdAt Creation timestamp in epoch milliseconds.
     */
    public Group(long id, long landId, @NotNull String name, int priority, long playerFlags, long controlFlags, long createdAt) {
        this.id = id;
        this.createdAt = createdAt;
        this.landId = landId;
        this.name = name;
        this.priority = priority;
        this.playerFlags = playerFlags;
        this.controlFlags = controlFlags;
    }

    /**
     * Returns the group's snowflake ID.
     *
     * @return Group's snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp in epoch millis.
     *
     * @return Creation timestamp in epoch millis.
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the owning land ID.
     *
     * @return Owning land ID.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Returns the owning land, or {@code null} if not found.
     *
     * @return Owning land, or {@code null} if not found.
     */
    public @Nullable Land getLand() {
        return LandManager.findLand(landId);
    }

    /**
     * Returns the owning land's name, or {@code "?"} if not found.
     *
     * @return Owning land's name, or {@code "?"} if not found.
     */
    public @NotNull String getLandName() {
        final Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the group name.
     *
     * @return Group name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the group name.
     *
     * @param name New name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the priority. A smaller priority is a lower rank.
     *
     * @return Priority. A smaller priority is a lower rank.
     */
    public int getPriority() {
        return priority;
    }

    /**
     * Sets the priority. A smaller priority is a lower rank.
     *
     * @param priority Priority value.
     */
    public void setPriority(int priority) {
        this.priority = priority;
        update();
    }

    /**
     * Checks whether this group is a lower rank than another one.
     *
     * @param other Other group to compare.
     * @return Whether this group is a lower rank than another one.
     */
    public boolean isLowerThan(@NotNull Group other) {
        return priority < other.priority;
    }

    /**
     * Returns the player flags bitmask of this group.
     *
     * @return Player flags bitmask of this group.
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask of this group.
     *
     * @param playerFlags Player flag bitmask.
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Returns the control flags bitmask of this group.
     *
     * @return Control flags bitmask of this group.
     */
    public long getControlFlags() {
        return controlFlags;
    }

    /**
     * Sets the control flags bitmask of this group.
     *
     * @param controlFlags Control flag bitmask.
     */
    public void setControlFlags(long controlFlags) {
        this.controlFlags = controlFlags;
        update();
    }

    /* Compares two groups by priority and then by id. */
    @Override
    public int compareTo(Group other) {
        final int result = Integer.compare(priority, other.priority);
        return result != 0 ? result : Long.compare(id, other.id);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.GROUP_CACHE.update(this);
    }
}
