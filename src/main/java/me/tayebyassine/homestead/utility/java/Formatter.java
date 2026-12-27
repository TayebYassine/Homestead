package me.tayebyassine.homestead.utility.java;

import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.plugin.IntegrationUtility;
import org.bukkit.*;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/* Formats text, time and numbers. */
public final class Formatter {
    private Formatter() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Apply placeholders to a string.
     *
     * @param string Input string.
     * @param placeholder Placeholder values to apply.
     * @return String with placeholders applied.
     */
    public static String applyPlaceholders(String string, Placeholder placeholder) {
        if (placeholder == null) placeholder = new Placeholder();

        final Map<String, String> replacements = placeholder.build();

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
     * @param location Target location.
     * @return Readable {@link Location} string.
     */
    public static String getLocation(Location location) {
        final World world = location.getWorld();

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterLocation(),
                new Placeholder()
                        .add("{world}", world == null ? "UnknownWorld" : world.getName())
                        .add("{x}", NumberUtility.truncate(location.getX()))
                        .add("{y}", NumberUtility.truncate(location.getY()))
                        .add("{z}", NumberUtility.truncate(location.getZ()))
        );
    }

    /**
     * Returns a readable {@link Chunk} string.
     *
     * @param chunk Target chunk.
     * @return Readable {@link Chunk} string.
     */
    public static String getLocationChunk(Chunk chunk) {
        final World world = chunk.getWorld();

        return applyPlaceholders(
                Resources.<LanguageFile>get(ResourceType.Language).getFormatterChunk(),
                new Placeholder()
                        .add("{world}", world.getName())
                        .add("{x}", NumberUtility.truncate(chunk.getX()))
                        .add("{z}", NumberUtility.truncate(chunk.getZ()))
        );
    }

    /**
     * Returns a readable balance string.
     *
     * @param amount Balance amount.
     * @return Readable balance string.
     */
    public static String getBalance(double amount) {
        final String balance = NumberUtility.convertToBalance(amount);
        final String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterBalance();

        return format.replace("{balance}", balance);
    }

    /**
     * Returns a readable date/timestamp string.
     *
     * @param date Date to format.
     * @return Readable date/timestamp string.
     */
    public static String getDate(long date) {
        final String pattern = Resources.<LanguageFile>get(ResourceType.Language).getFormatterDateFormat();
        final SimpleDateFormat simpleDateFormat = new SimpleDateFormat(pattern);

        final String formatted = simpleDateFormat.format(date);
        final String dateWithAgo = Resources.<LanguageFile>get(ResourceType.Language).getFormatterDate();

        final Placeholder placeholder = new Placeholder()
                .add("{date}", formatted)
                .add("{time-ago}", getAgo(date));

        return applyPlaceholders(dateWithAgo, placeholder);
    }

    /**
     * Returns a readable rate string.
     *
     * @param rate Rating value.
     * @return Readable rate string.
     */
    public static String getRating(double rate) {
        return getRating(Math.round((float) rate));
    }

    /**
     * Returns a readable rate string.
     *
     * @param rate Rating value.
     * @return Readable rate string.
     */
    public static String getRating(int rate) {
        if (rate == 0 || rate > 5) {
            return getNone();
        }

        final String star = Resources.<LanguageFile>get(ResourceType.Language).getVariableStar();

        return getStarColor(rate) + star.repeat(rate);
    }

    /* Returns the star color. */
    private static String getStarColor(int rate) {
        return Resources.<LanguageFile>get(ResourceType.Language).getVariableStarColor(rate);
    }

    /**
     * Returns a readable remaining time string.
     *
     * @param time Timestamp in milliseconds.
     * @return Readable remaining time string.
     */
    public static String getRemainingTime(long time) {
        final long currentTime = System.currentTimeMillis();

        final long differenceMillis = time - currentTime;
        final long totalSeconds = differenceMillis / 1000;

        final long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        final long hours = remaining / 3600;
        remaining = remaining % 3600;

        final long minutes = remaining / 60;
        final long seconds = remaining % 60;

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
     * @param millis Duration in milliseconds.
     * @return Readable duration string from milliseconds.
     */
    public static String getDuration(long millis) {
        if (millis <= 0) {
            return getPermanent();
        }

        final long totalSeconds = millis / 1000;

        final long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        final long hours = remaining / 3600;
        remaining = remaining % 3600;

        final long minutes = remaining / 60;
        final long seconds = remaining % 60;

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
     * @param player Target player.
     * @return Readable {@link OfflinePlayer}'s playtime string.
     */
    public static String getPlayerPlaytime(OfflinePlayer player) {
        final long totalMinutes = getPlayerMinutes(player);
        final long totalSeconds = totalMinutes * 60;

        final long days = totalSeconds / 86400;
        long remainingSeconds = totalSeconds % 86400;

        final long hours = remainingSeconds / 3600;
        remainingSeconds %= 3600;

        final long minutes = remainingSeconds / 60;
        final long seconds = remainingSeconds % 60;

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
     * Format a private land chat message.
     *
     * @param land Target land.
     * @param sender Player who sent the message.
     * @param message Message to format.
     * @return Formatted Private land chat message.
     */
    public static String formatPrivateChat(Land land, Player sender, String message) {
        String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPrivateChat();

        if (format != null && IntegrationUtility.isEnabled(IntegrationUtility.Integration.PAPI)) {
            format = ColorTranslator.sectionToAmpersand(me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(sender, format));
        }

        final String displayName = land.getDisplayName();

        format = applyPlaceholders(
                format,
                new Placeholder()
                        .add("{land}", land.getName())
                        .add("{land-displayname}", displayName == null || displayName.isEmpty() ? land.getName() : displayName)
                        .add("{sender}", sender.getName())
        );

        return format.replace("{message}", message);
    }

    /**
     * Returns a readable list of lands that a player owns.
     *
     * @param player Target player.
     * @return Readable list of lands that a player owns.
     */
    public static String getPlayerOwnedLands(OfflinePlayer player) {
        final List<Land> lands = LandManager.getLandsOwnedByPlayer(player);

        if (lands.isEmpty()) {
            return getNone();
        }

        final String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerLands();

        return lands.stream()
                .map((land) -> format.replace("{land}", land.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerLandsJoining()));
    }

    /**
     * Returns a readable list of lands trusting a player.
     *
     * @param player Target player.
     * @return Readable list of lands trusting a player.
     */
    public static String getPlayerTrustedLands(OfflinePlayer player) {
        final List<Land> lands = LandManager.getLandsHasPlayerAsMember(player);

        if (lands.isEmpty()) {
            return getNone();
        }

        final String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerLands();

        return lands.stream()
                .map((land) -> format.replace("{land}", land.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterPlayerLandsJoining()));
    }

    /**
     * Returns a readable list of members of a land.
     *
     * @param land Target land.
     * @return Readable list of members of a land.
     */
    public static String getMembersOfLand(Land land) {
        final List<Member> members = MemberManager.getMembersOfLand(land);

        if (members.isEmpty()) {
            return getNone();
        }

        final String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterLandMembers();

        return members.stream()
                .map((member) -> format.replace("{playername}",
                                member.getPlayerName()
                        )
                )
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterLandMembersJoining()));
    }

    /**
     * Returns a readable list of lands in a war.
     *
     * @param war Target war.
     * @return Readable list of lands in a war.
     */
    public static String getLandsOfWar(War war) {
        final List<Land> lands = war.getLands();

        if (lands.isEmpty()) {
            return getNone();
        }

        final String format = Resources.<LanguageFile>get(ResourceType.Language).getFormatterWarLands();

        return lands.stream()
                .map((land) -> format.replace("{land}", land.getName()))
                .collect(Collectors.joining(Resources.<LanguageFile>get(ResourceType.Language).getFormatterWarLandsJoining()));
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
     * @param player Target player.
     * @return Player status; Online , Offline , or server Banned .
     */
    public static String getPlayerStatus(OfflinePlayer player) {
        return Bukkit.getBannedPlayers().contains(player) ? Resources.<LanguageFile>get(ResourceType.Language).getVariableBanned()
                : (player.isOnline() ? Resources.<LanguageFile>get(ResourceType.Language).getVariableOnline()
                : Resources.<LanguageFile>get(ResourceType.Language).getVariableOffline());
    }

    /**
     * Returns a readable duration "ago" string.
     *
     * @param time Timestamp in milliseconds.
     * @return Readable duration "ago" string.
     */
    public static String getAgo(long time) {
        final long currentTime = System.currentTimeMillis();

        final long differenceMillis = currentTime - time;
        final long totalSeconds = differenceMillis / 1000;

        final long days = totalSeconds / 86400;
        long remaining = totalSeconds % 86400;

        final long hours = remaining / 3600;
        remaining = remaining % 3600;

        final long minutes = remaining / 60;
        final long seconds = remaining % 60;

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
