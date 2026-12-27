package me.tayebyassine.homestead.commands.operator;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.operator.subcommands.*;
import me.tayebyassine.homestead.utility.java.StringSimilarity;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;

/**
 * Admin command ({@code /homesteadadmin}, {@code /hsadmin}) used to manage the plugin and perform
 * administrative operations on lands.
 */
public final class HomesteadAdminCommand extends CommandBuilder {

    /* Creates a new HomesteadAdminCommand instance. */
    public HomesteadAdminCommand() {
        super("homesteadadmin", "hsadmin");

        setPermission("homestead.commands.homesteadadmin");
        setUsages(List.of("/hsadmin [sub-command]"));

        registerSubCommand(new ExportSubCmd());
        registerSubCommand(new PluginSubCmd());
        registerSubCommand(new ReloadSubCmd());
        registerSubCommand(new CheckUpdatesSubCmd());
        registerSubCommand(new ImportSubCmd());
        registerSubCommand(new OverrideFlagSubCmd());
        registerSubCommand(new ClaimSubCmd());
        registerSubCommand(new UnclaimSubCmd());
        registerSubCommand(new TransferOwnershipSubCmd());
        registerSubCommand(new ProtectionModeSubCmd());
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return true;
        }

        final String attempted = args[0].toLowerCase();
        final String similarity = String.join(", ", StringSimilarity.find(getSubCommandNames(), attempted));

        Messages.send(sender, "commands.op_hsadmin.subcommand_not_found", similarity);

        return true;
    }
}
