package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;
import org.bukkit.Color;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Map;

/**
 * Typed accessor for {@code regions.yml}.
 */
public final class RegionsFile extends ResourceFile {

    /* Creates a new RegionsFile instance. */
    public RegionsFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Returns whether invalid data is cleaned up on startup.
     */
    public boolean isCleanStartupEnabled() {
        return getBoolean("clean-startup", true);
    }

    /**
     * Returns whether trust acceptance is skipped.
     */
    public boolean isInstantTrustSystemEnabled() {
        return getBoolean("special-feat.ignore-trust-acceptance-system");
    }

    /**
     * Returns whether players are teleported back to region spawn when entering the End exit portal.
     */
    public boolean teleportPlayersBackToTegionSpawnWhenEnteringEndExitPortal() {
        return getBoolean("special-feat.teleport-players-back-to-region-spawn-when-entering-end-exit-portal");
    }

    /**
     * Returns whether region protection is ignored for actions in disabled worlds.
     */
    public boolean isRegionProtectionDisabledInDisabledWorlds() {
        return getBoolean("special-feat.ignore-region-protection-if-action-in-disabled-world");
    }

    /**
     * Returns whether TNT only explodes below sea level inside regions.
     */
    public boolean isTntRestrictedToBelowSeaLevel() {
        return getBoolean("special-feat.tnt-explodes-only-below-sea-level");
    }

    /**
     * Returns the price charged per claimed chunk.
     */
    public double getChunkPrice() {
        return getDouble("chunk-price");
    }

    /**
     * Returns whether the join welcome message is enabled.
     */
    public boolean isWelcomeMessageEnabled() {
        return getBoolean("welcome-message.enabled");
    }

    /**
     * Returns the welcome message sent to players on join.
     */
    public String getWelcomeMessage() {
        return getString("welcome-message.message");
    }

    /**
     * Returns whether the welcome-sign feature is enabled.
     */
    public boolean isWelcomeSignEnabled() {
        return getBoolean("welcome-signs.enabled");
    }

    /**
     * Returns whether enter/exit region messages are enabled.
     */
    public boolean isEnterExitRegionMessageEnabled() {
        return getBoolean("enter-exit-region-message.enabled");
    }

    /**
     * Returns the message delivery type, such as {@code "chat"} or {@code "title"}.
     */
    public String getEnterExitRegionMessageType() {
        return getString("enter-exit-region-message.type");
    }

    /**
     * Returns the title lines shown when a player enters a region.
     */
    public List<String> getRegionEnterTitle() {
        return getStringList("enter-exit-region-message.messages.enter.title");
    }

    /**
     * Returns the action-bar message shown when a player enters a region.
     */
    public String getRegionEnterActionbar() {
        return getString("enter-exit-region-message.messages.enter.actionbar");
    }

    /**
     * Returns the chat message shown when a player enters a region.
     */
    public String getRegionEnterChat() {
        return getString("enter-exit-region-message.messages.enter.chat");
    }

    /**
     * Returns the title lines shown when a player exits a region.
     */
    public List<String> getRegionExitTitle() {
        return getStringList("enter-exit-region-message.messages.exit.title");
    }

    /**
     * Returns the action-bar message shown when a player exits a region.
     */
    public String getRegionExitActionbar() {
        return getString("enter-exit-region-message.messages.exit.actionbar");
    }

    /**
     * Returns the chat message shown when a player exits a region.
     */
    public String getRegionExitChat() {
        return getString("enter-exit-region-message.messages.exit.chat");
    }

    /**
     * Returns whether the chunk-border visualisation is enabled.
     */
    public boolean isBordersEnabled() {
        return getBoolean("borders.enabled");
    }

    /**
     * Returns the block type used for chunk borders.
     */
    public String getBordersBlockType() {
        return getString("borders.block-type");
    }

    /**
     * Returns the RGB colour for a dust-colour type, falling back to white when three values are not
     * configured.
     */
    public Color getDustColor(DustColorType type) {
        List<Integer> rgb = getIntegerList("borders.dust-colors." + type.getName());

        if (rgb.size() == 3) {
            return Color.fromRGB(rgb.getFirst(), rgb.get(1), rgb.get(2));
        }

        return Color.fromRGB(255, 255, 255);
    }

    /**
     * Returns the particle dust size for border visualisation.
     */
    public float getDustSize() {
        return getFloat("borders.dust-size", 3.0F);
    }

    /**
     * Returns whether the adjacent-chunks rule auto-claims neighbouring chunks.
     */
    public boolean isAdjacentChunksRuleEnabled() {
        return getBoolean("adjacent-chunks");
    }

    /**
     * Returns whether the sub-area system is enabled.
     */
    public boolean isSubAreasEnabled() {
        return getBoolean("sub-areas.enabled");
    }

    /**
     * Returns whether the member-reward system is enabled.
     */
    public boolean isRewardsEnabled() {
        return getBoolean("rewards.enabled");
    }

    /**
     * Returns the chunk bonus awarded per trusted member.
     */
    public int getRewardChunksPerMember() {
        return getInt("rewards.for-each-member.chunks", 0);
    }

    /**
     * Returns the sub-area bonus awarded per trusted member.
     */
    public int getRewardSubAreasPerMember() {
        return getInt("rewards.for-each-member.subareas", 0);
    }

    /**
     * Returns the play-time reward definitions.
     */
    @SuppressWarnings("unchecked")
    public List<Map<?, ?>> getRewardsByPlaytime() {
        return getConfig().getMapList("rewards.by-playtime");
    }

    /**
     * Returns whether the region barrel-storage feature is enabled.
     */
    public boolean isRegionStorageEnabled() {
        return getBoolean("storage.enabled");
    }

    /**
     * Returns the storage barrel size, falling back to {@code 27} when the configured size is invalid.
     */
    public int getRegionStorageSize() {
        int size = getInt("storage.size");

        if (!List.of(9, 18, 27, 36, 45, 54).contains(size)) {
            size = 27;
        }

        return size;
    }

    /**
     * Returns whether the region renting system is enabled.
     */
    public boolean isRentingEnabled() {
        return getBoolean("renting.enabled");
    }

    /**
     * Returns the default rent price per chunk.
     */
    public double getDefaultRentPrice() {
        return getDouble("renting.price.default", 1500.0);
    }

    /**
     * Returns the minimum allowed rent price per chunk.
     */
    public double getMinRentPrice() {
        return getDouble("renting.price.min", 500.0);
    }

    /**
     * Returns the maximum allowed rent price per chunk.
     */
    public double getMaxRentPrice() {
        return getDouble("renting.price.max", 10_000_000.0);
    }

    /**
     * Returns the default rent duration in days.
     */
    public int getDefaultRentDays() {
        return getInt("renting.duration.default", 7);
    }

    /**
     * Returns the minimum allowed rent duration in days.
     */
    public int getMinRentDays() {
        return getInt("renting.duration.min", 1);
    }

    /**
     * Returns the maximum allowed rent duration in days.
     */
    public int getMaxRentDays() {
        return getInt("renting.duration.max", 84);
    }

    /**
     * Returns the default security deposit amount.
     */
    public double getDefaultSecurityDeposit() {
        return getDouble("renting.security-deposit.default", 500.0);
    }

    /**
     * Returns the minimum allowed security deposit.
     */
    public double getMinSecurityDeposit() {
        return getDouble("renting.security-deposit.min", 0.0);
    }

    /**
     * Returns the maximum allowed security deposit.
     */
    public double getMaxSecurityDeposit() {
        return getDouble("renting.security-deposit.max", 100_000.0);
    }

    /**
     * Returns the number of days' notice required before vacating a rented region.
     */
    public int getNoticeToVacateDays() {
        return getInt("renting.notice-to-vacate", 3);
    }

    /**
     * Returns whether the member-tax system is enabled.
     */
    public boolean isTaxesEnabled() {
        return getBoolean("taxes.enabled");
    }

    /**
     * Returns the minimum allowed member tax rate.
     */
    public double getMinTax() {
        return getDouble("taxes.min-tax");
    }

    /**
     * Returns the maximum allowed member tax rate.
     */
    public double getMaxTax() {
        return getDouble("taxes.max-tax");
    }

    /**
     * Returns the interval in minutes between tax collection ticks.
     */
    public int getTaxTimer() {
        return getInt("taxes.tax-timer");
    }

    /**
     * Returns whether the upkeep (region-cost) system is enabled.
     */
    public boolean isUpkeepEnabled() {
        return getBoolean("upkeep.enabled");
    }

    /**
     * Returns the interval in minutes between upkeep ticks.
     */
    public int getUpkeepTimer() {
        return getInt("upkeep.upkeep-timer");
    }

    /**
     * Returns the upkeep cost charged per claimed chunk.
     */
    public double getUpkeepPerChunk() {
        return getDouble("upkeep.per-chunk");
    }

    /**
     * Returns the delay in minutes before the first upkeep charge after a region is created.
     */
    public int getStartUpkeep() {
        return getInt("upkeep.start-upkeep");
    }

    /**
     * Returns whether the war system is enabled.
     */
    public boolean isWarsEnabled() {
        return getBoolean("wars.enabled");
    }

    /**
     * Returns the minimum war prize amount.
     */
    public double getMinWarPrize() {
        return getDouble("wars.min-prize");
    }

    /**
     * Returns the maximum war prize amount.
     */
    public double getMaxWarPrize() {
        return getDouble("wars.max-prize");
    }

    /**
     * Returns whether winners keep their inventory on death during a war.
     */
    public boolean isWarKeepInventory() {
        return getBoolean("wars.keep-inventory");
    }

    /**
     * Returns whether the winning player receives a player head on kill during a war.
     */
    public boolean isWarGiveHead() {
        return getBoolean("wars.give-head");
    }

    /**
     * Returns the broadcast delivery type for war events, such as {@code "chat"}.
     */
    public String getWarBroadcastType() {
        return getString("wars.broadcast-type");
    }

    /**
     * Returns the player flags set to Allow during a war.
     */
    public List<String> getOverriddenFlagsDuringWar() {
        return getStringList("wars.override-flags");
    }

    /**
     * Returns whether ownership wager wars are enabled.
     */
    public boolean isOwnershipWarsEnabled() {
        return getBoolean("wars.ownership-wars.enabled", true);
    }

    /**
     * Returns the default number of kills needed to win an ownership war.
     */
    public int getDefaultOwnershipKillsToWin() {
        return getInt("wars.ownership-wars.default-kills-to-win", 10);
    }

    /**
     * Returns the default timeout in minutes for ownership wars.
     */
    public int getDefaultOwnershipTimeoutMinutes() {
        return getInt("wars.ownership-wars.default-timeout-minutes", 60);
    }

    /**
     * Returns whether the delayed-teleport system is enabled.
     */
    public boolean isDelayedTeleportEnabled() {
        return getBoolean("delayed-teleport.enabled");
    }

    /**
     * Returns whether the teleport countdown is cancelled when the player moves.
     */
    public boolean isDelayedTeleportCancelOnMove() {
        return getBoolean("delayed-teleport.cancel-on-move");
    }

    /**
     * Returns whether operators bypass the delayed-teleport system.
     */
    public boolean isDelayedTeleportIgnoreOperators() {
        return getBoolean("delayed-teleport.ignore-operators");
    }

    /**
     * Returns the delay in seconds before the teleport completes.
     */
    public int getDelayedTeleportDelay() {
        return getInt("delayed-teleport.delay");
    }

    /**
     * Returns whether the boss-bar countdown is shown during delayed teleport.
     */
    public boolean isDelayedTeleportBossBarEnabled() {
        return getBoolean("delayed-teleport.boss-bar.enabled", true);
    }

    /**
     * Returns the price charged for using a delayed teleport.
     */
    public double getDelayedTeleportPrice() {
        return getDouble("delayed-teleport.price");
    }

    /**
     * A message template for the selection tool.
     */
    public String getSelectionToolMessage(String path) {
        return getString("selection-tool.messages." + path);
    }

    /**
     * Returns the display name of the selection tool item.
     */
    public String getSelectionToolItemName() {
        return getString("selection-tool.item.name");
    }

    /**
     * Returns the lore lines of the selection tool item.
     */
    public List<String> getSelectionToolItemLore() {
        return getStringList("selection-tool.item.lore");
    }

    /**
     * Returns the material type of the selection tool item.
     */
    public String getSelectionToolItemType() {
        return getString("selection-tool.item.type");
    }

    /**
     * Whether operators bypass a specific cooldown.
     */
    public boolean isCooldownIgnoreOperators(String key) {
        return getBoolean("cooldown." + key + ".ignore-operators", true);
    }

    /**
     * Returns the duration (in seconds) of a specific cooldown.
     */
    public int getCooldownValue(String key) {
        return getInt("cooldown." + key + ".value", 0);
    }

    /**
     * Whether private-chat messages are logged to console.
     */
    public boolean isLogPrivateChat() {
        return getBoolean("log-private-chat");
    }

    /**
     * Whether the target-region session should be automatically set when a player enters a region.
     */
    public boolean isAutoSetTargetRegion() {
        return getBoolean("autoset-target-region");
    }

    /**
     * Returns the list of world names that are completely excluded from region actions.
     */
    public List<String> getDisabledWorldsExact() {
        return getStringList("disabled-worlds-exact");
    }

    /**
     * Returns the list of regex patterns matching world names excluded from region actions.
     */
    public List<String> getDisabledWorldsPattern() {
        return getStringList("disabled-worlds-pattern");
    }

    /* Particle colors for region borders. */
    public enum DustColorType {
        OWNER("owner"),
        MEMBER("member"),
        VISITOR("visitor"),
        SUB_AREA("sub-area");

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
