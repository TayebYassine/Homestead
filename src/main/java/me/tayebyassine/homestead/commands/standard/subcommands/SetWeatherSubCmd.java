package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.weather.LandWeather;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs setweather}) that sets the weather of the current land.
 */
public final class SetWeatherSubCmd extends SubCommandBuilder {

    /* Creates the set weather subcommand. */
    public SetWeatherSubCmd() {
        super("setweather");
        setLandPermission("homestead.actions.lands.update.weather");
        setUsages(List.of("/hs setweather [weather]"));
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
            Messages.send(player, "commands.setweather.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_WEATHER_AND_TIME)) {
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setweather.weather_required");
            return true;
        }

        final String weatherInput = args[0];
        final int weather = LandWeather.parse(weatherInput);

        if (weather == -1) {
            Messages.send(player, "commands.setweather.invalid_weather");
            return true;
        }

        land.setWeather(weather);
        LandManager.refreshWeather(land);

        Messages.send(player, "commands.setweather.weather_updated", weatherInput);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_WEATHER, LandWeather.from(weather));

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
            suggestions.addAll(LandWeather.getAll());
        }

        return suggestions;
    }
}
