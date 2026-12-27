package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.rent.RentConfigMenu;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs rent}) that configures renting for the current land or a specific
 * subset-area.
 */
public final class RentSubCmd extends SubCommandBuilder {

    /* Creates the rent subcommand. */
    public RentSubCmd() {
        super("rent");
        setLandPermission();
        setUsages(List.of("/hs rent [subsetarea-name]"));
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
            Messages.send(player, "commands.rent.not_rented");
            return true;
        }

        if (!land.isOwner(player)) {
            Messages.send(player, "commands.rent.only_owner");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "common.economy_disabled");
            return true;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isRentingEnabled()) {
            Messages.send(player, "commands.rent.renting_disabled");
            return true;
        }

        if (args.length == 0) {
            new RentConfigMenu(player, land, null);
            return true;
        }

        final String subsetAreaName = args[0];
        final SubsetArea subsetArea = SubsetAreaManager.findSubsetArea(land.getUniqueId(), subsetAreaName);

        if (subsetArea == null) {
            Messages.send(player, "commands.rent.subset_area_not_found", subsetAreaName);
            return true;
        }

        new RentConfigMenu(player, land, subsetArea);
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
            final Land land = SelectedLandSession.get(player);

            if (land != null) {
                suggestions.addAll(SubsetAreaManager.getSubsetAreasOfLand(land).stream().map(SubsetArea::getName).toList());
            }
        }

        return suggestions;
    }
}
