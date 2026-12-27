package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.LandDescriptionUpdateEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.managers.LandManager;

/**
 * Sub-command ({@code /hs setdescription}) that sets the description of the current land.
 */
public final class SetDescriptionSubCmd extends SubCommandBuilder {

    /* Creates the set description subcommand. */
    public SetDescriptionSubCmd() {
        super("setdescription");
        setLandPermission("homestead.actions.lands.update.description");
        setUsages(List.of("/hs setdescription [description]"));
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
            Messages.send(player, "commands.setdescription.no_selected_land");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setdescription.description_required");
            return true;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_DESCRIPTION_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        final String description = String.join(" ", Arrays.asList(args));

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_DESCRIPTION)) {
            return true;
        }

        if (!LandManager.isValidLandDescription(description)) {
            Messages.send(player, "commands.setdescription.invalid_description");
            return true;
        }

        final String oldDescription = land.getDescription();

        if (oldDescription != null && oldDescription.equals(description)) {
            Messages.send(player, "commands.setdescription.no_changes");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(description)) {
            Messages.send(player, "commands.setdescription.minimessage_forbidden");
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_DESCRIPTION_CHANGE);

        land.setDescription(description);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_DESCRIPTION, description);

        Messages.send(player, "commands.setdescription.description_updated");

        Homestead.callEvent(new LandDescriptionUpdateEvent(land,
                oldDescription == null ? Formatter.getNone() : oldDescription, description));

        return true;
    }
}
