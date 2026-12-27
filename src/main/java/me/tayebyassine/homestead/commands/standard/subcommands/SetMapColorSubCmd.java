package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.menus.land.MapColorMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.plugin.MapColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs setmapcolor}) that changes the map color of the current land, or opens the
 * color menu when no color is specified.
 */
public final class SetMapColorSubCmd extends SubCommandBuilder {

    /* Creates the set map color subcommand. */
    public SetMapColorSubCmd() {
        super("setmapcolor");
        setLandPermission("homestead.actions.lands.update.map_color");
        setUsages(List.of("/hs setmapcolor [color]"));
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
            Messages.send(player, "commands.setmapcolor.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()) {
            Messages.send(player, "commands.setmapcolor.feature_disabled");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (args.length < 1) {
            new MapColorMenu(player, land);

            return true;
        }

        final String colorInput = args[0].toLowerCase();

        if (!MapColor.getAll().contains(colorInput)) {
            Messages.send(player, "commands.setmapcolor.invalid_map_color");
            return true;
        }

        final int color = MapColor.parseFromString(colorInput);

        if (land.getMapColor() == color) {
            Messages.send(player, "commands.setmapcolor.no_changes");
            return true;
        }

        final int oldColor = land.getMapColor();

        Cooldown.startCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE);

        land.setMapColor(color);

        Messages.send(player, "commands.setmapcolor.map_color_updated", MapColor.toString(oldColor), MapColor.toString(color));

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
            suggestions.addAll(MapColor.getAll());
        }

        return suggestions;
    }
}
