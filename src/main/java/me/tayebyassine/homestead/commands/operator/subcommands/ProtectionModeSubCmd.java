package me.tayebyassine.homestead.commands.operator.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ProtectionMode;
import org.bukkit.command.CommandSender;

/**
 * Admin sub-command ({@code /hsadmin protectionmode}) that toggles the plugin-wide lock-down state.
 */
public final class ProtectionModeSubCmd extends SubCommandBuilder {

    /* Creates the protection mode subcommand. */
    public ProtectionModeSubCmd() {
        super("protectionmode");
        setAdminPermission();
        setUsages(List.of("/hsadmin protectionmode [true|false]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        if (args.length == 0) {
            Messages.send(sender, "commands.op_protectionmode.current_status", ProtectionMode.isEnabled() ? "enabled" : "disabled");
            // Also without protection mode, changes may be refused.
            Database.refusesChanges(sender);
            return true;
        }

        final Boolean target = parse(args[0]);

        if (target == null) {
            Messages.send(sender, "commands.op_protectionmode.missing_arguments", getUsages());
            return true;
        }

        if (target == ProtectionMode.isEnabled()) {
            // It stays on now, also if it was the plugin that turned it on.
            if (target) {
                ProtectionMode.setEnabled(true);
            }

            Messages.send(sender, "commands.op_protectionmode.already_status", target ? "enabled" : "disabled");
            return true;
        }

        if (!target && !Database.isImported()) {
            sender.sendMessage(Database.NOT_IMPORTED_MESSAGE);
            return true;
        }

        ProtectionMode.setEnabled(target);

        if (target) {
            Messages.send(sender, "commands.op_protectionmode.enabled");
        } else {
            Messages.send(sender, "commands.op_protectionmode.disabled");
            Database.refusesChanges(sender);
        }

        return true;
    }

    /* Parses the input. */
    private Boolean parse(String value) {
        return switch (value.toLowerCase()) {
            case "true", "on", "enable", "enabled", "yes", "1" -> true;
            case "false", "off", "disable", "disabled", "no", "0" -> false;
            default -> null;
        };
    }
}
