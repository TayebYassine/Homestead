package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandDisplaynameUpdateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.StringUtils;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;

/**
 * Sub-command ({@code /hs setdisplayname}) that sets the display name of the current land.
 */
public final class SetDisplayNameSubCmd extends SubCommandBuilder {

    /* Creates the set display name subcommand. */
    public SetDisplayNameSubCmd() {
        super("setdisplayname");
        setLandPermission("homestead.actions.lands.update.displayname");
        setUsages(List.of("/hs setdisplayname [name]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.setdisplayname.0");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setdisplayname.1");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        String landDisplayName = String.join(" ", Arrays.asList(args));

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.RENAME_LAND, true)) {
            return true;
        }

        if (!StringUtils.isValidLandDisplayName(landDisplayName)) {
            Messages.send(player, "commands.setdisplayname.3");
            return true;
        }

        final String oldDisplayName = land.getDisplayName();

        if (oldDisplayName != null && oldDisplayName.equals(landDisplayName)) {
            Messages.send(player, "commands.setdisplayname.4");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(landDisplayName)) {
            Messages.send(player, "commands.setdisplayname.5");
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE);

        land.setDisplayName(landDisplayName);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_DISPLAYNAME, landDisplayName);

        Messages.send(player, "commands.setdisplayname.6",
                oldDisplayName == null ? Formatter.getNone() : oldDisplayName, landDisplayName);

        Homestead.callEvent(new LandDisplaynameUpdateEvent(land, oldDisplayName, landDisplayName));

        return true;
    }
}




