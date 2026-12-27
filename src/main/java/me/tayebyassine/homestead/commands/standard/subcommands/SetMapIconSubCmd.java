package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.menus.land.MapIconMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.plugin.MapIcon;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs setmapicon}) that changes the map icon of the current land, or opens the
 * icon menu when no icon is specified.
 */
public final class SetMapIconSubCmd extends SubCommandBuilder {

    /* Creates the set map icon subcommand. */
    public SetMapIconSubCmd() {
        super("setmapicon");
        setLandPermission("homestead.actions.lands.update.map_icon");
        setUsages(List.of("/hs setmapicon [icon]"));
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
            Messages.send(player, "commands.setmapicon.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (!(Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()
                && Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled())) {
            Messages.send(player, "commands.setmapicon.feature_disabled");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (args.length < 1) {
            new MapIconMenu(player, land);

            return true;
        }

        final String iconInput = args[0];

        if (iconInput.equals("Default")) {
            land.setMapIcon(iconInput);

            Messages.send(player, "commands.setmapicon.map_icon_reset");

            return true;
        }

        if (!MapIcon.isValidIcon(iconInput)) {
            Messages.send(player, "commands.setmapicon.invalid_map_icon");
            return true;
        }

        if (land.getMapIcon() != null && land.getMapIcon().equals(iconInput)) {
            Messages.send(player, "commands.setmapicon.no_changes");
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE);

        land.setMapIcon(iconInput);

        Messages.send(player, "commands.setmapicon.map_icon_updated");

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
            suggestions.addAll(MapIcon.getAllIcons());
            suggestions.add("Default");
        }

        return suggestions;
    }
}
