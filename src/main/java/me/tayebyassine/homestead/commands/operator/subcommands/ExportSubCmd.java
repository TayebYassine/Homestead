package me.tayebyassine.homestead.commands.operator.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.utility.java.ListUtility;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin sub-command ({@code /hsadmin export}) that exports all plugin data from the active database
 * provider into a target provider, asynchronously.
 */
public final class ExportSubCmd extends SubCommandBuilder {

    /* Creates the export subcommand. */
    public ExportSubCmd() {
        super("export");
        setAdminPermission();
        setUsages(List.of("/hsadmin export [provider]"));
        setAllowedCommandSenders(CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Logger.error("Insufficient arguments, usage: ", String.join(", ", getUsages()));
            return true;
        }

        final Driver provider = Driver.parse(args[0]);

        if (provider == null) {
            Logger.error("Incorrect provider provided.");
            return true;
        }

        if (!Database.isImported()) {
            Logger.error(Database.NOT_IMPORTED_MESSAGE);
            return true;
        }

        final Database database = Homestead.DATABASE;

        if (database != null && database.getProvider() == provider) {
            Logger.error("Provider already in use.");
            return true;
        }

        Logger.info("Please wait...");

        Logger.warning("-".repeat(70));
        for (int i = 0; i < 5; i++) {
            Logger.warning("THE DATA EXPORTER IS ASYNCHRONOUS, PLEASE DO **NOT** SHUT DOWN YOUR SERVER UNTIL YOU SEE \"Done!\".");
        }
        Logger.warning("-".repeat(70));

        Homestead.getInstance().runAsyncTask(() -> export(provider));

        return true;
    }

    /* Exports the value. */
    private void export(Driver provider) {
        try {
            final Database instance = new Database(provider);

            final int refused;
            try {
                refused = instance.replaceContents();
            } finally {
                instance.closeConnection();
            }

            if (refused > 0) {
                Logger.error(refused + " rows were refused by the target database, they are not in it. The log names each of them.");
            }

            Logger.info("Done!");

            ListUtility.printTable(new String[]{"Model", "Exported"}, DataStats.dataRows());
        } catch (Exception | Error e) {
            Logger.error("The data could not be exported.");
            Logger.error(e);
        }
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(List.of("SQLite", "MySQL", "PostgreSQL", "MariaDB"));
        }

        return suggestions;
    }
}





