package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.menus.region.MapColorMenu;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.plugins.MapColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs setmapcolor}) that changes the map color of the current region, or opens the
 * color menu when no color is specified.
 */
public final class SetMapColorSubCmd extends SubCommandBuilder {

    /* Creates the set map color subcommand. */
    public SetMapColorSubCmd() {
        super("setmapcolor");
        setRegionPermission("homestead.actions.regions.update.map_color");
        setUsage("/hs setmapcolor [color]");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.setmapcolor.0");
            return true;
        }

        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()) {
            Messages.send(player, "commands.setmapcolor.1");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.REGION_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (args.length < 1) {
            new MapColorMenu(player, region);

            return true;
        }

        String colorInput = args[0].toLowerCase();

        if (!MapColor.getAll().contains(colorInput)) {
            Messages.send(player, "commands.setmapcolor.2");
            return true;
        }

        int color = MapColor.parseFromString(colorInput);

        if (region.getMapColor() == color) {
            Messages.send(player, "commands.setmapcolor.3");
            return true;
        }

        final int oldColor = region.getMapColor();

        Cooldown.startCooldown(player, Cooldown.Type.REGION_DYNAMIC_MAP_SETTINGS_CHANGE);

        region.setMapColor(color);

        Messages.send(player, "commands.setmapcolor.4", MapColor.toString(oldColor), MapColor.toString(color));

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
            suggestions.addAll(MapColor.getAll());
        }

        return suggestions;
    }
}



