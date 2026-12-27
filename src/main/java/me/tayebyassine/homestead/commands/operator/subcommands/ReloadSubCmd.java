package me.tayebyassine.homestead.commands.operator.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;

/**
 * Admin sub-command ({@code /hsadmin reload}) that reloads the plugin's resource files.
 */
public final class ReloadSubCmd extends SubCommandBuilder {

    /* Creates the reload subcommand. */
    public ReloadSubCmd() {
        super("reload");
        setAdminPermission();
        setUsages(List.of("/hsadmin reload"));
        setAllowedCommandSenders(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Homestead instance = Homestead.getInstance();

        Messages.send(sender, "commands.op_reload.reload_started");

        try {
            Resources.load(instance);

            Database.lookForUnsavedFiles();

            ChunkBorder.stopAll();

            instance.restartPeriodicTasks();

            Messages.send(sender, "commands.op_reload.reload_done");
        } catch (Exception e) {
            Messages.send(sender, "commands.op_reload.reload_error");

            Logger.error(e);
        }

        return true;
    }
}





