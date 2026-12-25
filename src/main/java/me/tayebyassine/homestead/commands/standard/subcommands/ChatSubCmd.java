package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.communication.LandChatEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.chat.0");
            return true;
        }

        if (args.length < 1) {
            if (PrivateChatSession.hasSession(player)) {
                PrivateChatSession.removeSession(player);

                Messages.send(player, "commands.chat.2");
            } else {
                PrivateChatSession.newSession(player);

                Messages.send(player, "commands.chat.1");
            }

            return true;
        }

        String message = String.join(" ", Arrays.asList(args));

        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.chat.3");
            return true;
        }

        LandManager.sendPrivateChat(land, player, message);

        Homestead.callEvent(new LandChatEvent(land, player, message));

        return true;
    }
}



