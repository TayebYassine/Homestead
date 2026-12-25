package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * Typed accessor for the active {@code languages/<locale>.yml} file.
 */
public final class LanguageFile extends ResourceFile {

    /* Creates a new LanguageFile instance. */
    public LanguageFile(File file) throws FileNotFoundException {
        super(file);
    }

    /* Returns the string value. */
    @Override
    public String getString(String path) {
        return getString(path, "NULL @ " + path);
    }

    /**
     * Returns the chat prefix prepended to every plugin message.
     *
     * @return Chat prefix prepended to every plugin message.
     */
    public String getPrefix() {
        return getString("prefix");
    }

    /**
     * Returns the default land description used when creating a new land.
     *
     * @return Default land description used when creating a new land.
     */
    public String getDefaultLandDescription() {
        return getString("common.default.land-description");
    }

    /**
     * Returns the default war description used when a war is declared.
     *
     * @return Default war description used when a war is declared.
     */
    public String getDefaultWarDescription() {
        return getString("common.default.war-description");
    }

    /**
     * Returns the default ban reason shown when no reason is provided.
     *
     * @return Default ban reason shown when no reason is provided.
     */
    public String getDefaultBanReason() {
        return getString("common.default.reason");
    }

    /**
     * Returns the list of messages broadcast when a war is declared.
     *
     * @param type Message type.
     * @return List of messages broadcast when a war is declared.
     */
    public List<String> getWarDeclarationMessages(War.WagerType type) {
        return switch (type) {
            case MONEY -> getStringList("common.war_declaration.money");
            case OWNERSHIP -> getStringList("common.war_declaration.ownership");
        };
    }

    /**
     * Returns the star character used for level display.
     *
     * @return Star character used for level display.
     */
    public String getVariableStar() {
        return getString("common.variables.star");
    }

    /**
     * Returns the star colour for a specific rating level.
     *
     * @param rate Rating value.
     * @return Star colour for a specific rating level.
     */
    public String getVariableStarColor(int rate) {
        return getString("common.variables.star-color." + rate);
    }

    /**
     * Returns the text shown when a value is not applicable.
     *
     * @return Text shown when a value is not applicable.
     */
    public String getVariableNone() {
        return getString("common.variables.none");
    }

    /**
     * Returns the text shown when a value is not available.
     *
     * @return Text shown when a value is not available.
     */
    public String getVariableNa() {
        return getString("common.variables.na");
    }

    /**
     * Returns the text shown for a permanent (non-expiring) duration.
     *
     * @return Text shown for a permanent (non-expiring) duration.
     */
    public String getVariablePermanent() {
        return getString("common.variables.permanent");
    }

    /**
     * Returns the text shown for a "never" timestamp.
     *
     * @return Text shown for a "never" timestamp.
     */
    public String getVariableNever() {
        return getString("common.variables.never");
    }

    /**
     * Boolean display text for {@code true}.
     *
     * @return Variable is true.
     */
    public String getVariableIsTrue() {
        return getString("common.variables.isTrue");
    }

    /**
     * Boolean display text for {@code false}.
     *
     * @return Variable is false.
     */
    public String getVariableIsFalse() {
        return getString("common.variables.isFalse");
    }

    /**
     * Enabled-state display text.
     *
     * @return Variable is enabled.
     */
    public String getVariableIsEnabled() {
        return getString("common.variables.isEnabled");
    }

    /**
     * Disabled-state display text.
     *
     * @return Variable is disabled.
     */
    public String getVariableIsDisabled() {
        return getString("common.variables.isDisabled");
    }

    /**
     * Text shown when a flag is set.
     *
     * @return Variable flag set.
     */
    public String getVariableFlagSet() {
        return getString("common.variables.flagSet");
    }

    /**
     * Text shown when a flag is unset.
     *
     * @return Variable flag unset.
     */
    public String getVariableFlagUnset() {
        return getString("common.variables.flagUnset");
    }

    /**
     * Returns the text shown for a banned player status.
     *
     * @return Text shown for a banned player status.
     */
    public String getVariableBanned() {
        return getString("common.variables.banned");
    }

    /**
     * Returns the text shown for an online player status.
     *
     * @return Text shown for an online player status.
     */
    public String getVariableOnline() {
        return getString("common.variables.online");
    }

    /**
     * Returns the text shown for an offline player status.
     *
     * @return Text shown for an offline player status.
     */
    public String getVariableOffline() {
        return getString("common.variables.offline");
    }

    /**
     * A common variable by its key name.
     *
     * @param name Name to look up.
     * @return Common variable.
     */
    public String getCommonVariable(String name) {
        return getString("common.variables." + name);
    }

    /**
     * Returns the format string for displaying a {@link org.bukkit.Location}.
     *
     * @return Format string for displaying a {@link org.bukkit.Location}.
     */
    public String getFormatterLocation() {
        return getString("formatters.location");
    }

    /**
     * Returns the format string for displaying a {@link org.bukkit.Chunk}.
     *
     * @return Format string for displaying a {@link org.bukkit.Chunk}.
     */
    public String getFormatterChunk() {
        return getString("formatters.chunk");
    }

    /**
     * Returns the format string for displaying a currency balance.
     *
     * @return Format string for displaying a currency balance.
     */
    public String getFormatterBalance() {
        return getString("formatters.balance");
    }

    /**
     * Returns the date / time pattern used by {@link java.text.SimpleDateFormat}.
     *
     * @return Date / time pattern used by {@link java.text.SimpleDateFormat}.
     */
    public String getFormatterDateFormat() {
        return getString("formatters.date-format");
    }

    /**
     * Returns the format string for displaying a timestamp with "ago" suffix.
     *
     * @return Format string for displaying a timestamp with "ago" suffix.
     */
    public String getFormatterDate() {
        return getString("formatters.date");
    }

    /**
     * Returns the format string for displaying a human-readable duration.
     *
     * @return Format string for displaying a human-readable duration.
     */
    public String getFormatterDuration() {
        return getString("formatters.duration");
    }

    /**
     * Returns the format string for GUI pagination titles.
     *
     * @return Format string for GUI pagination titles.
     */
    public String getFormatterGuiPaginationTitle() {
        return getString("formatters.gui-pagination-title");
    }

    /**
     * Returns the format string for private / party chat messages.
     *
     * @return Format string for private / party chat messages.
     */
    public String getFormatterPrivateChat() {
        return getString("formatters.private-chat");
    }

    /**
     * Returns the format string for a list of player lands.
     *
     * @return Format string for a list of player lands.
     */
    public String getFormatterPlayerLands() {
        return getString("formatters.player-lands");
    }

    /**
     * Returns the joining string between player land names.
     *
     * @return Joining string between player land names.
     */
    public String getFormatterPlayerLandsJoining() {
        return getString("formatters.player-lands-joining");
    }

    /**
     * Returns the format string for a list of land members.
     *
     * @return Format string for a list of land members.
     */
    public String getFormatterLandMembers() {
        return getString("formatters.land-members");
    }

    /**
     * Returns the joining string between land member names.
     *
     * @return Joining string between land member names.
     */
    public String getFormatterLandMembersJoining() {
        return getString("formatters.land-members-joining");
    }

    /**
     * Returns the format string for a list of war participant lands.
     *
     * @return Format string for a list of war participant lands.
     */
    public String getFormatterWarLands() {
        return getString("formatters.war-lands");
    }

    /**
     * Returns the joining string between war land names.
     *
     * @return Joining string between war land names.
     */
    public String getFormatterWarLandsJoining() {
        return getString("formatters.war-lands-joining");
    }

    /**
     * Returns the "ago" label for days.
     *
     * @return "Ago" label for days.
     */
    public String getFormatterAgoDays() {
        return getString("formatters.ago-days");
    }

    /**
     * Returns the "ago" label for hours.
     *
     * @return "Ago" label for hours.
     */
    public String getFormatterAgoHours() {
        return getString("formatters.ago-hours");
    }

    /**
     * Returns the "ago" label for minutes.
     *
     * @return "Ago" label for minutes.
     */
    public String getFormatterAgoMinutes() {
        return getString("formatters.ago-minutes");
    }

    /**
     * Returns the "ago" label for seconds.
     *
     * @return "Ago" label for seconds.
     */
    public String getFormatterAgoSeconds() {
        return getString("formatters.ago-seconds");
    }

    /**
     * All keys registered under the help command descriptions section.
     *
     * @return Help command description keys.
     */
    public List<String> getHelpCommandDescriptionKeys() {
        return getKeysUnderPath("command-descriptions");
    }

    /**
     * Returns the description text for a specific help command.
     *
     * @param key Configuration key.
     * @return Description text for a specific help command.
     */
    public String getHelpCommandDescription(String key) {
        return getString("command-descriptions." + key);
    }

    /**
     * Returns the format for a single help page entry.
     *
     * @return Format for a single help page entry.
     */
    public String getHelpEntryFormat() {
        return getString("commands.help.entry-format");
    }

    /**
     * Returns the hover text for the "previous page" button.
     *
     * @return Hover text for the "previous page" button.
     */
    public String getHelpPrevHover() {
        return getString("commands.help.prev-hover");
    }

    /**
     * Returns the label for the "previous page" button.
     *
     * @return Label for the "previous page" button.
     */
    public String getHelpPrev() {
        return getString("commands.help.prev");
    }

    /**
     * Returns the label for a disabled "previous page" button.
     *
     * @return Label for a disabled "previous page" button.
     */
    public String getHelpPrevDisabled() {
        return getString("commands.help.prev-disabled");
    }

    /**
     * Returns the hover text for the "next page" button.
     *
     * @return Hover text for the "next page" button.
     */
    public String getHelpNextHover() {
        return getString("commands.help.next-hover");
    }

    /**
     * Returns the label for the "next page" button.
     *
     * @return Label for the "next page" button.
     */
    public String getHelpNext() {
        return getString("commands.help.next");
    }

    /**
     * Returns the label for a disabled "next page" button.
     *
     * @return Label for a disabled "next page" button.
     */
    public String getHelpNextDisabled() {
        return getString("commands.help.next-disabled");
    }

    /**
     * Returns the footer text shown at the bottom of every help page.
     *
     * @return Footer text shown at the bottom of every help page.
     */
    public String getHelpFooter() {
        return getString("commands.help.footer");
    }

    /**
     * Returns the title lines shown for a specific input prompt.
     *
     * @param promptId Identifier of the input prompt.
     * @return Title lines shown for a specific input prompt.
     */
    public List<String> getInputPromptTitle(String promptId) {
        return getStringList("input." + promptId + ".title");
    }

    /**
     * Returns the chat message for a specific input prompt.
     *
     * @param promptId Identifier of the input prompt.
     * @return Chat message for a specific input prompt.
     */
    public String getInputPromptChat(String promptId) {
        return getString("input." + promptId + ".chat");
    }

    /**
     * Returns the action-bar message for a specific input prompt.
     *
     * @param promptId Identifier of the input prompt.
     * @return Action-bar message for a specific input prompt.
     */
    public String getInputPromptActionbar(String promptId) {
        return getString("input." + promptId + ".actionbar");
    }

    /**
     * Returns the log message template for a specific log type.
     *
     * @param logId ID of the log entry.
     * @return Log message template for a specific log type.
     */
    public String getLogMessage(String logId) {
        return getString("logs." + logId);
    }

    /**
     * Returns the variable placeholder text for the log author.
     *
     * @return Variable placeholder text for the log author.
     */
    public String getVariableLogAuthor() {
        return getString("common.variables.log-author");
    }

    /**
     * Returns the variable text for the rent vacate notice period.
     *
     * @return Variable text for the rent vacate notice period.
     */
    public String getVariableRentVacateNotice() {
        return getString("common.variables.rent-vacate-notice");
    }
}
