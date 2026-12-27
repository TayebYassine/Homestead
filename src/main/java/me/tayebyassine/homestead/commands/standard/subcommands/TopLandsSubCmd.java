package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.gui.menus.land.TopLandsMenu;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sub-command ({@code /hs top}) that opens the top lands menu.
 */
public final class TopLandsSubCmd extends SubCommandBuilder {

    /* Creates the top lands subcommand. */
    public TopLandsSubCmd() {
        super("top");
        setLandPermission();
        setUsages(List.of("/hs top"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        new TopLandsMenu(player, true);

        return true;
    }
}
