package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.UnbanPlayerEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandBan;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs unban}) that unbans a player from the current region.
 */
public final class UnbanPlayerSubCmd extends SubCommandBuilder {

    /* Creates the unban player subcommand. */
    public UnbanPlayerSubCmd() {
        super("unban");
        setRegionPermission("homestead.actions.regions.players.unban");
        setUsage("/hs unban [player]");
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
            Messages.send(player, "commands.unban.0");
            return true;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.unban.1");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.UNBAN_PLAYERS, true)) {
            return true;
        }

        String targetName = args[0];

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.unban.2", targetName);
            return true;
        }

        if (!BanManager.isBanned(region, target)) {
            Messages.send(player, "commands.unban.3");
            return true;
        }

        UnbanPlayerEvent unbanEvent = new UnbanPlayerEvent(region, target);
        Homestead.callEvent(unbanEvent);
        if (unbanEvent.isCancelled()) return true;

        BanManager.unbanPlayer(region, target);

        Messages.send(player, "commands.unban.4");

        LogManager.addLog(region, player, LogManager.PredefinedLog.UNBAN_PLAYER, target.getName());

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
            Land region = TargetRegionSession.getLand(player);

            if (region != null) {
                for (LandBan ban : BanManager.getBansOfRegion(region)) {
                    suggestions.add(ban.getPlayerName());
                }
            }
        }

        return suggestions;
    }
}




