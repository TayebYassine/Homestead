package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftLandEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs leave}) that lets a member leave the current land.
 */
public final class LeaveLandSubCmd extends SubCommandBuilder {

    /* Creates the leave land subcommand. */
    public LeaveLandSubCmd() {
        super("leave");
        setLandPermission();
        setUsages(List.of("/hs leave [confirm]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.leave.0");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.leave.1");
            return true;
        }

        if (land.isOwner(player)) {
            Messages.send(player, "commands.leave.3");
            return true;
        }

        if (!MemberManager.isMemberOfLand(land, player)) {
            Messages.send(player, "commands.leave.2");
            return true;
        }

        if (!args[0].equalsIgnoreCase("confirm")) {
            Messages.send(player, "commands.leave.0");
            return true;
        }

        MemberManager.removeMemberFromLand(player, land);

        Homestead.callEvent(new PlayerLeftLandEvent(land, player));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNTRUST_PLAYER, player.getName());

        SelectedLandSession.randomize(player);

        Messages.send(player, "commands.leave.4", land.getName());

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
            suggestions.add("confirm");
        }

        return suggestions;
    }
}
