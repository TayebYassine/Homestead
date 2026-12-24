package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.economy.BankDepositEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.NumberUtils;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs deposit}) that deposits money from the player's balance into the current
 * region's bank.
 */
public final class DepositBankSubCmd extends SubCommandBuilder {

    /* Creates the deposit bank subcommand. */
    public DepositBankSubCmd() {
        super("deposit");
        setRegionPermission("homestead.actions.regions.deposit_bank");
        setUsage("/hs deposit [amount/all]");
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
            Messages.send(player, "commands.deposit.0");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.deposit.1");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.deposit.2");
            return true;
        }

        if (WarManager.isRegionInWar(region)) {
            Messages.send(player, "commands.deposit.3");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.DEPOSIT_MONEY, true)) {
            return true;
        }

        String amountInput = args[0];

        if (!amountInput.equalsIgnoreCase("all") && !NumberUtils.isValidDouble(amountInput)) {
            Messages.send(player, "commands.deposit.5");
            return true;
        }

        double amount = amountInput.equalsIgnoreCase("all")
                ? PlayerBank.get(player)
                : Double.parseDouble(amountInput);

        if (!Double.isFinite(amount) || amount <= 0) {
            Messages.send(player, "commands.deposit.6");
            return true;
        }

        if (amount > PlayerBank.get(player)) {
            Messages.send(player, "commands.deposit.7");
            return true;
        }

        double limit = Limits.getRegionLimit(region, Limits.LimitType.MAX_BANK_DEPOSIT);

        if ((amount + region.getBank()) >= limit) {
            Messages.send(player, "commands.deposit.8");
            return true;
        }

        if (!PlayerBank.withdraw(player, amount)) {
            Messages.send(player, "commands.deposit.7");
            return true;
        }

        // Another player filled the bank, or the region is being deleted.
        if (!region.addToBank(amount, limit)) {
            OwedMoney.pay(player.getUniqueId(), amount);
            Messages.send(player, "commands.deposit.8");
            return true;
        }

        Messages.send(player, "commands.deposit.9", Formatter.getBalance(amount), region.getName());

        Homestead.callEvent(new BankDepositEvent(region, amount));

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
            suggestions.add("all");
        }

        return suggestions;
    }
}




