package me.tayebyassine.homestead.commands.operator.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.utility.java.ListUtility;
import org.bukkit.command.CommandSender;

/**
 * Admin sub-command ({@code /hsadmin plugin}) that prints server software and plugin data statistics
 * to the console.
 */
public final class PluginSubCmd extends SubCommandBuilder {

    /* Creates the plugin subcommand. */
    public PluginSubCmd() {
        super("plugin");
        setAdminPermission();
        setUsages(List.of("/hsadmin plugin"));
        setAllowedCommandSenders(CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Logger.info("Please wait...");

        ListUtility.printTable(new String[]{"Property", "Value"}, DataStats.combine(DataStats.infoRows(), DataStats.dataRows()));

        return true;
    }
}





