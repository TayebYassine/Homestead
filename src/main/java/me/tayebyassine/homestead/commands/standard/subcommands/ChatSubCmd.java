package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.communication.LandChatEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;

/**
 * Sub-command ({@code /hs chat}) that toggles private land chat or sends a message to the current
 * land's members.
 */
public final class ChatSubCmd extends SubCommandBuilder {

    /* Creates the chat subcommand. */
    public ChatSubCmd() {
        super("chat");
        setLandPermission("homestead.actions.lands.chat");
        setUsages(List.of("/hs chat [message]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.chat.no_selected_land");
            return true;
        }

        if (args.length < 1) {
            if (PrivateChatSession.has(player)) {
                PrivateChatSession.remove(player);

                Messages.send(player, "commands.chat.chat_toggled_off");
            } else {
                PrivateChatSession.set(player);

                Messages.send(player, "commands.chat.chat_toggled_on");
            }

            return true;
        }

        final String message = String.join(" ", Arrays.asList(args));

        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.chat.minimessage_forbidden");
            return true;
        }

        Homestead.callEvent(new LandChatEvent(land, player, message));

        LandManager.sendPrivateChat(land, player, message);

        return true;
    }
}
