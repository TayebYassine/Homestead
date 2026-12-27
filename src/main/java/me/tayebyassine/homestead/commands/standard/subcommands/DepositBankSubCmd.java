package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.economy.BankDepositEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs deposit}) that deposits money from the player's balance into the current
 * land's bank.
 */
public final class DepositBankSubCmd extends SubCommandBuilder {

    /* Creates the deposit bank subcommand. */
    public DepositBankSubCmd() {
        super("deposit");
        setLandPermission("homestead.actions.lands.deposit_bank");
        setUsages(List.of("/hs deposit [amount/all]"));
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
            Messages.send(player, "commands.deposit.amount_required");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.deposit.economy_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.deposit.no_selected_land");
            return true;
        }

        if (WarManager.isLandInWar(land)) {
            Messages.send(player, "commands.deposit.in_war");
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.DEPOSIT_MONEY)) {
            Messages.send(player, "commands.deposit.no_deposit_permission");
            return true;
        }

        final String amountInput = args[0];

        if (!amountInput.equalsIgnoreCase("all") && !NumberUtility.isValidDouble(amountInput)) {
            Messages.send(player, "commands.deposit.invalid_amount");
            return true;
        }

        final double amount = amountInput.equalsIgnoreCase("all")
                ? PlayerBank.get(player)
                : Double.parseDouble(amountInput);

        if (!Double.isFinite(amount) || amount <= 0) {
            Messages.send(player, "commands.deposit.cannot_deposit_nothing");
            return true;
        }

        if (amount > PlayerBank.get(player)) {
            Messages.send(player, "commands.deposit.insufficient_funds");
            return true;
        }

        final double limit = Limits.getLandLimit(land, Limits.LimitType.MAX_BANK_DEPOSIT);

        if ((amount + land.getBank()) >= limit) {
            Messages.send(player, "commands.deposit.bank_full");
            return true;
        }

        if (!PlayerBank.withdraw(player, amount)) {
            Messages.send(player, "commands.deposit.insufficient_funds");
            return true;
        }

        // Another player filled the bank, or the land is being deleted.
        if (!land.addToBank(amount, limit)) {
            OwedMoney.pay(player.getUniqueId(), amount);

            Messages.send(player, "commands.deposit.bank_full");

            return true;
        }

        Homestead.callEvent(new BankDepositEvent(land, amount));

        Messages.send(player, "commands.deposit.deposit_success", Formatter.getBalance(amount), land.getName());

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
