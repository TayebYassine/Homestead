package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.time.LandTime;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs settime}) that sets the time of the current land.
 */
public final class SetTimeSubCmd extends SubCommandBuilder {

    /* Creates the set time subcommand. */
    public SetTimeSubCmd() {
        super("settime");
        setLandPermission("homestead.actions.lands.update.time");
        setUsages(List.of("/hs settime [time]"));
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
            Messages.send(player, "commands.settime.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_WEATHER_AND_TIME)) {
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.settime.time_required");
            return true;
        }

        final String timeInput = args[0];
        final int time = LandTime.parse(timeInput);

        if (time == -1) {
            Messages.send(player, "commands.settime.invalid_time");
            return true;
        }

        land.setTime(time);
        LandManager.refreshTime(land);

        Messages.send(player, "commands.settime.time_updated", timeInput);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_TIME, LandTime.from(time));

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
            suggestions.addAll(LandTime.getAll());
        }

        return suggestions;
    }
}
