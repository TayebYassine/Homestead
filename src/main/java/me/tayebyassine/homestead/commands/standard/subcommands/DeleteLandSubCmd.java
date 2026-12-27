package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandDeleteEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs delete}) that deletes the current land after confirmation.
 */
public final class DeleteLandSubCmd extends SubCommandBuilder {

    /* Creates the delete land subcommand. */
    public DeleteLandSubCmd() {
        super("delete");
        setLandPermission("homestead.actions.lands.delete");
        setUsages(List.of("/hs delete [confirm]"));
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
            Messages.send(player, "commands.delete.no_selected_land");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.delete.confirm_delete");
            return true;
        }

        final UUID ownerId = land.getOwnerId();

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.delete.only_owner_can_delete");
            return true;
        }

        if (!args[0].equalsIgnoreCase("confirm")) {
            Messages.send(player, "commands.delete.confirm_delete");
            return true;
        }

        if (WarManager.isLandInWar(land)) {
            Messages.send(player, "commands.delete.land_in_war");
            return true;
        }

        final LandDeleteEvent deleteEvent = new LandDeleteEvent(land);
        Homestead.callEvent(deleteEvent);
        if (deleteEvent.isCancelled()) return true;

        final String landName = land.getName();

        if (!LandManager.payBankToOwner(land, ownerId)) {
            Messages.send(player, "commands.delete.bank_payout_failed");
            return true;
        }

        LandManager.deleteLand(land.getUniqueId());

        SelectedLandSession.randomize(player);

        Messages.send(player, "commands.delete.land_deleted", landName);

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
