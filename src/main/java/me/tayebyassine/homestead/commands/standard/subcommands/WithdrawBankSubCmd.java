package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.economy.BankWithdrawEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.NumberUtils;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.withdraw.0");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.withdraw.1");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.withdraw.2");
            return true;
        }

        if (WarManager.isLandInWar(land)) {
            Messages.send(player, "commands.withdraw.3");
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.WITHDRAW_MONEY, true)) {
            return true;
        }

        String amountInput = args[0];

        if (!amountInput.equalsIgnoreCase("all") && !NumberUtils.isValidDouble(amountInput)) {
            Messages.send(player, "commands.withdraw.5");
            return true;
        }

        boolean all = amountInput.equalsIgnoreCase("all");

        // The money leaves the bank before the player gets it.
        double amount = all
                ? land.takeFromBank(Double.POSITIVE_INFINITY)
                : Double.parseDouble(amountInput);

        if (!Double.isFinite(amount) || amount <= 0) {
            Messages.send(player, "commands.withdraw.6");
            return true;
        }

        if (!all && !land.payFromBank(amount)) {
            Messages.send(player, "commands.withdraw.7");
            return true;
        }

        if (!PlayerBank.deposit(player, amount)) {
            // The bank is closed: what it had belongs to the owner.
            if (!land.addToBank(amount, Double.POSITIVE_INFINITY)) {
                OwedMoney.pay(land.getOwnerId(), amount);
            }

            Messages.send(player, "commands.withdraw.9");
            return true;
        }

        Messages.send(player, "commands.withdraw.8", Formatter.getBalance(amount), land.getName());

        Homestead.callEvent(new BankWithdrawEvent(land, amount));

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




