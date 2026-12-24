package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.RegionManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents a war between multiple regions. A war tracks participating regions by ID, a shared prize
 * pool, and a start timestamp.
 */
public final class War {

    private final long id;
    private volatile CopyOnWriteArrayList<Long> landIds;
    private String name;
    private String displayName;
    private String description;
    private double prize;
    private long startedAt;
    private WagerType wagerType;
    private int killsToWin;
    private int attackerKills;
    private int defenderKills;
    private long timeout;

    /**
     * Creates a new war with a generated snowflake ID.
     *
     * @param name the name
     * @throws IllegalArgumentException if a parameter is null
     */
    public War(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        this.id = Homestead.getSnowflake().nextId();
        this.name = name;
        this.displayName = name;
        this.description = "";
        this.landIds = new CopyOnWriteArrayList<>();
        this.prize = 0.0;
        this.startedAt = System.currentTimeMillis();
        this.wagerType = WagerType.MONEY;
        this.killsToWin = 0;
        this.attackerKills = 0;
        this.defenderKills = 0;
        this.timeout = 0;
    }

    /**
     * Creates a new war with initial participating regions.
     *
     * @param name the name
     * @param landIds the region ids
     * @throws IllegalArgumentException if a parameter is null
     */
    public War(@NotNull String name, @NotNull List<Long> landIds) {
        this(name);
        this.landIds.addAll(checkParam(landIds, "regionIds"));
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a war from pre-existing data (deserialisation).
     *
     * @param id the id
     * @param name the name
     * @param displayName the display name
     * @param description the description
     * @param landIds the region ids
     * @param prize the prize
     * @param startedAt the started at
     * @param wagerType the wager type
     * @param killsToWin the kills to win
     * @param attackerKills the attacker kills
     * @param defenderKills the defender kills
     * @param timeout the timeout
     * @throws IllegalArgumentException if a parameter is null
     */
    public War(long id, @NotNull String name, String displayName, String description, @NotNull List<Long> landIds,
               double prize, long startedAt, WagerType wagerType, int killsToWin,
               int attackerKills, int defenderKills, long timeout) {
                   if (name == null) {
                       throw new IllegalArgumentException("Parameter 'name' must not be null.");
                   }

                   if (landIds == null) {
                       throw new IllegalArgumentException("Parameter 'regionIds' must not be null.");
                   }

        this.id = id;
        this.name = name;
        this.displayName = displayName;
        this.description = description;
        this.landIds = new CopyOnWriteArrayList<>(landIds);
        this.prize = prize;
        this.startedAt = startedAt;
        this.wagerType = wagerType != null ? wagerType : WagerType.MONEY;
        this.killsToWin = killsToWin;
        this.attackerKills = attackerKills;
        this.defenderKills = defenderKills;
        this.timeout = timeout;
    }

    /**
     * Returns the unique snowflake ID.
     *
     * @return the unique id
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the war name.
     *
     * @return the name
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the war name.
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
     * Returns the display name.
     *
     * @return the display name
     */
    public @NotNull String getDisplayName() {
        return displayName == null ? name : displayName;
    }

    /**
     * Sets the display name.
     *
     * @param displayName the display name
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the description.
     *
     * @return the description
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the description.
     *
     * @param description the description
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns a copy of the participating region IDs.
     *
     * @return the region ids
     */
    public List<Long> getLandIds() {
        return new ArrayList<>(landIds);
    }

    /**
     * Replace all participating region IDs.
     *
     * @param landIds the region ids
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setLandIds(@NotNull List<Long> landIds) {
        if (landIds == null) {
            throw new IllegalArgumentException("Parameter 'regionIds' must not be null.");
        }

        this.landIds = new CopyOnWriteArrayList<>(landIds);
        update();
    }

    /**
     * Returns all participating regions from the cache.
     *
     * @return the regions
     */
    public List<Land> getLands() {
        List<Land> regions = new ArrayList<>();

        for (long id : getLandIds()) {
            Land region = RegionManager.findRegion(id);

            if (region != null) regions.add(region);
        }

        return regions;
    }

    /**
     * Adds a region to the war.
     *
     * @param landId the region id
     */
    public void addLandId(long landId) {
        if (this.landIds.addIfAbsent(landId)) {
            update();
        }
    }

    /**
     * Removes a region from the war; returns {@code true} if it was in the war.
     *
     * @param landId the region id
     * @return the result
     */
    public boolean removeLandId(long landId) {
        if (!this.landIds.remove(landId)) {
            return false;
        }

        update();

        return true;
    }

    /**
     * Returns the prize pool.
     *
     * @return the prize
     */
    public double getPrize() {
        return prize;
    }

    /**
     * Sets the prize pool.
     *
     * @param prize the prize
     */
    public void setPrize(double prize) {
        this.prize = prize;
        update();
    }

    /**
     * Returns the start timestamp.
     *
     * @return the started at
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the start timestamp.
     *
     * @param startedAt the started at
     */
    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
        update();
    }

    /**
     * Returns the wager type.
     *
     * @return the wager type
     */
    public @NotNull WagerType getWagerType() {
        return wagerType;
    }

    /**
     * Sets the wager type.
     *
     * @param wagerType the wager type
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setWagerType(@NotNull WagerType wagerType) {
        if (wagerType == null) {
            throw new IllegalArgumentException("Parameter 'wagerType' must not be null.");
        }

        this.wagerType = wagerType;
        update();
    }

    /**
     * Returns the number of kills needed to win an ownership war.
     *
     * @return the kills to win
     */
    public int getKillsToWin() {
        return killsToWin;
    }

    /**
     * Sets the number of kills needed to win.
     *
     * @param killsToWin the kills to win
     */
    public void setKillsToWin(int killsToWin) {
        this.killsToWin = killsToWin;
        update();
    }

    /**
     * Returns the attacker's current kill count.
     *
     * @return the attacker kills
     */
    public int getAttackerKills() {
        return attackerKills;
    }

    /**
     * Sets the attacker's kill count.
     *
     * @param attackerKills the attacker kills
     */
    public void setAttackerKills(int attackerKills) {
        this.attackerKills = attackerKills;
        update();
    }

    /**
     * Returns the defender's current kill count.
     *
     * @return the defender kills
     */
    public int getDefenderKills() {
        return defenderKills;
    }

    /**
     * Sets the defender's kill count.
     *
     * @param defenderKills the defender kills
     */
    public void setDefenderKills(int defenderKills) {
        this.defenderKills = defenderKills;
        update();
    }

    /**
     * Returns the timeout timestamp for ownership wars.
     *
     * @return the timeout
     */
    public long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout timestamp.
     *
     * @param timeout the timeout
     */
    public void setTimeout(long timeout) {
        this.timeout = timeout;
        update();
    }

    /**
     * Checks if this war has timed out.
     *
     * @return the result
     */
    public boolean hasTimedOut() {
        return timeout > 0 && System.currentTimeMillis() >= timeout;
    }

    /**
     * Returns the winning region.
     *
     * @return the winner
     */
    public @Nullable Land getWinner() {
        List<Long> ids = getLandIds();

        if (ids.size() == 1) {
            return Homestead.LAND_CACHE.get(ids.getFirst());
        }
        return null;
    }

    /* Saves the changes to the cache. */
    private void update() {
        Homestead.WAR_CACHE.update(this);
    }

    /**
     * The type of wager for a war.
     */
    public enum WagerType {
        MONEY, OWNERSHIP
    }
}
