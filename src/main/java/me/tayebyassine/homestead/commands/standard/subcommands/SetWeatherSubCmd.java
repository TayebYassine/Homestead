package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.weather.RegionWeather;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs setweather}) that sets the weather of the current region.
 */
public final class SetWeatherSubCmd extends SubCommandBuilder {

    /* Creates the set weather subcommand. */
    public SetWeatherSubCmd() {
        super("setweather");
        setRegionPermission("homestead.actions.regions.update.weather");
        setUsage("/hs setweather [weather]");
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
            Messages.send(player, "commands.setweather.0");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_WEATHER_AND_TIME, true)) {
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setweather.1");
            return true;
        }

        String weatherInput = args[0];
        int weather = RegionWeather.parse(weatherInput);

        if (weather == -1) {
            Messages.send(player, "commands.setweather.2");
            return true;
        }

        region.setWeather(weather);

        Messages.send(player, "commands.setweather.3", weatherInput);

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_WEATHER, RegionWeather.from(weather));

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
            suggestions.addAll(RegionWeather.getAll());
        }

        return suggestions;
    }
}



