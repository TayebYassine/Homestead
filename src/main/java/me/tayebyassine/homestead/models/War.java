package me.tayebyassine.homestead.models;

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
    private volatile CopyOnWriteArrayList<Long> regionIds;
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
     */
    public War(String name) {
        this.id = Homestead.getSnowflake().nextId();
        this.name = name;
        this.displayName = name;
        this.description = "";
        this.regionIds = new CopyOnWriteArrayList<>();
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
     */
    public War(String name, List<Long> regionIds) {
        this(name);
        this.regionIds.addAll(regionIds);
    }

    /**
     * Creates a war from pre-existing data (deserialisation).
     */
    public War(long id, String name, String displayName, String description, List<Long> regionIds,
               double prize, long startedAt, WagerType wagerType, int killsToWin,
               int attackerKills, int defenderKills, long timeout) {
        this.id = id;
        this.name = name;
        this.displayName = displayName;
        this.description = description;
        this.regionIds = new CopyOnWriteArrayList<>(regionIds);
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
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the war name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the war name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the display name.
     */
    public @NotNull String getDisplayName() {
        return displayName == null ? name : displayName;
    }

    /**
     * Sets the display name.
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the description.
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the description.
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns a copy of the participating region IDs.
     */
    public List<Long> getRegionIds() {
        return new ArrayList<>(regionIds);
    }

    /**
     * Replace all participating region IDs.
     */
    public void setRegionIds(List<Long> regionIds) {
        this.regionIds = new CopyOnWriteArrayList<>(regionIds);
        update();
    }

    /**
     * Returns all participating regions from the cache.
     */
    public List<Region> getRegions() {
        List<Region> regions = new ArrayList<>();

        for (long id : getRegionIds()) {
            Region region = RegionManager.findRegion(id);

            if (region != null) regions.add(region);
        }

        return regions;
    }

    /**
     * Adds a region to the war.
     */
    public void addRegionId(long regionId) {
        if (this.regionIds.addIfAbsent(regionId)) {
            update();
        }
    }

    /**
     * Removes a region from the war; returns {@code true} if it was in the war.
     */
    public boolean removeRegionId(long regionId) {
        if (!this.regionIds.remove(regionId)) {
            return false;
        }

        update();

        return true;
    }

    /**
     * Returns the prize pool.
     */
    public double getPrize() {
        return prize;
    }

    /**
     * Sets the prize pool.
     */
    public void setPrize(double prize) {
        this.prize = prize;
        update();
    }

    /**
     * Returns the start timestamp.
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the start timestamp.
     */
    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
        update();
    }

    /**
     * Returns the wager type.
     */
    public @NotNull WagerType getWagerType() {
        return wagerType;
    }

    /**
     * Sets the wager type.
     */
    public void setWagerType(@NotNull WagerType wagerType) {
        this.wagerType = wagerType;
        update();
    }

    /**
     * Returns the number of kills needed to win an ownership war.
     */
    public int getKillsToWin() {
        return killsToWin;
    }

    /**
     * Sets the number of kills needed to win.
     */
    public void setKillsToWin(int killsToWin) {
        this.killsToWin = killsToWin;
        update();
    }

    /**
     * Returns the attacker's current kill count.
     */
    public int getAttackerKills() {
        return attackerKills;
    }

    /**
     * Sets the attacker's kill count.
     */
    public void setAttackerKills(int attackerKills) {
        this.attackerKills = attackerKills;
        update();
    }

    /**
     * Returns the defender's current kill count.
     */
    public int getDefenderKills() {
        return defenderKills;
    }

    /**
     * Sets the defender's kill count.
     */
    public void setDefenderKills(int defenderKills) {
        this.defenderKills = defenderKills;
        update();
    }

    /**
     * Returns the timeout timestamp for ownership wars.
     */
    public long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout timestamp.
     */
    public void setTimeout(long timeout) {
        this.timeout = timeout;
        update();
    }

    /**
     * Checks if this war has timed out.
     */
    public boolean hasTimedOut() {
        return timeout > 0 && System.currentTimeMillis() >= timeout;
    }

    /**
     * Returns the winning region.
     */
    public @Nullable Region getWinner() {
        List<Long> ids = getRegionIds();

        if (ids.size() == 1) {
            return Homestead.REGION_CACHE.get(ids.getFirst());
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
