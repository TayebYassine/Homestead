package me.tayebyassine.homestead.database.models;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.LandManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents a war between multiple lands. A war tracks participating lands by ID, a shared prize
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
     * @param name Name of the new war.
     */
    public War(@NotNull String name) {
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
     * Creates a new war with initial participating lands.
     *
     * @param name Name of the new war.
     * @param landIds IDs of the lands.
     */
    public War(@NotNull String name, @NotNull List<Long> landIds) {
        this(name);
        this.landIds.addAll(landIds);
    }

    /**
     * Creates a war from pre-existing data (deserialization).
     *
     * @param id ID of the war.
     * @param name Name of the new war.
     * @param displayName Display name.
     * @param description Description text.
     * @param landIds IDs of the lands.
     * @param prize Prize amount.
     * @param startedAt Start timestamp in epoch milliseconds.
     * @param wagerType Wager type.
     * @param killsToWin Kills needed to win.
     * @param attackerKills Kills scored by the attacker.
     * @param defenderKills Kills scored by the defender.
     * @param timeout Timeout timestamp.
     */
    public War(long id, @NotNull String name, String displayName, String description, @NotNull List<Long> landIds,
               double prize, long startedAt, WagerType wagerType, int killsToWin,
               int attackerKills, int defenderKills, long timeout) {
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
     * @return Unique snowflake ID.
     */
    public long getUniqueId() {
        return id;
    }

    /**
     * Returns the war name.
     *
     * @return War name.
     */
    public @NotNull String getName() {
        return name;
    }

    /**
     * Sets the war name.
     *
     * @param name New name.
     */
    public void setName(@NotNull String name) {
        this.name = name;
        update();
    }

    /**
     * Returns the display name.
     *
     * @return Display name.
     */
    public @NotNull String getDisplayName() {
        return displayName == null ? name : displayName;
    }

    /**
     * Sets the display name.
     *
     * @param displayName New display name.
     */
    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName;
        update();
    }

    /**
     * Returns the description.
     *
     * @return Description.
     */
    public @Nullable String getDescription() {
        return description;
    }

    /**
     * Sets the description.
     *
     * @param description New description.
     */
    public void setDescription(@Nullable String description) {
        this.description = description;
        update();
    }

    /**
     * Returns a copy of the participating land IDs.
     *
     * @return Copy of the participating land IDs.
     */
    public List<Long> getLandIds() {
        return new ArrayList<>(landIds);
    }

    /**
     * Replace all participating land IDs.
     *
     * @param landIds IDs of the lands.
     */
    public void setLandIds(@NotNull List<Long> landIds) {
        this.landIds = new CopyOnWriteArrayList<>(landIds);
        update();
    }

    /**
     * Returns all participating lands from the cache.
     *
     * @return All participating lands from the cache.
     */
    public List<Land> getLands() {
        final List<Land> lands = new ArrayList<>();

        for (long id : getLandIds()) {
            final Land land = LandManager.findLand(id);

            if (land != null) lands.add(land);
        }

        return lands;
    }

    /**
     * Adds a land to the war.
     *
     * @param landId ID of the land.
     */
    public void addLandId(long landId) {
        if (this.landIds.addIfAbsent(landId)) {
            update();
        }
    }

    /**
     * Removes a land from the war; returns {@code true} if it was in the war.
     *
     * @param landId ID of the land.
     * @return Whether the removal succeeded.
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
     * @return Prize pool.
     */
    public double getPrize() {
        return prize;
    }

    /**
     * Sets the prize pool.
     *
     * @param prize Prize amount.
     */
    public void setPrize(double prize) {
        this.prize = prize;
        update();
    }

    /**
     * Returns the start timestamp.
     *
     * @return Start timestamp.
     */
    public long getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the start timestamp.
     *
     * @param startedAt Start timestamp in epoch milliseconds.
     */
    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
        update();
    }

    /**
     * Returns the wager type.
     *
     * @return Wager type.
     */
    public @NotNull WagerType getWagerType() {
        return wagerType;
    }

    /**
     * Sets the wager type.
     *
     * @param wagerType Wager type.
     */
    public void setWagerType(@NotNull WagerType wagerType) {
        this.wagerType = wagerType;
        update();
    }

    /**
     * Returns the number of kills needed to win an ownership war.
     *
     * @return Number of kills needed to win an ownership war.
     */
    public int getKillsToWin() {
        return killsToWin;
    }

    /**
     * Sets the number of kills needed to win.
     *
     * @param killsToWin Kills needed to win.
     */
    public void setKillsToWin(int killsToWin) {
        this.killsToWin = killsToWin;
        update();
    }

    /**
     * Returns the attacker's current kill count.
     *
     * @return Attacker's current kill count.
     */
    public int getAttackerKills() {
        return attackerKills;
    }

    /**
     * Sets the attacker's kill count.
     *
     * @param attackerKills Kills scored by the attacker.
     */
    public void setAttackerKills(int attackerKills) {
        this.attackerKills = attackerKills;
        update();
    }

    /**
     * Returns the defender's current kill count.
     *
     * @return Defender's current kill count.
     */
    public int getDefenderKills() {
        return defenderKills;
    }

    /**
     * Sets the defender's kill count.
     *
     * @param defenderKills Kills scored by the defender.
     */
    public void setDefenderKills(int defenderKills) {
        this.defenderKills = defenderKills;
        update();
    }

    /**
     * Returns the timeout timestamp for ownership wars.
     *
     * @return Timeout timestamp for ownership wars.
     */
    public long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout timestamp.
     *
     * @param timeout Timeout timestamp.
     */
    public void setTimeout(long timeout) {
        this.timeout = timeout;
        update();
    }

    /**
     * Checks if this war has timed out.
     *
     * @return Whether this war has timed out.
     */
    public boolean hasTimedOut() {
        return timeout > 0 && System.currentTimeMillis() >= timeout;
    }

    /**
     * Returns the winning land.
     *
     * @return Winning land.
     */
    public @Nullable Land getWinner() {
        final List<Long> ids = getLandIds();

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
