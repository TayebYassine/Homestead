package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandNameUpdateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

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
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.rename.name_required");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.rename.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.RENAME_LAND)) {
            return true;
        }

        final String landName = args[0];

        if (!LandManager.isValidLandName(landName)) {
            Messages.send(player, "commands.rename.invalid_name");
            return true;
        }

        if (landName.equalsIgnoreCase(land.getName())) {
            Messages.send(player, "commands.rename.name_unchanged");
            return true;
        }

        if (LandManager.isNameUsed(landName)) {
            Messages.send(player, "commands.rename.name_in_use");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(landName)) {
            Messages.send(player, "commands.rename.minimessage_forbidden");
            return true;
        }

        final String oldName = land.getName();

        Cooldown.startCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE);

        LandManager.renameLand(land, landName);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_NAME, landName);

        Messages.send(player, "commands.rename.land_renamed", oldName, landName);

        Homestead.callEvent(new LandNameUpdateEvent(land, oldName, landName));

        return true;
    }
}
