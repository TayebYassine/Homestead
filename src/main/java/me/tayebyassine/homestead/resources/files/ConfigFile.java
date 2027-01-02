package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * Typed accessor for {@code config.yml}.
 */
public final class ConfigFile extends ResourceFile {

    /* Creates a new ConfigFile instance. */
    public ConfigFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Returns the active language locale code, defaulting to {@code "en-US"}.
     *
     * @return Active language locale code, defaulting to {@code "en-US"}.
     */
    public String getLanguageSetting() {
        return getString("language", "en-US");
    }

    /**
     * Returns the active menus locale code, defaulting to {@code "en-US"}.
     *
     * @return Active menus locale code, defaulting to {@code "en-US"}.
     */
    public String getMenusSetting() {
        return getString("menus", "en-US");
    }

    /**
     * Returns whether debug logging is enabled.
     *
     * @return Whether debug logging is enabled.
     */
    public boolean isDebugEnabled() {
        return getBoolean("debug");
    }

    /**
     * Returns whether anonymous usage statistics (bStats and FastStats) are enabled.
     *
     * @return Whether anonymous usage statistics (bStats and FastStats) are enabled.
     */
    public boolean isMetricsEnabled() {
        return getBoolean("metrics", true);
    }

    /**
     * Returns the cache refresh interval in minutes.
     *
     * @return Cache refresh interval in minutes.
     */
    public int getCacheInterval() {
        return getInt("cache-interval", 30);
    }

    /**
     * Returns the database backend provider name.
     *
     * @return Database backend provider name.
     */
    public String getDatabaseProvider() {
        return getString("database.provider", "sqlite");
    }

    /**
     * Returns whether FAWE chunk regeneration is enabled for land operations.
     *
     * @return Whether FAWE chunk regeneration is enabled for land operations.
     */
    public boolean regenerateChunksWithFAWE() {
        return getBoolean("fastasyncworldedit.regenerate-chunks.enabled");
    }

    /**
     * Returns the max chunk regenerations allowed for each world.
     *
     * @return Max chunk regenerations allowed for each world.
     */
    public int getChunkRegenerationMaxPerWorld() {
        return getInt("fastasyncworldedit.regenerate-chunks.max-regen", 3);
    }

    /**
     * Returns the names of the worlds where chunks can be regenerated.
     *
     * @return Names of the worlds where chunks can be regenerated.
     */
    public List<String> getChunkRegenerationWorlds() {
        return getStringList("fastasyncworldedit.regenerate-chunks.worlds");
    }

    /**
     * Returns whether WorldGuard protected regions block claiming.
     *
     * @return Whether WorldGuard protected regions block claiming.
     */
    public boolean protectWorldGuardRegions() {
        return getBoolean("worldguard.protected-regions.enabled");
    }

    /**
     * Returns the names of the WorldGuard regions that block claiming.
     *
     * @return Names of the WorldGuard regions that block claiming.
     */
    public List<String> getWorldGuardProtectedRegions() {
        return getStringList("worldguard.protected-regions.regions");
    }

    /**
     * Returns whether dynamic maps are enabled.
     *
     * @return Whether dynamic maps are enabled.
     */
    public boolean isDynamicMapsEnabled() {
        return getBoolean("dynamic-maps.enabled");
    }

    /**
     * Returns the dynamic maps update interval in seconds.
     *
     * @return Dynamic maps update interval in seconds.
     */
    public int getDynamicMapsUpdateInterval() {
        return getInt("dynamic-maps.update-interval", 60);
    }

    /**
     * Returns whether custom map icons are enabled on dynamic maps.
     *
     * @return Whether custom map icons are enabled on dynamic maps.
     */
    public boolean isDynamicMapsIconsEnabled() {
        return getBoolean("dynamic-maps.icons.enabled");
    }

    /**
     * Returns the default map icon key.
     *
     * @return Default map icon key.
     */
    public String getDynamicMapsIconsDefault() {
        return getString("dynamic-maps.icons.default");
    }

    /**
     * Returns the configured map icon keys.
     *
     * @return Configured map icon keys.
     */
    public List<String> getDynamicMapsIconKeys() {
        return getKeysUnderPath("dynamic-maps.icons.list");
    }

    /**
     * Returns the material or identifier for a map icon.
     *
     * @param icon Icon item.
     * @return Material or identifier for a map icon.
     */
    public String getDynamicMapsIconValue(String icon) {
        return getString("dynamic-maps.icons.list." + icon);
    }

    /**
     * Returns whether BlueMap markers render as 2D.
     *
     * @return Whether BlueMap markers render as 2D.
     */
    public boolean isBlueMapUse2dMarkers() {
        return getBoolean("dynamic-maps.bluemap.use-2d-markers");
    }

    /**
     * Returns whether the Discord webhook integration is enabled.
     *
     * @return Whether the Discord webhook integration is enabled.
     */
    public boolean isDiscordEnabled() {
        return getBoolean("discord.enabled");
    }

    /**
     * Returns the Discord webhook URL for event notifications.
     *
     * @return Discord webhook URL for event notifications.
     */
    public String getDiscordWebhookURL() {
        return getString("discord.webhook_url");
    }

    /**
     * Returns whether a Discord webhook event is enabled.
     *
     * @param eventName Name of the event.
     * @return Whether a Discord webhook event is enabled.
     */
    public boolean isDiscordEventEnabled(String eventName) {
        return getBoolean("discord.events." + eventName + ".enabled");
    }

    /**
     * Returns the message template for a Discord webhook event.
     *
     * @param eventName Name of the event.
     * @return Message template for a Discord webhook event.
     */
    public String getDiscordEventMessage(String eventName) {
        return getString("discord.events." + eventName + ".message");
    }

    /**
     * Returns the PlaceholderAPI default shown when no land context is available.
     *
     * @param key Configuration key.
     * @return PlaceholderAPI default shown when no land context is available.
     */
    public String getPlaceholderDefault(String key) {
        return getString("placeholderapi.default." + key);
    }
}
