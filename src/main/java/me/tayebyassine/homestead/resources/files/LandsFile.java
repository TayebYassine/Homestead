package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;
import org.bukkit.Color;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Typed accessor for {@code lands.yml}.
 */
public final class LandsFile extends ResourceFile {

    /* Creates a new LandsFile instance. */
    public LandsFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Returns whether invalid data is cleaned up on startup.
     *
     * @return Whether invalid data is cleaned up on startup.
     */
    public boolean isCleanStartupEnabled() {
        return getBoolean("clean-startup", true);
    }

    /**
     * Returns whether trust acceptance is skipped.
     *
     * @return Whether trust acceptance is skipped.
     */
    public boolean isInstantTrustSystemEnabled() {
        return getBoolean("special-feat.ignore-trust-acceptance-system");
    }

    /**
     * Returns whether players are teleported back to land spawn when entering the End exit portal.
     *
     * @return Whether players are teleported back to land spawn when entering the End exit portal.
     */
    public boolean teleportPlayersBackToLandSpawnWhenEnteringEndExitPortal() {
        return getBoolean("special-feat.teleport-players-back-to-land-spawn-when-entering-end-exit-portal");
    }

    /**
     * Returns whether land protection is ignored for actions in disabled worlds.
     *
     * @return Whether land protection is ignored for actions in disabled worlds.
     */
    public boolean isLandProtectionDisabledInDisabledWorlds() {
        return getBoolean("special-feat.ignore-land-protection-if-action-in-disabled-world");
    }

    /**
     * Returns whether TNT only explodes below sea level inside lands.
     *
     * @return Whether TNT only explodes below sea level inside lands.
     */
    public boolean isTntRestrictedToBelowSeaLevel() {
        return getBoolean("special-feat.tnt-explodes-only-below-sea-level");
    }

    /**
     * Returns the base price charged per claimed chunk.
     *
     * @return Base price charged per claimed chunk.
     */
    public double getChunkPrice() {
        return getDouble("chunk-price.price", 0.0);
    }

    /**
     * Returns the multiplier of the chunk price per claimed chunk in the land.
     *
     * @return Chunk price multiplier.
     */
    public double getChunkPriceMultiplier() {
        return getDouble("chunk-price.multiplier", 1.0);
    }

    /**
     * Returns the base price charged per claimed chunk in an area claim.
     *
     * @return Base area price per claimed chunk.
     */
    public double getAreaPrice() {
        return getDouble("area-price.price", 0.0);
    }

    /**
     * Returns the chunk count above which the area price is multiplied.
     *
     * @return Area chunk count threshold.
     */
    public int getAreaPriceMultiplierThreshold() {
        return getInt("area-price.multiplier.area-size-higher-than", 64);
    }

    /**
     * Returns the multiplier used when an area is larger than the threshold.
     *
     * @return Area price multiplier.
     */
    public double getAreaPriceMultiplier() {
        return getDouble("area-price.multiplier.multiply-by", 1.0);
    }

    /**
     * Returns the default area claim size as width and depth in blocks.
     *
     * @return Default area claim size as width and depth in blocks.
     */
    public int[] getDefaultAreaClaim() {
        final List<Integer> size = getIntegerList("default-area-claim");

        if (size.size() == 2 && size.getFirst() > 0 && size.get(1) > 0) {
            return new int[]{size.getFirst(), size.get(1)};
        }

        return new int[]{64, 64};
    }

    /**
     * Returns the default groups that are created for a new land.
     *
     * @return Default groups that are created for a new land.
     */
    public List<DefaultGroup> getDefaultGroups() {
        final List<Map<?, ?>> rawGroups = getConfig().getMapList("default-groups");
        final List<DefaultGroup> groups = new ArrayList<>();

        for (Map<?, ?> rawGroup : rawGroups) {
            final Object name = rawGroup.get("groupName");

            if (!(name instanceof String groupName) || groupName.isBlank()) {
                continue;
            }

            groups.add(new DefaultGroup(groupName, toLong(rawGroup.get("playerFlags")), toLong(rawGroup.get("controlFlags"))));
        }

        return groups;
    }

    /* Returns the long value of a config number, or zero when the value is not a number. */
    private static long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    /**
     * Returns whether the join welcome message is enabled.
     *
     * @return Whether the join welcome message is enabled.
     */
    public boolean isWelcomeMessageEnabled() {
        return getBoolean("welcome-message.enabled");
    }

    /**
     * Returns the welcome message sent to players on join.
     *
     * @return Welcome message sent to players on join.
     */
    public String getWelcomeMessage() {
        return getString("welcome-message.message");
    }

    /**
     * Returns whether the welcome-sign feature is enabled.
     *
     * @return Whether the welcome-sign feature is enabled.
     */
    public boolean isWelcomeSignEnabled() {
        return getBoolean("welcome-signs.enabled");
    }

    /**
     * Returns whether enter/exit land messages are enabled.
     *
     * @return Whether enter/exit land messages are enabled.
     */
    public boolean isEnterExitLandMessageEnabled() {
        return getBoolean("enter-exit-land-message.enabled");
    }

    /**
     * Returns the message delivery type, such as {@code "chat"} or {@code "title"}.
     *
     * @return Message delivery type, such as {@code "chat"} or {@code "title"}.
     */
    public String getEnterExitLandMessageType() {
        return getString("enter-exit-land-message.type");
    }

    /**
     * Returns the title lines shown when a player enters a land.
     *
     * @return Title lines shown when a player enters a land.
     */
    public List<String> getLandEnterTitle() {
        return getStringList("enter-exit-land-message.messages.enter.title");
    }

    /**
     * Returns the action-bar message shown when a player enters a land.
     *
     * @return Action-bar message shown when a player enters a land.
     */
    public String getLandEnterActionbar() {
        return getString("enter-exit-land-message.messages.enter.actionbar");
    }

    /**
     * Returns the chat message shown when a player enters a land.
     *
     * @return Chat message shown when a player enters a land.
     */
    public String getLandEnterChat() {
        return getString("enter-exit-land-message.messages.enter.chat");
    }

    /**
     * Returns the title lines shown when a player exits a land.
     *
     * @return Title lines shown when a player exits a land.
     */
    public List<String> getLandExitTitle() {
        return getStringList("enter-exit-land-message.messages.exit.title");
    }

    /**
     * Returns the action-bar message shown when a player exits a land.
     *
     * @return Action-bar message shown when a player exits a land.
     */
    public String getLandExitActionbar() {
        return getString("enter-exit-land-message.messages.exit.actionbar");
    }

    /**
     * Returns the chat message shown when a player exits a land.
     *
     * @return Chat message shown when a player exits a land.
     */
    public String getLandExitChat() {
        return getString("enter-exit-land-message.messages.exit.chat");
    }

    /**
     * Returns whether the chunk-border visualisation is enabled.
     *
     * @return Whether the chunk-border visualisation is enabled.
     */
    public boolean isBordersEnabled() {
        return getBoolean("borders.enabled");
    }

    /**
     * Returns the block type used for chunk borders.
     *
     * @return Block type used for chunk borders.
     */
    public String getBordersBlockType() {
        return getString("borders.block-type");
    }

    /**
     * Returns the RGB colour for a dust-colour type, falling back to white when three values are not
     * configured.
     *
     * @param type Dust-colour type.
     * @return RGB colour for a dust-colour type, falling back to white when three values are not configured.
     */
    public Color getDustColor(DustColorType type) {
        final List<Integer> rgb = getIntegerList("borders.dust-colors." + type.getName());

        if (rgb.size() == 3) {
            return Color.fromRGB(rgb.getFirst(), rgb.get(1), rgb.get(2));
        }

        return Color.fromRGB(255, 255, 255);
    }

    /**
     * Returns the particle dust size for border visualisation.
     *
     * @return Particle dust size for border visualisation.
     */
    public float getDustSize() {
        return getFloat("borders.dust-size", 3.0F);
    }

    /**
     * Returns whether the adjacent-chunks rule auto-claims neighbouring chunks.
     *
     * @return Whether the adjacent-chunks rule auto-claims neighbouring chunks.
     */
    public boolean isAdjacentChunksRuleEnabled() {
        return getBoolean("adjacent-chunks");
    }

    /**
     * Returns whether the subset-area system is enabled.
     *
     * @return Whether the subset-area system is enabled.
     */
    public boolean isSubsetAreasEnabled() {
        return getBoolean("subset-areas.enabled");
    }

    /**
     * Returns whether the member-reward system is enabled.
     *
     * @return Whether the member-reward system is enabled.
     */
    public boolean isRewardsEnabled() {
        return getBoolean("rewards.enabled");
    }

    /**
     * Returns the chunk bonus awarded per trusted member.
     *
     * @return Chunk bonus awarded per trusted member.
     */
    public int getRewardChunksPerMember() {
        return getInt("rewards.for-each-member.chunks", 0);
    }

    /**
     * Returns the subset-area bonus awarded per trusted member.
     *
     * @return Subset-area bonus awarded per trusted member.
     */
    public int getRewardSubsetAreasPerMember() {
        return getInt("rewards.for-each-member.subsetareas", 0);
    }

    /**
     * Returns the play-time reward definitions.
     *
     * @return Play-time reward definitions.
     */
    @SuppressWarnings("unchecked")
    public List<Map<?, ?>> getRewardsByPlaytime() {
        return getConfig().getMapList("rewards.by-playtime");
    }

    /**
     * Returns whether the land barrel-storage feature is enabled.
     *
     * @return Whether the land barrel-storage feature is enabled.
     */
    public boolean isLandStorageEnabled() {
        return getBoolean("storage.enabled");
    }

    /**
     * Returns the storage barrel size, falling back to {@code 27} when the configured size is invalid.
     *
     * @return Storage barrel size, falling back to {@code 27} when the configured size is invalid.
     */
    public int getLandStorageSize() {
        int size = getInt("storage.size");

        if (!List.of(9, 18, 27, 36, 45, 54).contains(size)) {
            size = 27;
        }

        return size;
    }

    /**
     * Returns whether the land renting system is enabled.
     *
     * @return Whether the land renting system is enabled.
     */
    public boolean isRentingEnabled() {
        return getBoolean("renting.enabled");
    }

    /**
     * Returns the default rent price per chunk.
     *
     * @return Default rent price per chunk.
     */
    public double getDefaultRentPrice() {
        return getDouble("renting.price.default", 1500.0);
    }

    /**
     * Returns the minimum allowed rent price per chunk.
     *
     * @return Minimum allowed rent price per chunk.
     */
    public double getMinRentPrice() {
        return getDouble("renting.price.min", 500.0);
    }

    /**
     * Returns the maximum allowed rent price per chunk.
     *
     * @return Maximum allowed rent price per chunk.
     */
    public double getMaxRentPrice() {
        return getDouble("renting.price.max", 10_000_000.0);
    }

    /**
     * Returns the default rent duration in days.
     *
     * @return Default rent duration in days.
     */
    public int getDefaultRentDays() {
        return getInt("renting.duration.default", 7);
    }

    /**
     * Returns the minimum allowed rent duration in days.
     *
     * @return Minimum allowed rent duration in days.
     */
    public int getMinRentDays() {
        return getInt("renting.duration.min", 1);
    }

    /**
     * Returns the maximum allowed rent duration in days.
     *
     * @return Maximum allowed rent duration in days.
     */
    public int getMaxRentDays() {
        return getInt("renting.duration.max", 84);
    }

    /**
     * Returns the default security deposit amount.
     *
     * @return Default security deposit amount.
     */
    public double getDefaultSecurityDeposit() {
        return getDouble("renting.security-deposit.default", 500.0);
    }

    /**
     * Returns the minimum allowed security deposit.
     *
     * @return Minimum allowed security deposit.
     */
    public double getMinSecurityDeposit() {
        return getDouble("renting.security-deposit.min", 0.0);
    }

    /**
     * Returns the maximum allowed security deposit.
     *
     * @return Maximum allowed security deposit.
     */
    public double getMaxSecurityDeposit() {
        return getDouble("renting.security-deposit.max", 100_000.0);
    }

    /**
     * Returns the number of days' notice required before vacating a rented land.
     *
     * @return Number of days' notice required before vacating a rented land.
     */
    public int getNoticeToVacateDays() {
        return getInt("renting.notice-to-vacate", 3);
    }

    /**
     * Returns whether the member-tax system is enabled.
     *
     * @return Whether the member-tax system is enabled.
     */
    public boolean isTaxesEnabled() {
        return getBoolean("taxes.enabled");
    }

    /**
     * Returns the minimum allowed member tax rate.
     *
     * @return Minimum allowed member tax rate.
     */
    public double getMinTax() {
        return getDouble("taxes.min-tax");
    }

    /**
     * Returns the maximum allowed member tax rate.
     *
     * @return Maximum allowed member tax rate.
     */
    public double getMaxTax() {
        return getDouble("taxes.max-tax");
    }

    /**
     * Returns the interval in minutes between tax collection ticks.
     *
     * @return Interval in minutes between tax collection ticks.
     */
    public int getTaxTimer() {
        return getInt("taxes.tax-timer");
    }

    /**
     * Returns whether the upkeep (land-cost) system is enabled.
     *
     * @return Whether the upkeep (land-cost) system is enabled.
     */
    public boolean isUpkeepEnabled() {
        return getBoolean("upkeep.enabled");
    }

    /**
     * Returns the interval in minutes between upkeep ticks.
     *
     * @return Interval in minutes between upkeep ticks.
     */
    public int getUpkeepTimer() {
        return getInt("upkeep.upkeep-timer");
    }

    /**
     * Returns the upkeep cost charged per claimed chunk.
     *
     * @return Upkeep cost charged per claimed chunk.
     */
    public double getUpkeepPerChunk() {
        return getDouble("upkeep.per-chunk");
    }

    /**
     * Returns the delay in minutes before the first upkeep charge after a land is created.
     *
     * @return Delay in minutes before the first upkeep charge after a land is created.
     */
    public int getStartUpkeep() {
        return getInt("upkeep.start-upkeep");
    }

    /**
     * Returns whether the war system is enabled.
     *
     * @return Whether the war system is enabled.
     */
    public boolean isWarsEnabled() {
        return getBoolean("wars.enabled");
    }

    /**
     * Returns the minimum war prize amount.
     *
     * @return Minimum war prize amount.
     */
    public double getMinWarPrize() {
        return getDouble("wars.min-prize");
    }

    /**
     * Returns the maximum war prize amount.
     *
     * @return Maximum war prize amount.
     */
    public double getMaxWarPrize() {
        return getDouble("wars.max-prize");
    }

    /**
     * Returns whether winners keep their inventory on death during a war.
     *
     * @return Whether winners keep their inventory on death during a war.
     */
    public boolean isWarKeepInventory() {
        return getBoolean("wars.keep-inventory");
    }

    /**
     * Returns whether the winning player receives a player head on kill during a war.
     *
     * @return Whether the winning player receives a player head on kill during a war.
     */
    public boolean isWarGiveHead() {
        return getBoolean("wars.give-head");
    }

    /**
     * Returns the broadcast delivery type for war events, such as {@code "chat"}.
     *
     * @return Broadcast delivery type for war events, such as {@code "chat"}.
     */
    public String getWarBroadcastType() {
        return getString("wars.broadcast-type");
    }

    /**
     * Returns the player flags set to Allow during a war.
     *
     * @return Player flags set to Allow during a war.
     */
    public List<String> getOverriddenFlagsDuringWar() {
        return getStringList("wars.override-flags");
    }

    /**
     * Returns whether ownership wager wars are enabled.
     *
     * @return Whether ownership wager wars are enabled.
     */
    public boolean isOwnershipWarsEnabled() {
        return getBoolean("wars.ownership-wars.enabled", true);
    }

    /**
     * Returns the default number of kills needed to win an ownership war.
     *
     * @return Default number of kills needed to win an ownership war.
     */
    public int getDefaultOwnershipKillsToWin() {
        return getInt("wars.ownership-wars.default-kills-to-win", 10);
    }

    /**
     * Returns the default timeout in minutes for ownership wars.
     *
     * @return Default timeout in minutes for ownership wars.
     */
    public int getDefaultOwnershipTimeoutMinutes() {
        return getInt("wars.ownership-wars.default-timeout-minutes", 60);
    }

    /**
     * Returns whether the delayed-teleport system is enabled.
     *
     * @return Whether the delayed-teleport system is enabled.
     */
    public boolean isDelayedTeleportEnabled() {
        return getBoolean("delayed-teleport.enabled");
    }

    /**
     * Returns whether the teleport countdown is cancelled when the player moves.
     *
     * @return Whether the teleport countdown is cancelled when the player moves.
     */
    public boolean isDelayedTeleportCancelOnMove() {
        return getBoolean("delayed-teleport.cancel-on-move");
    }

    /**
     * Returns whether operators bypass the delayed-teleport system.
     *
     * @return Whether operators bypass the delayed-teleport system.
     */
    public boolean isDelayedTeleportIgnoreOperators() {
        return getBoolean("delayed-teleport.ignore-operators");
    }

    /**
     * Returns the delay in seconds before the teleport completes.
     *
     * @return Delay in seconds before the teleport completes.
     */
    public int getDelayedTeleportDelay() {
        return getInt("delayed-teleport.delay");
    }

    /**
     * Returns whether the boss-bar countdown is shown during delayed teleport.
     *
     * @return Whether the boss-bar countdown is shown during delayed teleport.
     */
    public boolean isDelayedTeleportBossBarEnabled() {
        return getBoolean("delayed-teleport.boss-bar.enabled", true);
    }

    /**
     * Returns the price charged for using a delayed teleport.
     *
     * @return Price charged for using a delayed teleport.
     */
    public double getDelayedTeleportPrice() {
        return getDouble("delayed-teleport.price");
    }

    /**
     * A message template for the selection tool.
     *
     * @param path File path.
     * @return Selection tool message.
     */
    public String getSelectionToolMessage(String path) {
        return getString("selection-tool.messages." + path);
    }

    /**
     * Returns the display name of the selection tool item.
     *
     * @return Display name of the selection tool item.
     */
    public String getSelectionToolItemName() {
        return getString("selection-tool.item.name");
    }

    /**
     * Returns the lore lines of the selection tool item.
     *
     * @return Lore lines of the selection tool item.
     */
    public List<String> getSelectionToolItemLore() {
        return getStringList("selection-tool.item.lore");
    }

    /**
     * Returns the material type of the selection tool item.
     *
     * @return Material type of the selection tool item.
     */
    public String getSelectionToolItemType() {
        return getString("selection-tool.item.type");
    }

    /**
     * Whether operators bypass a specific cooldown.
     *
     * @param key Configuration key.
     * @return Whether operators bypass a specific cooldown.
     */
    public boolean isCooldownIgnoreOperators(String key) {
        return getBoolean("cooldown." + key + ".ignore-operators", true);
    }

    /**
     * Returns the duration (in seconds) of a specific cooldown.
     *
     * @param key Configuration key.
     * @return Duration (in seconds) of a specific cooldown.
     */
    public int getCooldownValue(String key) {
        return getInt("cooldown." + key + ".value", 0);
    }

    /**
     * Whether private-chat messages are logged to console.
     *
     * @return Whether private-chat messages are logged to console.
     */
    public boolean isLogPrivateChat() {
        return getBoolean("log-private-chat");
    }

    /**
     * Returns whether the automatic target land is enabled.
     *
     * @return Whether the automatic target land is enabled.
     */
    public boolean isAutomaticTargetEnabled() {
        return getBoolean("automatic-target.enabled", true);
    }

    /**
     * Returns whether the automatic target mode is {@code recent}.
     * Any value other than {@code random} uses the {@code recent} mode.
     *
     * @return Whether the automatic target mode is {@code recent}.
     */
    public boolean isAutomaticTargetRecentMode() {
        return !"random".equalsIgnoreCase(getString("automatic-target.mode", "recent"));
    }

    /**
     * Returns whether the per-world toggle uses the {@code allow} mode.
     *
     * @return {@code true} when the mode is {@code allow}, {@code false} otherwise.
     */
    public boolean isPerWorldToggleAllowMode() {
        return "allow".equalsIgnoreCase(getString("per-world-toggle.mode", "disallow"));
    }

    /**
     * Returns the world names and patterns of the per-world toggle list.
     *
     * @return World names and patterns of the per-world toggle list.
     */
    public List<String> getPerWorldToggleWorlds() {
        return getStringList("per-world-toggle.worlds");
    }

    /**
     * A default group from the configuration.
     *
     * @param name Group name.
     * @param playerFlags Player flag bitmask.
     * @param controlFlags Control flag bitmask.
     */
    public record DefaultGroup(String name, long playerFlags, long controlFlags) {
    }

    /* Particle colors for land borders. */
    public enum DustColorType {
        OWNER("owner"),
        MEMBER("member"),
        VISITOR("visitor"),
        SUBSET_AREA("subset-area");

        public final String name;

        /* Creates a new DustColorType instance. */
        DustColorType(String name) {
            this.name = name;
        }

        /* Returns the name. */
        public String getName() {
            return name;
        }
    }
}
