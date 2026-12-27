package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.menus.land.LandsWithWelcomeSignsMenu;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs visit}) that teleports to a land's welcome sign or spawn, or opens the
 * welcome signs menu when no land is specified.
 */
public final class VisitLandSubCmd extends SubCommandBuilder {

    /* Creates the visit land subcommand. */
    public VisitLandSubCmd() {
        super("visit");
        setLandPermission("homestead.actions.lands.teleport");
        setUsages(List.of("/hs visit [land/playername] (index)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isWelcomeSignEnabled()) {
            return visitByWelcomeSigns(player, args);
        }

        return visitBySpawn(player, args);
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
            if (Resources.<LandsFile>get(ResourceType.Lands).isWelcomeSignEnabled()) {
                suggestions.addAll(LandManager.getPlayersWithLandsHasWelcomeSigns().stream()
                        .map(OfflinePlayer::getName).toList());
            } else if (PlayerPermissions.isOperator(player)) {
                suggestions.addAll(LandManager.getLandNames());
            } else {
                suggestions.addAll(LandManager.getPublicLands().stream().map(Land::getName).toList());
            }
        } else if (args.length == 2 && Resources.<LandsFile>get(ResourceType.Lands).isWelcomeSignEnabled()) {
            for (int i = 0; i < LandManager.getPlayersWithLandsHasWelcomeSigns().size(); i++) {
                suggestions.add(String.valueOf(i));
            }
        }

        return suggestions;
    }

    /* Visits the land by its welcome sign. */
    private boolean visitByWelcomeSigns(Player player, String[] args) {
        if (args.length < 1) {
            new LandsWithWelcomeSignsMenu(player);

            return true;
        }

        final String playerName = args[0];

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(playerName);

        if (target == null) {
            Messages.send(player, "commands.visit.invalid_player_name", playerName);
            return true;
        }

        final String indexInput = args.length >= 2 ? args[1] : "0";

        if (!NumberUtility.isValidInteger(indexInput)) {
            Messages.send(player, "commands.visit.invalid_index");
            return true;
        }

        final int index = Integer.parseInt(indexInput);

        final List<Land> filteredLands = LandManager.getLandsOwnedByPlayer(target).stream()
                .filter(land -> land.getWelcomeSign() != null)
                .toList();

        if (filteredLands.isEmpty()) {
            Messages.send(player, "commands.visit.no_lands_with_welcome_signs");
            return true;
        }

        if (index < 0 || index > filteredLands.size() - 1) {
            Messages.send(player, "commands.visit.invalid_index_out_of_range");
            return true;
        }

        final SeLocation sign = filteredLands.get(index).getWelcomeSign();

        if (sign == null) {
            return true;
        }

        new DelayedTeleport(player, sign.toBukkit());

        return true;
    }

    /* Teleports the player to the land spawn. */
    private boolean visitBySpawn(Player player, String[] args) {
        if (args.length < 1) {
            Messages.send(player, "commands.visit.land_name_required");
            return true;
        }

        final String landName = args[0];

        final Land land = LandManager.findLand(landName);

        if (land == null) {
            Messages.send(player, "commands.visit.land_not_found", landName);
            return true;
        }

        if (land.getLocation() == null) {
            Messages.send(player, "commands.visit.location_not_set");
            return true;
        }

        if (!PlayerPermissions.isOperator(player)
                && !land.isOwner(player)
                && !(PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.TELEPORT_SPAWN)
                && PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.PASSTHROUGH))) {
            Messages.send(player, "commands.visit.no_visit_permission");
            return true;
        }

        new DelayedTeleport(player, land.getLocation().toBukkit());

        return true;
    }
}
