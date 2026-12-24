package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.time.RegionTime;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs settime}) that sets the time of the current region.
 */
public final class SetTimeSubCmd extends SubCommandBuilder {

    /* Creates the set time subcommand. */
    public SetTimeSubCmd() {
        super("settime");
        setRegionPermission("homestead.actions.regions.update.time");
        setUsage("/hs settime [time]");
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
            Messages.send(player, "commands.settime.0");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_WEATHER_AND_TIME, true)) {
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.settime.1");
            return true;
        }

        String timeInput = args[0];
        int time = RegionTime.parse(timeInput);

        if (time == -1) {
            Messages.send(player, "commands.settime.2");
            return true;
        }

        region.setTime(time);

        Messages.send(player, "commands.settime.3", timeInput);

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_TIME, RegionTime.from(time));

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
            suggestions.addAll(RegionTime.getAll());
        }

        return suggestions;
    }
}



