package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandNameUpdateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.StringUtils;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs rename}) that renames the current land.
 */
public final class RenameLandSubCmd extends SubCommandBuilder {

    /* Creates the rename land subcommand. */
    public RenameLandSubCmd() {
        super("rename");
        setLandPermission("homestead.actions.lands.update.name");
        setUsages(List.of("/hs rename [new-name]"));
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
            Messages.send(player, "commands.rename.0");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.rename.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.RENAME_LAND, true)) {
            return true;
        }

        String landName = args[0];

        if (!StringUtils.isValidLandName(landName)) {
            Messages.send(player, "commands.rename.3");
            return true;
        }

        if (landName.equalsIgnoreCase(land.getName())) {
            Messages.send(player, "commands.rename.4");
            return true;
        }

        if (LandManager.isNameUsed(landName)) {
            Messages.send(player, "commands.rename.5");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(landName)) {
            Messages.send(player, "commands.rename.6");
            return true;
        }

        final String oldName = land.getName();

        Cooldown.startCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE);

        LandManager.renameLand(land, landName);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_NAME, landName);

        Messages.send(player, "commands.rename.7", oldName, landName);

        Homestead.callEvent(new LandNameUpdateEvent(land, oldName, landName));

        return true;
    }
}




