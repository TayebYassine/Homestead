package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs setmembertax}) that sets the member tax of the current land.
 */
public final class SetMemberTaxSubCmd extends SubCommandBuilder {

    /* Creates the set member tax subcommand. */
    public SetMemberTaxSubCmd() {
        super("setmembertax");
        setLandPermission();
        setUsages(List.of("/hs setmembertax [tax amount]"));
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
            Messages.send(player, "commands.setmembertax.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.setmembertax.amount_required");
            return true;
        }

        if (!Homestead.VAULT.isEconomyReady()) {
            Messages.send(player, "commands.setmembertax.economy_disabled");

            Logger.warning(Logger.PredefinedMessage.ECONOMY_INTEGRATION_DISABLED);

            return true;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
            Messages.send(player, "commands.setmembertax.taxes_disabled");

            return true;
        }

        final String taxInput = args[0];

        if (!NumberUtility.isValidDouble(taxInput)) {
            Messages.send(player, "commands.setmembertax.invalid_number");
            return true;
        }

        final double taxAmount = Double.parseDouble(taxInput);

        final double minTax = Resources.<LandsFile>get(ResourceType.Lands).getMinTax();
        final double maxTax = Resources.<LandsFile>get(ResourceType.Lands).getMaxTax();

        if (taxAmount <= minTax || taxAmount > maxTax) {
            Messages.send(player, "commands.setmembertax.out_of_range", Formatter.getBalance(maxTax), Formatter.getBalance(maxTax));
            return true;
        }

        land.setTaxes(taxAmount);

        Messages.send(player, "commands.setmembertax.member_tax_updated");

        return true;
    }
}
