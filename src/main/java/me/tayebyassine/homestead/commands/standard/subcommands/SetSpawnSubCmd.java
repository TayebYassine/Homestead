package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandLocationUpdateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs setspawn}) that sets the spawn location of the current land to the
 * player's current location.
 */
public final class SetSpawnSubCmd extends SubCommandBuilder {

    /* Creates the set spawn subcommand. */
    public SetSpawnSubCmd() {
        super("setspawn");
        setLandPermission("homestead.actions.lands.update.spawn");
        setUsages(List.of("/hs setspawn"));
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
            Messages.send(player, "commands.setspawn.no_selected_land");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_SPAWN_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_SPAWN)) {
            return true;
        }

        final Location location = player.getLocation();

        final boolean insideLand;

        if (land.isArea()) {
            final Area area = AreaManager.findAreaAt(location);
            insideLand = area != null && area.getLandId() == land.getUniqueId();
        } else {
            insideLand = ChunkManager.isChunkClaimedByLand(land, location.getChunk());
        }

        if (!insideLand) {
            Messages.send(player, "commands.setspawn.spawn_outside_land", land.getName());
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_SPAWN_CHANGE);

        final Location oldLocation = land.getLocation() == null ? null : land.getLocation().toBukkit();

        land.setLocation(location);

        Messages.send(player, "commands.setspawn.spawn_updated");

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_SPAWN);

        Homestead.callEvent(new LandLocationUpdateEvent(land, oldLocation, location));

        return true;
    }
}
