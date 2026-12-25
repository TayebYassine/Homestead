package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs set}) that selects a land as the current target.
 */
public final class SetLandSubCmd extends SubCommandBuilder {

    /* Creates the set land subcommand. */
    public SetLandSubCmd() {
        super("set");
        setLandPermission();
        setUsages(List.of("/hs set [land]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.set.0");
            return true;
        }

        String landName = args[0];

        Land land = LandManager.findLand(landName);

        if (land == null) {
            Messages.send(player, "commands.set.1", landName);
            return true;
        }

        if (!PlayerUtility.isOperator(player)
                && !(land.isOwner(player) || MemberManager.isMemberOfLand(land, player))) {
            Messages.send(player, "commands.set.2");
            return true;
        }

        if (TargetLandSession.hasSession(player)
                && TargetLandSession.getLand(player).getUniqueId() == land.getUniqueId()) {
            Messages.send(player, "commands.set.3");
            return true;
        }

        TargetLandSession.newSession(player, land);

        Messages.send(player, "commands.set.4", landName);

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            if (PlayerUtility.isOperator(player)) {
                suggestions.addAll(LandManager.getLandNames());
            } else {
                suggestions.addAll(
                        LandManager.getLandsOwnedByPlayer(player).stream().map(Land::getName).toList());
                suggestions.addAll(
                        LandManager.getLandsHasPlayerAsMember(player).stream().map(Land::getName).toList());
            }
        }

        return suggestions;
    }
}



