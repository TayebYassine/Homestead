package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.region.Rewards;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs rewards}) that opens the rewards menu of the current region.
 */
public final class RewardsSubCmd extends SubCommandBuilder {

    /* Creates the rewards subcommand. */
    public RewardsSubCmd() {
        super("rewards");
        setRegionPermission();
        setUsage("/hs rewards");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<RegionsFile>get(ResourceType.Regions).isRewardsEnabled()) {
            Messages.send(player, "commands.rewards.0");
            return true;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.rewards.1");
            return true;
        }

        new Rewards(player, region, player::closeInventory);

        return true;
    }
}



