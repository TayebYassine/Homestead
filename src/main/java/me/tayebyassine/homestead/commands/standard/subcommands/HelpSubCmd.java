package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Sub-command ({@code /hs help}) that shows the command descriptions in a paged list.
 */
public final class HelpSubCmd extends SubCommandBuilder {

    private static final int COMMANDS_PER_PAGE = 6;

    /* Creates the help subcommand. */
    public HelpSubCmd() {
        super("help");
        setLandPermission();
        setUsages(List.of("/hs help [page]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final LanguageFile lang = Resources.get(ResourceType.Language);
        final List<String> commandKeys = lang.getHelpCommandDescriptionKeys();

        if (commandKeys.isEmpty()) {
            Messages.send(player, "commands.help.help_unavailable");
            return true;
        }

        final int totalPages = (int) Math.ceil((double) commandKeys.size() / COMMANDS_PER_PAGE);
        int page = 1;

        if (args.length > 0) {
            try {
                page = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                return true;
            }
        }

        if (page < 1) {
            page = 1;
        }

        if (page > totalPages) {
            page = totalPages;
        }

        final int start = (page - 1) * COMMANDS_PER_PAGE;
        final int end = Math.min(start + COMMANDS_PER_PAGE, commandKeys.size());

        Messages.send(player, "commands.help.header", page, totalPages);

        for (int i = start; i < end; i++) {
            final String key = commandKeys.get(i);
            final String description = lang.getHelpCommandDescription(key);
            final String commandLabel = key.replace("_", " ");

            final String entry = lang.getHelpEntryFormat()
                    .replace("{command}", commandLabel)
                    .replace("{description}", description);

            Messages.sendString(player, entry, "");
        }

        final boolean hasPrev = page > 1;
        final boolean hasNext = page < totalPages;

        final String prevTag = hasPrev
                ? "<click:run_command:/hs help " + (page - 1) + "><hover:show_text:'"
                + lang.getHelpPrevHover() + "'>" + lang.getHelpPrev()
                + "</hover></click>"
                : lang.getHelpPrevDisabled();

        final String nextTag = hasNext
                ? "<click:run_command:/hs help " + (page + 1) + "><hover:show_text:'"
                + lang.getHelpNextHover() + "'>" + lang.getHelpNext()
                + "</hover></click>"
                : lang.getHelpNextDisabled();

        final String footer = lang.getHelpFooter()
                .replace("{previous}", prevTag)
                .replace("{next}", nextTag);

        Messages.sendString(player, footer, "");

        return true;
    }
}
