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
     *
     * @return the result
     */
    public boolean isCleanStartupEnabled() {
        return getBoolean("clean-startup", true);
    }

    /**
     * Returns whether trust acceptance is skipped.
     *
     * @return the result
     */
    public boolean isInstantTrustSystemEnabled() {
        return getBoolean("special-feat.ignore-trust-acceptance-system");
    }

    /**
     * Returns whether players are teleported back to region spawn when entering the End exit portal.
     *
     * @return the result
     */
    public boolean teleportPlayersBackToTegionSpawnWhenEnteringEndExitPortal() {
        return getBoolean("special-feat.teleport-players-back-to-region-spawn-when-entering-end-exit-portal");
    }

    /**
     * Returns whether region protection is ignored for actions in disabled worlds.
     *
     * @return the result
     */
    public boolean isRegionProtectionDisabledInDisabledWorlds() {
        return getBoolean("special-feat.ignore-region-protection-if-action-in-disabled-world");
    }

    /**
     * Returns whether TNT only explodes below sea level inside regions.
     *
     * @return the result
     */
    public boolean isTntRestrictedToBelowSeaLevel() {
        return getBoolean("special-feat.tnt-explodes-only-below-sea-level");
    }

    /**
     * Returns the price charged per claimed chunk.
     *
     * @return the chunk price
     */
    public double getChunkPrice() {
        return getDouble("chunk-price");
    }

    /**
     * Returns whether the join welcome message is enabled.
     *
     * @return the result
     */
    public boolean isWelcomeMessageEnabled() {
        return getBoolean("welcome-message.enabled");
    }

    /**
     * Returns the welcome message sent to players on join.
     *
     * @return the welcome message
     */
    public String getWelcomeMessage() {
        return getString("welcome-message.message");
    }

    /**
     * Returns whether the welcome-sign feature is enabled.
     *
     * @return the result
     */
    public boolean isWelcomeSignEnabled() {
        return getBoolean("welcome-signs.enabled");
    }

    /**
     * Returns whether enter/exit region messages are enabled.
     *
     * @return the result
     */
    public boolean isEnterExitRegionMessageEnabled() {
        return getBoolean("enter-exit-region-message.enabled");
    }

    /**
     * Returns the message delivery type, such as {@code "chat"} or {@code "title"}.
     *
     * @return the enter exit region message type
     */
    public String getEnterExitRegionMessageType() {
        return getString("enter-exit-region-message.type");
    }

    /**
     * Returns the title lines shown when a player enters a region.
     *
     * @return the region enter title
     */
    public List<String> getRegionEnterTitle() {
        return getStringList("enter-exit-region-message.messages.enter.title");
    }

    /**
     * Returns the action-bar message shown when a player enters a region.
     *
     * @return the region enter actionbar
     */
    public String getRegionEnterActionbar() {
        return getString("enter-exit-region-message.messages.enter.actionbar");
    }

    /**
     * Returns the chat message shown when a player enters a region.
     *
     * @return the region enter chat
     */
    public String getRegionEnterChat() {
        return getString("enter-exit-region-message.messages.enter.chat");
    }

    /**
     * Returns the title lines shown when a player exits a region.
     *
     * @return the region exit title
     */
    public List<String> getRegionExitTitle() {
        return getStringList("enter-exit-region-message.messages.exit.title");
    }

    /**
     * Returns the action-bar message shown when a player exits a region.
     *
     * @return the region exit actionbar
     */
    public String getRegionExitActionbar() {
        return getString("enter-exit-region-message.messages.exit.actionbar");
    }

    /**
     * Returns the chat message shown when a player exits a region.
     *
     * @return the region exit chat
     */
    public String getRegionExitChat() {
        return getString("enter-exit-region-message.messages.exit.chat");
    }

    /**
     * Returns whether the chunk-border visualisation is enabled.
     *
     * @return the result
     */
    public boolean isBordersEnabled() {
        return getBoolean("borders.enabled");
    }

    /**
     * Returns the block type used for chunk borders.
     *
     * @return the borders block type
     */
    public String getBordersBlockType() {
        return getString("borders.block-type");
    }

    /**
     * Returns the RGB colour for a dust-colour type, falling back to white when three values are not
     * configured.
     *
     * @param type the type
     * @return the dust color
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
     *
     * @return the dust size
     */
    public float getDustSize() {
        return getFloat("borders.dust-size", 3.0F);
    }

    /**
     * Returns whether the adjacent-chunks rule auto-claims neighbouring chunks.
     *
     * @return the result
     */
    public boolean isAdjacentChunksRuleEnabled() {
        return getBoolean("adjacent-chunks");
    }

    /**
     * Returns whether the sub-area system is enabled.
     *
     * @return the result
     */
    public boolean isSubAreasEnabled() {
        return getBoolean("sub-areas.enabled");
    }

    /**
     * Returns whether the member-reward system is enabled.
     *
     * @return the result
     */
    public boolean isRewardsEnabled() {
        return getBoolean("rewards.enabled");
    }

    /**
     * Returns the chunk bonus awarded per trusted member.
     *
     * @return the reward chunks per member
     */
    public int getRewardChunksPerMember() {
        return getInt("rewards.for-each-member.chunks", 0);
    }

    /**
     * Returns the sub-area bonus awarded per trusted member.
     *
     * @return the reward sub areas per member
     */
    public int getRewardSubAreasPerMember() {
        return getInt("rewards.for-each-member.subareas", 0);
    }

    /**
     * Returns the play-time reward definitions.
     *
     * @return the rewards by playtime
     */
    @SuppressWarnings("unchecked")
    public List<Map<?, ?>> getRewardsByPlaytime() {
        return getConfig().getMapList("rewards.by-playtime");
    }

    /**
     * Returns whether the region barrel-storage feature is enabled.
     *
     * @return the result
     */
    public boolean isRegionStorageEnabled() {
        return getBoolean("storage.enabled");
    }

    /**
     * Returns the storage barrel size, falling back to {@code 27} when the configured size is invalid.
     *
     * @return the region storage size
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
     *
     * @return the result
     */
    public boolean isRentingEnabled() {
        return getBoolean("renting.enabled");
    }

    /**
     * Returns the default rent price per chunk.
     *
     * @return the default rent price
     */
    public double getDefaultRentPrice() {
        return getDouble("renting.price.default", 1500.0);
    }

    /**
     * Returns the minimum allowed rent price per chunk.
     *
     * @return the min rent price
     */
    public double getMinRentPrice() {
        return getDouble("renting.price.min", 500.0);
    }

    /**
     * Returns the maximum allowed rent price per chunk.
     *
     * @return the max rent price
     */
    public double getMaxRentPrice() {
        return getDouble("renting.price.max", 10_000_000.0);
    }

    /**
     * Returns the default rent duration in days.
     *
     * @return the default rent days
     */
    public int getDefaultRentDays() {
        return getInt("renting.duration.default", 7);
    }

    /**
     * Returns the minimum allowed rent duration in days.
     *
     * @return the min rent days
     */
    public int getMinRentDays() {
        return getInt("renting.duration.min", 1);
    }

    /**
     * Returns the maximum allowed rent duration in days.
     *
     * @return the max rent days
     */
    public int getMaxRentDays() {
        return getInt("renting.duration.max", 84);
    }

    /**
     * Returns the default security deposit amount.
     *
     * @return the default security deposit
     */
    public double getDefaultSecurityDeposit() {
        return getDouble("renting.security-deposit.default", 500.0);
    }

    /**
     * Returns the minimum allowed security deposit.
     *
     * @return the min security deposit
     */
    public double getMinSecurityDeposit() {
        return getDouble("renting.security-deposit.min", 0.0);
    }

    /**
     * Returns the maximum allowed security deposit.
     *
     * @return the max security deposit
     */
    public double getMaxSecurityDeposit() {
        return getDouble("renting.security-deposit.max", 100_000.0);
    }

    /**
     * Returns the number of days' notice required before vacating a rented region.
     *
     * @return the notice to vacate days
     */
    public int getNoticeToVacateDays() {
        return getInt("renting.notice-to-vacate", 3);
    }

    /**
     * Returns whether the member-tax system is enabled.
     *
     * @return the result
     */
    public boolean isTaxesEnabled() {
        return getBoolean("taxes.enabled");
    }

    /**
     * Returns the minimum allowed member tax rate.
     *
     * @return the min tax
     */
    public double getMinTax() {
        return getDouble("taxes.min-tax");
    }

    /**
     * Returns the maximum allowed member tax rate.
     *
     * @return the max tax
     */
    public double getMaxTax() {
        return getDouble("taxes.max-tax");
    }

    /**
     * Returns the interval in minutes between tax collection ticks.
     *
     * @return the tax timer
     */
    public int getTaxTimer() {
        return getInt("taxes.tax-timer");
    }

    /**
     * Returns whether the upkeep (region-cost) system is enabled.
     *
     * @return the result
     */
    public boolean isUpkeepEnabled() {
        return getBoolean("upkeep.enabled");
    }

    /**
     * Returns the interval in minutes between upkeep ticks.
     *
     * @return the upkeep timer
     */
    public int getUpkeepTimer() {
        return getInt("upkeep.upkeep-timer");
    }

    /**
     * Returns the upkeep cost charged per claimed chunk.
     *
     * @return the upkeep per chunk
     */
    public double getUpkeepPerChunk() {
        return getDouble("upkeep.per-chunk");
    }

    /**
     * Returns the delay in minutes before the first upkeep charge after a region is created.
     *
     * @return the start upkeep
     */
    public int getStartUpkeep() {
        return getInt("upkeep.start-upkeep");
    }

    /**
     * Returns whether the war system is enabled.
     *
     * @return the result
     */
    public boolean isWarsEnabled() {
        return getBoolean("wars.enabled");
    }

    /**
     * Returns the minimum war prize amount.
     *
     * @return the min war prize
     */
    public double getMinWarPrize() {
        return getDouble("wars.min-prize");
    }

    /**
     * Returns the maximum war prize amount.
     *
     * @return the max war prize
     */
    public double getMaxWarPrize() {
        return getDouble("wars.max-prize");
    }

    /**
     * Returns whether winners keep their inventory on death during a war.
     *
     * @return the result
     */
    public boolean isWarKeepInventory() {
        return getBoolean("wars.keep-inventory");
    }

    /**
     * Returns whether the winning player receives a player head on kill during a war.
     *
     * @return the result
     */
    public boolean isWarGiveHead() {
        return getBoolean("wars.give-head");
    }

    /**
     * Returns the broadcast delivery type for war events, such as {@code "chat"}.
     *
     * @return the war broadcast type
     */
    public String getWarBroadcastType() {
        return getString("wars.broadcast-type");
    }

    /**
     * Returns the player flags set to Allow during a war.
     *
     * @return the overridden flags during war
     */
    public List<String> getOverriddenFlagsDuringWar() {
        return getStringList("wars.override-flags");
    }

    /**
     * Returns whether ownership wager wars are enabled.
     *
     * @return the result
     */
    public boolean isOwnershipWarsEnabled() {
        return getBoolean("wars.ownership-wars.enabled", true);
    }

    /**
     * Returns the default number of kills needed to win an ownership war.
     *
     * @return the default ownership kills to win
     */
    public int getDefaultOwnershipKillsToWin() {
        return getInt("wars.ownership-wars.default-kills-to-win", 10);
    }

    /**
     * Returns the default timeout in minutes for ownership wars.
     *
     * @return the default ownership timeout minutes
     */
    public int getDefaultOwnershipTimeoutMinutes() {
        return getInt("wars.ownership-wars.default-timeout-minutes", 60);
    }

    /**
     * Returns whether the delayed-teleport system is enabled.
     *
     * @return the result
     */
    public boolean isDelayedTeleportEnabled() {
        return getBoolean("delayed-teleport.enabled");
    }

    /**
     * Returns whether the teleport countdown is cancelled when the player moves.
     *
     * @return the result
     */
    public boolean isDelayedTeleportCancelOnMove() {
        return getBoolean("delayed-teleport.cancel-on-move");
    }

    /**
     * Returns whether operators bypass the delayed-teleport system.
     *
     * @return the result
     */
    public boolean isDelayedTeleportIgnoreOperators() {
        return getBoolean("delayed-teleport.ignore-operators");
    }

    /**
     * Returns the delay in seconds before the teleport completes.
     *
     * @return the delayed teleport delay
     */
    public int getDelayedTeleportDelay() {
        return getInt("delayed-teleport.delay");
    }

    /**
     * Returns whether the boss-bar countdown is shown during delayed teleport.
     *
     * @return the result
     */
    public boolean isDelayedTeleportBossBarEnabled() {
        return getBoolean("delayed-teleport.boss-bar.enabled", true);
    }

    /**
     * Returns the price charged for using a delayed teleport.
     *
     * @return the delayed teleport price
     */
    public double getDelayedTeleportPrice() {
        return getDouble("delayed-teleport.price");
    }

    /**
     * A message template for the selection tool.
     *
     * @param path the path
     * @return the selection tool message
     */
    public String getSelectionToolMessage(String path) {
        return getString("selection-tool.messages." + path);
    }

    /**
     * Returns the display name of the selection tool item.
     *
     * @return the selection tool item name
     */
    public String getSelectionToolItemName() {
        return getString("selection-tool.item.name");
    }

    /**
     * Returns the lore lines of the selection tool item.
     *
     * @return the selection tool item lore
     */
    public List<String> getSelectionToolItemLore() {
        return getStringList("selection-tool.item.lore");
    }

    /**
     * Returns the material type of the selection tool item.
     *
     * @return the selection tool item type
     */
    public String getSelectionToolItemType() {
        return getString("selection-tool.item.type");
    }

    /**
     * Whether operators bypass a specific cooldown.
     *
     * @param key the key
     * @return the result
     */
    public boolean isCooldownIgnoreOperators(String key) {
        return getBoolean("cooldown." + key + ".ignore-operators", true);
    }

    /**
     * Returns the duration (in seconds) of a specific cooldown.
     *
     * @param key the key
     * @return the cooldown value
     */
    public int getCooldownValue(String key) {
        return getInt("cooldown." + key + ".value", 0);
    }

    /**
     * Whether private-chat messages are logged to console.
     *
     * @return the result
     */
    public boolean isLogPrivateChat() {
        return getBoolean("log-private-chat");
    }

    /**
     * Whether the target-region session should be automatically set when a player enters a region.
     *
     * @return the result
     */
    public boolean isAutoSetTargetRegion() {
        return getBoolean("autoset-target-region");
    }

    /**
     * Returns the list of world names that are completely excluded from region actions.
     *
     * @return the disabled worlds exact
     */
    public List<String> getDisabledWorldsExact() {
        return getStringList("disabled-worlds-exact");
    }

    /**
     * Returns the list of regex patterns matching world names excluded from region actions.
     *
     * @return the disabled worlds pattern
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
