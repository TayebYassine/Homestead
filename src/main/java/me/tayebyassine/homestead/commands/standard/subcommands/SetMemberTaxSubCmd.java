package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.NumberUtils;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs setmembertax}) that sets the member tax of the current region.
 */
public final class SetMemberTaxSubCmd extends SubCommandBuilder {

    /* Creates the set member tax subcommand. */
    public SetMemberTaxSubCmd() {
        super("setmembertax");
        setRegionPermission();
        setUsage("/hs setmembertax [tax amount]");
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
            Messages.send(player, "commands.setmembertax.0");
            return true;
        }

        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setmembertax.1");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.setmembertax.2");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        if (!Resources.<RegionsFile>get(ResourceType.Regions).isTaxesEnabled()) {
            Messages.send(player, "commands.setmembertax.3");

            return true;
        }

        String taxInput = args[0];

        if (!NumberUtils.isValidDouble(taxInput)) {
            Messages.send(player, "commands.setmembertax.4");
            return true;
        }

        double taxAmount = Double.parseDouble(taxInput);

        double minTax = Resources.<RegionsFile>get(ResourceType.Regions).getMinTax();
        double maxTax = Resources.<RegionsFile>get(ResourceType.Regions).getMaxTax();

        if (taxAmount <= minTax || taxAmount > maxTax) {
            Messages.send(player, "commands.setmembertax.5", Formatter.getBalance(maxTax), Formatter.getBalance(maxTax));
            return true;
        }

        region.setTaxes(taxAmount);

        Messages.send(player, "commands.setmembertax.6");

        return true;
    }
}



