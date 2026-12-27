package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.communication.PlayerMailEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MailManager;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sub-command ({@code /hs mail}) that sends a mail message to a land.
 */
public final class MailSubCmd extends SubCommandBuilder {

    private static final int MAX_MAILS_PER_PLAYER = 10;

    /* Creates the mail subcommand. */
    public MailSubCmd() {
        super("mail");
        setLandPermission("homestead.actions.lands.mail");
        setUsages(List.of("/hs mail [land] [message]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 2) {
            Messages.send(player, "commands.mail.missing_arguments", getUsages());
            return true;
        }

        final Land land = LandManager.findLand(args[0]);

        if (land == null) {
            Messages.send(player, "commands.mail.land_not_found", args[0]);
            return true;
        }

        final long playerMails = MailManager.getUnreadMails(land).stream()
                .filter(mail -> mail.getAuthor().equals(player.getName()))
                .count();

        if (playerMails >= MAX_MAILS_PER_PLAYER) {
            Messages.send(player, "commands.mail.unread_mail_limit");
            return true;
        }

        final String message = String.join(" ", Arrays.asList(args).subList(1, args.length));

        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.mail.minimessage_forbidden");
            return true;
        }

        MailManager.sendMail(land, player.getName(), message);

        Homestead.callEvent(new PlayerMailEvent(land, player, message));

        Messages.send(player, "commands.mail.mail_sent");

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(LandManager.getLandNames());
        }

        return suggestions;
    }
}
