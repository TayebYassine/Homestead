package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs balance}) that shows the bank balance of a land.
 */
public final class BalanceSubCmd extends SubCommandBuilder {

    /* Creates the balance subcommand. */
    public BalanceSubCmd() {
        super("balance");
        setLandPermission();
        setUsages(List.of("/hs balance (land)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.balance.economy_disabled");
            return true;
        }

        final Land land;

        if (args.length >= 1) {
            land = LandManager.findLand(args[0]);

            if (land == null) {
                Messages.send(player, "commands.balance.land_not_found", args[0]);
                return true;
            }
        } else {
            land = SelectedLandSession.get(player);

            if (land == null) {
                Messages.send(player, "commands.balance.no_selected_land");
                return true;
            }
        }

        Messages.send(player, "commands.balance.land_balance", land.getName(), Formatter.getBalance(land.getBank()));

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
            suggestions.addAll(LandManager.getLandNames());
        }

        return suggestions;
    }
}
