package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.economy.BankWithdrawEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs withdraw}) that withdraws money from the current land's bank into the
 * player's balance.
 */
public final class WithdrawBankSubCmd extends SubCommandBuilder {

    /* Creates the withdraw bank subcommand. */
    public WithdrawBankSubCmd() {
        super("withdraw");
        setLandPermission("homestead.actions.lands.withdraw_bank");
        setUsages(List.of("/hs withdraw [amount/all]"));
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
            Messages.send(player, "commands.withdraw.amount_required");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.withdraw.economy_disabled");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.withdraw.no_selected_land");
            return true;
        }

        if (WarManager.isLandInWar(land)) {
            Messages.send(player, "commands.withdraw.in_war");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.WITHDRAW_MONEY)) {
            return true;
        }

        final String amountInput = args[0];

        if (!amountInput.equalsIgnoreCase("all") && !NumberUtility.isValidDouble(amountInput)) {
            Messages.send(player, "commands.withdraw.invalid_number");
            return true;
        }

        final boolean all = amountInput.equalsIgnoreCase("all");

        // The money leaves the bank before the player gets it.
        final double amount = all
                ? land.takeFromBank(Double.POSITIVE_INFINITY)
                : Double.parseDouble(amountInput);

        if (!Double.isFinite(amount) || amount <= 0) {
            Messages.send(player, "commands.withdraw.cannot_withdraw_nothing");
            return true;
        }

        if (!all && !land.payFromBank(amount)) {
            Messages.send(player, "commands.withdraw.insufficient_funds");
            return true;
        }

        if (!PlayerBank.deposit(player, amount)) {
            // The bank is closed: what it had belongs to the owner.
            if (!land.addToBank(amount, Double.POSITIVE_INFINITY)) {
                OwedMoney.pay(land.getOwnerId(), amount);
            }

            Messages.send(player, "commands.withdraw.payment_refused");
            return true;
        }

        Messages.send(player, "commands.withdraw.withdraw_success", Formatter.getBalance(amount), land.getName());

        Homestead.callEvent(new BankWithdrawEvent(land, amount));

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
            suggestions.add("all");
        }

        return suggestions;
    }
}
