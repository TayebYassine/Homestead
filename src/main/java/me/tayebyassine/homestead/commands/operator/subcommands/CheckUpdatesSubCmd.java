package me.tayebyassine.homestead.commands.operator.subcommands;

import java.util.List;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.utility.http.UpdateChecker;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;

/**
 * Admin sub-command ({@code /hsadmin updates}) that checks for a new plugin version.
 */
public final class CheckUpdatesSubCmd extends SubCommandBuilder {

    /* Creates the check updates subcommand. */
    public CheckUpdatesSubCmd() {
        super("updates");
        setAdminPermission();
        setUsages(List.of("/hsadmin updates"));
        setAllowedCommandSenders(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Homestead.getInstance().runAsyncTask(() -> {
            final UpdateChecker.FetchedUpdateData data = UpdateChecker.fetch();

            if (data.errored()) {
                Messages.send(sender, "commands.op_updates.fetch_failed");
                return;
            }

            if (data.current().equals(data.latest())) {
                Messages.send(sender, "commands.op_updates.latest_version");
            } else {
                Messages.send(sender, "commands.op_updates.outdated_version", data.current(), data.latest());
            }
        });

        return true;
    }
}





