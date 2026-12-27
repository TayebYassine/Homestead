package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.UnbanPlayerEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Ban;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs unban}) that unbans a player from the current land.
 */
public final class UnbanPlayerSubCmd extends SubCommandBuilder {

    /* Creates the unban player subcommand. */
    public UnbanPlayerSubCmd() {
        super("unban");
        setLandPermission("homestead.actions.lands.players.unban");
        setUsages(List.of("/hs unban [player]"));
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
            Messages.send(player, "commands.unban.player_name_required");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.unban.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNBAN_PLAYERS)) {
            return true;
        }

        final String targetName = args[0];

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.unban.invalid_player_name", targetName);
            return true;
        }

        if (!BanManager.isBanned(land, target)) {
            Messages.send(player, "commands.unban.not_banned");
            return true;
        }

        final UnbanPlayerEvent unbanEvent = new UnbanPlayerEvent(land, target);
        Homestead.callEvent(unbanEvent);
        if (unbanEvent.isCancelled()) return true;

        BanManager.unbanPlayer(land, target);

        Messages.send(player, "commands.unban.player_unbanned");

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNBAN_PLAYER, target.getName());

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
            final Land land = SelectedLandSession.get(player);

            if (land != null) {
                for (Ban ban : BanManager.getBansOfLand(land)) {
                    suggestions.add(ban.getPlayerName());
                }
            }
        }

        return suggestions;
    }
}
