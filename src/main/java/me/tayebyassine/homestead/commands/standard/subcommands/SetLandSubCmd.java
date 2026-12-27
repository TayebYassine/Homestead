package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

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
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.set.land_name_required");
            return true;
        }

        final String landName = args[0];

        final Land land = LandManager.findLand(landName);

        if (land == null) {
            Messages.send(player, "commands.set.land_not_found", landName);
            return true;
        }

        if (!PlayerPermissions.isOperator(player)
                && !(land.isOwner(player) || MemberManager.isMemberOfLand(land, player))) {
            Messages.send(player, "commands.set.not_owner_or_member");
            return true;
        }

        if (SelectedLandSession.has(player)
                && SelectedLandSession.get(player).getUniqueId() == land.getUniqueId()) {
            Messages.send(player, "commands.set.no_changes");
            return true;
        }

        SelectedLandSession.set(player, land);

        Messages.send(player, "commands.set.land_selected", landName);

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
            if (PlayerPermissions.isOperator(player)) {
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
