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
     * @return the prefix
     */
    public String getPrefix() {
        return getString("prefix");
    }

    /**
     * Returns the default region description used when creating a new region.
     *
     * @return the default region description
     */
    public String getDefaultRegionDescription() {
        return getString("common.default.region-description");
    }

    /**
     * Returns the default war description used when a war is declared.
     *
     * @return the default war description
     */
    public String getDefaultWarDescription() {
        return getString("common.default.war-description");
    }

    /**
     * Returns the default ban reason shown when no reason is provided.
     *
     * @return the default ban reason
     */
    public String getDefaultBanReason() {
        return getString("common.default.reason");
    }

    /**
     * Returns the list of messages broadcast when a war is declared.
     *
     * @param type the type
     * @return the war declaration messages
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
     * @return the variable star
     */
    public String getVariableStar() {
        return getString("common.variables.star");
    }

    /**
     * Returns the star colour for a specific rating level.
     *
     * @param rate the rate
     * @return the variable star color
     */
    public String getVariableStarColor(int rate) {
        return getString("common.variables.star-color." + rate);
    }

    /**
     * Returns the text shown when a value is not applicable.
     *
     * @return the variable none
     */
    public String getVariableNone() {
        return getString("common.variables.none");
    }

    /**
     * Returns the text shown when a value is not available.
     *
     * @return the variable na
     */
    public String getVariableNa() {
        return getString("common.variables.na");
    }

    /**
     * Returns the text shown for a permanent (non-expiring) duration.
     *
     * @return the variable permanent
     */
    public String getVariablePermanent() {
        return getString("common.variables.permanent");
    }

    /**
     * Returns the text shown for a "never" timestamp.
     *
     * @return the variable never
     */
    public String getVariableNever() {
        return getString("common.variables.never");
    }

    /**
     * Boolean display text for {@code true}.
     *
     * @return the variable is true
     */
    public String getVariableIsTrue() {
        return getString("common.variables.isTrue");
    }

    /**
     * Boolean display text for {@code false}.
     *
     * @return the variable is false
     */
    public String getVariableIsFalse() {
        return getString("common.variables.isFalse");
    }

    /**
     * Enabled-state display text.
     *
     * @return the variable is enabled
     */
    public String getVariableIsEnabled() {
        return getString("common.variables.isEnabled");
    }

    /**
     * Disabled-state display text.
     *
     * @return the variable is disabled
     */
    public String getVariableIsDisabled() {
        return getString("common.variables.isDisabled");
    }

    /**
     * Text shown when a flag is set.
     *
     * @return the variable flag set
     */
    public String getVariableFlagSet() {
        return getString("common.variables.flagSet");
    }

    /**
     * Text shown when a flag is unset.
     *
     * @return the variable flag unset
     */
    public String getVariableFlagUnset() {
        return getString("common.variables.flagUnset");
    }

    /**
     * Returns the text shown for a banned player status.
     *
     * @return the variable banned
     */
    public String getVariableBanned() {
        return getString("common.variables.banned");
    }

    /**
     * Returns the text shown for an online player status.
     *
     * @return the variable online
     */
    public String getVariableOnline() {
        return getString("common.variables.online");
    }

    /**
     * Returns the text shown for an offline player status.
     *
     * @return the variable offline
     */
    public String getVariableOffline() {
        return getString("common.variables.offline");
    }

    /**
     * A common variable by its key name.
     *
     * @param name the name
     * @return the common variable
     */
    public String getCommonVariable(String name) {
        return getString("common.variables." + name);
    }

    /**
     * Returns the format string for displaying a {@link org.bukkit.Location}.
     *
     * @return the formatter location
     */
    public String getFormatterLocation() {
        return getString("formatters.location");
    }

    /**
     * Returns the format string for displaying a {@link org.bukkit.Chunk}.
     *
     * @return the formatter chunk
     */
    public String getFormatterChunk() {
        return getString("formatters.chunk");
    }

    /**
     * Returns the format string for displaying a currency balance.
     *
     * @return the formatter balance
     */
    public String getFormatterBalance() {
        return getString("formatters.balance");
    }

    /**
     * Returns the date / time pattern used by {@link java.text.SimpleDateFormat}.
     *
     * @return the formatter date format
     */
    public String getFormatterDateFormat() {
        return getString("formatters.date-format");
    }

    /**
     * Returns the format string for displaying a timestamp with "ago" suffix.
     *
     * @return the formatter date
     */
    public String getFormatterDate() {
        return getString("formatters.date");
    }

    /**
     * Returns the format string for displaying a human-readable duration.
     *
     * @return the formatter duration
     */
    public String getFormatterDuration() {
        return getString("formatters.duration");
    }

    /**
     * Returns the format string for GUI pagination titles.
     *
     * @return the formatter gui pagination title
     */
    public String getFormatterGuiPaginationTitle() {
        return getString("formatters.gui-pagination-title");
    }

    /**
     * Returns the format string for private / party chat messages.
     *
     * @return the formatter private chat
     */
    public String getFormatterPrivateChat() {
        return getString("formatters.private-chat");
    }

    /**
     * Returns the format string for a list of player regions.
     *
     * @return the formatter player regions
     */
    public String getFormatterPlayerRegions() {
        return getString("formatters.player-regions");
    }

    /**
     * Returns the joining string between player region names.
     *
     * @return the formatter player regions joining
     */
    public String getFormatterPlayerRegionsJoining() {
        return getString("formatters.player-regions-joining");
    }

    /**
     * Returns the format string for a list of region members.
     *
     * @return the formatter region members
     */
    public String getFormatterRegionMembers() {
        return getString("formatters.region-members");
    }

    /**
     * Returns the joining string between region member names.
     *
     * @return the formatter region members joining
     */
    public String getFormatterRegionMembersJoining() {
        return getString("formatters.region-members-joining");
    }

    /**
     * Returns the format string for a list of war participant regions.
     *
     * @return the formatter war regions
     */
    public String getFormatterWarRegions() {
        return getString("formatters.war-regions");
    }

    /**
     * Returns the joining string between war region names.
     *
     * @return the formatter war regions joining
     */
    public String getFormatterWarRegionsJoining() {
        return getString("formatters.war-regions-joining");
    }

    /**
     * Returns the "ago" label for days.
     *
     * @return the formatter ago days
     */
    public String getFormatterAgoDays() {
        return getString("formatters.ago-days");
    }

    /**
     * Returns the "ago" label for hours.
     *
     * @return the formatter ago hours
     */
    public String getFormatterAgoHours() {
        return getString("formatters.ago-hours");
    }

    /**
     * Returns the "ago" label for minutes.
     *
     * @return the formatter ago minutes
     */
    public String getFormatterAgoMinutes() {
        return getString("formatters.ago-minutes");
    }

    /**
     * Returns the "ago" label for seconds.
     *
     * @return the formatter ago seconds
     */
    public String getFormatterAgoSeconds() {
        return getString("formatters.ago-seconds");
    }

    /**
     * All keys registered under the help command descriptions section.
     *
     * @return the help command description keys
     */
    public List<String> getHelpCommandDescriptionKeys() {
        return getKeysUnderPath("command-descriptions");
    }

    /**
     * Returns the description text for a specific help command.
     *
     * @param key the key
     * @return the help command description
     */
    public String getHelpCommandDescription(String key) {
        return getString("command-descriptions." + key);
    }

    /**
     * Returns the format for a single help page entry.
     *
     * @return the help entry format
     */
    public String getHelpEntryFormat() {
        return getString("commands.help.entry-format");
    }

    /**
     * Returns the hover text for the "previous page" button.
     *
     * @return the help prev hover
     */
    public String getHelpPrevHover() {
        return getString("commands.help.prev-hover");
    }

    /**
     * Returns the label for the "previous page" button.
     *
     * @return the help prev
     */
    public String getHelpPrev() {
        return getString("commands.help.prev");
    }

    /**
     * Returns the label for a disabled "previous page" button.
     *
     * @return the help prev disabled
     */
    public String getHelpPrevDisabled() {
        return getString("commands.help.prev-disabled");
    }

    /**
     * Returns the hover text for the "next page" button.
     *
     * @return the help next hover
     */
    public String getHelpNextHover() {
        return getString("commands.help.next-hover");
    }

    /**
     * Returns the label for the "next page" button.
     *
     * @return the help next
     */
    public String getHelpNext() {
        return getString("commands.help.next");
    }

    /**
     * Returns the label for a disabled "next page" button.
     *
     * @return the help next disabled
     */
    public String getHelpNextDisabled() {
        return getString("commands.help.next-disabled");
    }

    /**
     * Returns the footer text shown at the bottom of every help page.
     *
     * @return the help footer
     */
    public String getHelpFooter() {
        return getString("commands.help.footer");
    }

    /**
     * Returns the title lines shown for a specific input prompt.
     *
     * @param promptId the prompt id
     * @return the input prompt title
     */
    public List<String> getInputPromptTitle(String promptId) {
        return getStringList("input." + promptId + ".title");
    }

    /**
     * Returns the chat message for a specific input prompt.
     *
     * @param promptId the prompt id
     * @return the input prompt chat
     */
    public String getInputPromptChat(String promptId) {
        return getString("input." + promptId + ".chat");
    }

    /**
     * Returns the action-bar message for a specific input prompt.
     *
     * @param promptId the prompt id
     * @return the input prompt actionbar
     */
    public String getInputPromptActionbar(String promptId) {
        return getString("input." + promptId + ".actionbar");
    }

    /**
     * Returns the log message template for a specific log type.
     *
     * @param logId the log id
     * @return the log message
     */
    public String getLogMessage(String logId) {
        return getString("logs." + logId);
    }

    /**
     * Returns the variable placeholder text for the log author.
     *
     * @return the variable log author
     */
    public String getVariableLogAuthor() {
        return getString("common.variables.log-author");
    }

    /**
     * Returns the variable text for the rent vacate notice period.
     *
     * @return the variable rent vacate notice
     */
    public String getVariableRentVacateNotice() {
        return getString("common.variables.rent-vacate-notice");
    }
}
