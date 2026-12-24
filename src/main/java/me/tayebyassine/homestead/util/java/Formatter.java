package me.tayebyassine.homestead.util.java;

import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.plugins.IntegrationUtility;
import org.bukkit.*;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/* Formats text, time and numbers. */
public final class Formatter {
    /**
     * Applys placeholders to a string.
     *
     * @param string the string
     * @param placeholder the placeholder
     * @return the result
     */
    public static String applyPlaceholders(String string, Placeholder placeholder) {
        if (placeholder == null) placeholder = new Placeholder();

        Map<String, String> replacements = placeholder.build();

        return applyPlaceholders(string, replacements);
    }

    /* Applies the placeholders. */
    private static String applyPlaceholders(String string, Map<String, String> replacements) {
        if (string == null) {
            return "NULL";
        }

        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            string = string.replace(entry.getKey(), entry.getValue() == null ? "NULL" : entry.getValue());
        }

        return string;
    }

    /**
     * Returns a readable {@link Location} string.
     *
     * @param location the location
     * @return the location
     */
    public static String getLocation(Location location) {
        World world = location.getWorld();

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterLocation(),
                new Placeholder()
                        .add("{world}", world == null ? "UnknownWorld" : world.getName())
                        .add("{x}", NumberUtils.truncate(location.getX()))
                        .add("{y}", NumberUtils.truncate(location.getY()))
                        .add("{z}", NumberUtils.truncate(location.getZ()))
        );
    }

    /**
     * Returns a readable {@link Chunk} string.
     *
     * @param chunk the chunk
     * @return the location chunk
     */
    public static String getLocationChunk(Chunk chunk) {
        World world = chunk.getWorld();

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterChunk(),
                new Placeholder()
                        .add("{world}", world.getName())
                        .add("{x}", NumberUtils.truncate(chunk.getX()))
                        .add("{z}", NumberUtils.truncate(chunk.getZ()))
        );
    }

    /**
     * Returns a readable balance string.
     *
     * @param amount the amount
     * @return the balance
     */
    public static String getBalance(double amount) {
        String balance = NumberUtils.convertToBalance(amount);
        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterBalance();

        return format.replace("{balance}", balance);
    }

    /**
     * Returns a readable date/timestamp string.
     *
     * @param date the date
     * @return the date
     */
    public static String getDate(long date) {
        String pattern = Resources.<LanguageFile>get(ResourceType.Language).getFormatterDateFormat();
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat(pattern);

        String formatted = simpleDateFormat.format(date);
        String dateWithAgo = Resources.<LanguageFile>get(ResourceType.Language).getFormatterDate();

        Placeholder placeholder = new Placeholder()
                .add("{date}", formatted)
                .add("{time-ago}", getAgo(date));

        return applyPlaceholders(dateWithAgo, placeholder);
    }

    /**
     * Returns a readable rate string.
     *
     * @param rate the rate
     * @return the rating
     */
    public static String getRating(double rate) {
        return getRating(Math.round((float) rate));
    }

    /**
     * Returns a readable rate string.
     *
     * @param rate the rate
     * @return the rating
     */
    public static String getRating(int rate) {
        if (rate == 0 || rate > 5) {
            return getNone();
        }

        String star = Resources.<LanguageFile>get(ResourceType.Language).getVariableStar();

        return getStarColor(rate) + star.repeat(rate);
    }

    /* Returns the star color. */
    private static String getStarColor(int rate) {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariableStarColor(rate);
    }

    /**
     * Returns a readable remaining time string.
     *
     * @param time the time
     * @return the remaining time
     */
    public static String getRemainingTime(long time) {
        long currentTime = System.currentTimeMillis();

        long differenceMillis = time - currentTime;
        long totalSeconds = differenceMillis / 1000;

        long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        long hours = remaining / 3600;
        remaining = remaining % 3600;

        long minutes = remaining / 60;
        long seconds = remaining % 60;

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterDuration(),
                new Placeholder()
                        .add("{d}", days)
                        .add("{h}", hours)
                        .add("{m}", minutes)
                        .add("{s}", seconds)
        );
    }

    /**
     * Returns a readable duration string from milliseconds.
     *
     * @param millis the millis
     * @return the duration
     */
    public static String getDuration(long millis) {
        if (millis <= 0) {
            return getPermanent();
        }

        long totalSeconds = millis / 1000;

        long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        long hours = remaining / 3600;
        remaining = remaining % 3600;

        long minutes = remaining / 60;
        long seconds = remaining % 60;

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterDuration(),
                new Placeholder()
                        .add("{d}", days)
                        .add("{h}", hours)
                        .add("{m}", minutes)
                        .add("{s}", seconds)
        );
    }

    /**
     * Returns a readable {@link OfflinePlayer}'s playtime string.
     *
     * @param player the player
     * @return the player playtime
     */
    public static String getPlayerPlaytime(OfflinePlayer player) {
        long totalMinutes = getPlayerMinutes(player);
        long totalSeconds = totalMinutes * 60;

        long days = totalSeconds / 86400;
        long remainingSeconds = totalSeconds % 86400;

        long hours = remainingSeconds / 3600;
        remainingSeconds %= 3600;

        long minutes = remainingSeconds / 60;
        long seconds = remainingSeconds % 60;

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterDuration(),
                new Placeholder()
                        .add("{d}", days)
                        .add("{h}", hours)
                        .add("{m}", minutes)
                        .add("{s}", seconds)
        );
    }

    /* Returns the player minutes. */
    private static long getPlayerMinutes(OfflinePlayer player) {
        return player.getStatistic(Statistic.PLAY_ONE_MINUTE) / (20L * 60L);
    }

    /* Formats the pagination menu title. */
    public static String formatPaginationMenuTitle(String title, int currentPage, int totalPages) {
        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterGuiPaginationTitle(),
                new Placeholder()
                        .add("{title}", title)
                        .add("{current-page}", currentPage)
                        .add("{total-pages}", totalPages)
        );
    }

    /**
     * Format a private region chat message.
     *
     * @param region the region
     * @param sender the sender
     * @param message the message
     * @return the result
     */
    public static String formatPrivateChat(Land region, Player sender, String message) {
        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPrivateChat();

        if (format != null && IntegrationUtility.isEnabled(IntegrationUtility.Integration.PAPI)) {
            format = ColorTranslator.sectionToAmpersand(me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(sender, format));
        }

        String displayName = region.getDisplayName();

        format = applyPlaceholders(
                format,
                new Placeholder()
                        .add("{region}", region.getName())
                        .add("{region-displayname}", displayName == null || displayName.isEmpty() ? region.getName() : displayName)
                        .add("{sender}", sender.getName())
        );

        return format.replace("{message}", message);
    }

    /**
     * Returns a readable list of regions that a player owns.
     *
     * @param player the player
     * @return the player owned regions
     */
    public static String getPlayerOwnedRegions(OfflinePlayer player) {
        List<Land> regions = RegionManager.getRegionsOwnedByPlayer(player);

        if (regions.isEmpty()) {
            return getNone();
        }

        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerRegions();

        return regions.stream()
                .map((region) -> format.replace("{region}", region.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerRegionsJoining()));
    }

    /**
     * Returns a readable list of regions trusting a player.
     *
     * @param player the player
     * @return the player trusted regions
     */
    public static String getPlayerTrustedRegions(OfflinePlayer player) {
        List<Land> regions = RegionManager.getRegionsHasPlayerAsMember(player);

        if (regions.isEmpty()) {
            return getNone();
        }

        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerRegions();

        return regions.stream()
                .map((region) -> format.replace("{region}", region.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerRegionsJoining()));
    }

    /**
     * Returns a readable list of members of a region.
     *
     * @param region the region
     * @return the members of region
     */
    public static String getMembersOfRegion(Land region) {
        List<LandMember> members = MemberManager.getMembersOfRegion(region);

        if (members.isEmpty()) {
            return getNone();
        }

        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterRegionMembers();

        return members.stream()
                .map((member) -> format.replace("{playername}",
                                member.getPlayerName()
                        )
                )
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterRegionMembersJoining()));
    }

    /**
     * Returns a readable list of regions in a war.
     *
     * @param war the war
     * @return the regions of war
     */
    public static String getRegionsOfWar(War war) {
        List<Land> regions = war.getLands();

        if (regions.isEmpty()) {
            return getNone();
        }

        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterWarRegions();

        return regions.stream()
                .map((region) -> format.replace("{region}", region.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterWarRegionsJoining()));
    }

    /* Returns the text for an empty value. */
    public static String getNone() {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariableNone();
    }

    /* Returns the text for an unknown value. */
    public static String getNA() {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariableNa();
    }

    /* Returns the text for a permanent value. */
    public static String getPermanent() {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariablePermanent();
    }

    /* Returns the text for a never value. */
    public static String getNever() {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariableNever();
    }

    /* Returns the text for a boolean value. */
    public static String getBoolean(boolean value) {
        return value ? Resources.<LanguageFile>get(ResourceType.Language).getVariableIsTrue() : Resources.<LanguageFile>get(ResourceType.Language).getVariableIsFalse();
    }

    /* Returns the text for a toggle value. */
    public static String getToggle(boolean value) {
        return value ? Resources.<LanguageFile>get(ResourceType.Language).getVariableIsEnabled() : Resources.<LanguageFile>get(ResourceType.Language).getVariableIsDisabled();
    }

    /* Returns the flag state. */
    public static String getFlagState(boolean value) {
        return value ? Resources.<LanguageFile>get(ResourceType.Language).getVariableFlagSet() : Resources.<LanguageFile>get(ResourceType.Language).getVariableFlagUnset();
    }

    /**
     * Returns the player status; Online , Offline , or server Banned .
     *
     * @param player the player
     * @return the player status
     */
    public static String getPlayerStatus(OfflinePlayer player) {
        return Bukkit.getBannedPlayers().contains(player) ? Resources.<LanguageFile>get(ResourceType.Language).getVariableBanned()
                : (player.isOnline() ? Resources.<LanguageFile>get(ResourceType.Language).getVariableOnline()
                : Resources.<LanguageFile>get(ResourceType.Language).getVariableOffline());
    }

    /**
     * Returns a readable duration "ago" string.
     *
     * @param time the time
     * @return the ago
     */
    public static String getAgo(long time) {
        long currentTime = System.currentTimeMillis();

        long differenceMillis = currentTime - time;
        long totalSeconds = differenceMillis / 1000;

        long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        long hours = remaining / 3600;
        remaining = remaining % 3600;

        long minutes = remaining / 60;
        long seconds = remaining % 60;

        if (days != 0) {
            return Resources.<LanguageFile>get(ResourceType.Language).getFormatterAgoDays().replace("{v}", String.valueOf(Math.abs(days)));
        }

        if (hours != 0) {
            return Resources.<LanguageFile>get(ResourceType.Language).getFormatterAgoHours().replace("{v}", String.valueOf(Math.abs(hours)));
        }

        if (minutes != 0) {
            return Resources.<LanguageFile>get(ResourceType.Language).getFormatterAgoMinutes().replace("{v}", String.valueOf(Math.abs(minutes)));
        }

        return Resources.<LanguageFile>get(ResourceType.Language).getFormatterAgoSeconds().replace("{v}", String.valueOf(Math.abs(seconds)));
    }
}
