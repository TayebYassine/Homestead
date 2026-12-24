package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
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
     * @param landId the land id
     * @param name the name
     * @param priority the priority
     * @throws IllegalArgumentException if a parameter is null
     */
    public Group(long landId, @NotNull String name, int priority) {
        this(landId, name, priority, 0L, 0L);
    }

    /**
     * Creates a new group with flags and a generated snowflake ID.
     *
     * @param landId the land id
     * @param name the name
     * @param priority the priority
     * @param playerFlags the player flags
     * @param controlFlags the control flags
     * @throws IllegalArgumentException if a parameter is null
     */
    public Group(long landId, @NotNull String name, int priority, long playerFlags, long controlFlags) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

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
     * @param id the id
     * @param landId the land id
     * @param name the name
     * @param priority the priority
     * @param playerFlags the player flags
     * @param controlFlags the control flags
     * @param createdAt the created at
     * @throws IllegalArgumentException if a parameter is null
     */
    public Group(long id, long landId, @NotNull String name, int priority, long playerFlags, long controlFlags, long createdAt) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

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
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the creation timestamp in epoch millis.
     *
     * @return the created at
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the owning land ID.
     *
     * @return the land id
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Returns the owning land, or {@code null} if not found.
     *
     * @return the land
     */
    public @Nullable Land getLand() {
        return RegionManager.findRegion(landId);
    }

    /**
     * Returns the owning land's name, or {@code "?"} if not found.
     *
     * @return the land name
     */
    public @NotNull String getLandName() {
        Land land = getLand();

        return land == null ? "?" : land.getName();
    }

    /**
     * Returns the group name.
     *
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the group name.
     *
     * @param name the name
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setName(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        this.name = name;
        update();
    }

    /**
     * Returns the priority. A smaller priority is a lower rank.
     *
     * @return the priority
     */
    public int getPriority() {
        return priority;
    }

    /**
     * Sets the priority. A smaller priority is a lower rank.
     *
     * @param priority the priority
     */
    public void setPriority(int priority) {
        this.priority = priority;
        update();
    }

    /**
     * Checks whether this group is a lower rank than another one.
     *
     * @param other the other group
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public boolean isLowerThan(@NotNull Group other) {
        if (other == null) {
            throw new IllegalArgumentException("Parameter 'other' must not be null.");
        }

        return priority < other.priority;
    }

    /**
     * Returns the player flags bitmask of this group.
     *
     * @return the player flags
     */
    public long getPlayerFlags() {
        return playerFlags;
    }

    /**
     * Sets the player flags bitmask of this group.
     *
     * @param playerFlags the player flags
     */
    public void setPlayerFlags(long playerFlags) {
        this.playerFlags = playerFlags;
        update();
    }

    /**
     * Returns the control flags bitmask of this group.
     *
     * @return the control flags
     */
    public long getControlFlags() {
        return controlFlags;
    }

    /**
     * Sets the control flags bitmask of this group.
     *
     * @param controlFlags the control flags
     */
    public void setControlFlags(long controlFlags) {
        this.controlFlags = controlFlags;
        update();
    }

    /* Compares two groups by priority and then by id. */
    @Override
    public int compareTo(Group other) {
        int result = Integer.compare(priority, other.priority);
        return result != 0 ? result : Long.compare(id, other.id);
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.GROUP_CACHE.update(this);
    }
}
