package me.tayebyassine.homestead.commands.operator.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin sub-command ({@code /hsadmin overrideflag}) that applies a flag state across every land,
 * ignoring the regular per-land permission checks.
 */
public final class OverrideFlagSubCmd extends SubCommandBuilder {

    /* Creates the override flag subcommand. */
    public OverrideFlagSubCmd() {
        super("overrideflag");
        setAdminPermission();
        setUsages(List.of("/hsadmin overrideflag [global/world/member] {member} [flag] (allow/deny)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Messages.send(sender, "commands.op_overrideflag.missing_arguments", getUsages());
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "member" -> handleMemberFlags(sender, args);
            case "global" -> handleGlobalFlags(sender, args);
            case "world" -> handleWorldFlags(sender, args);
            default -> Messages.send(sender, "commands.op_overrideflag.missing_arguments", getUsages());
        }

        return true;
    }

    /* Handles the member flags action. */
    private void handleMemberFlags(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Messages.send(sender, "commands.op_overrideflag.missing_arguments", getUsages());
            return;
        }

        final String targetName = args[1];
        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(sender, "commands.op_overrideflag.invalid_player");
            return;
        }

        final long flag = parsePlayerFlag(sender, args[2]);
        if (flag == -1) {
            return;
        }

        final String stateInput = args.length > 3 ? args[3] : null;

        for (Land land : LandManager.getAll()) {
            final Member member = MemberManager.getMemberOfLand(land, target);

            if (member == null) {
                continue;
            }

            final Group group = member.getGroup();

            if (group == null) {
                continue;
            }

            final long flags = group.getPlayerFlags();
            final boolean targetState = resolveTargetState(FlagCalculator.isFlagSet(flags, flag), stateInput);

            group.setPlayerFlags(targetState
                    ? FlagCalculator.addFlag(flags, flag)
                    : FlagCalculator.removeFlag(flags, flag));

            Messages.send(sender, "commands.op_overrideflag.member_flag_updated",
                    args[2], Formatter.getFlagState(targetState), targetName, land.getName());
        }

        Messages.send(sender, "commands.op_overrideflag.done");
    }

    /* Handles the global flags action. */
    private void handleGlobalFlags(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Messages.send(sender, "commands.op_overrideflag.missing_arguments", getUsages());
            return;
        }

        final long flag = parsePlayerFlag(sender, args[1]);
        if (flag == -1) {
            return;
        }

        final String stateInput = args.length > 2 ? args[2] : null;

        for (Land land : LandManager.getAll()) {
            final long flags = land.getPlayerFlags();
            final boolean targetState = resolveTargetState(FlagCalculator.isFlagSet(flags, flag), stateInput);

            land.setPlayerFlags(targetState
                    ? FlagCalculator.addFlag(flags, flag)
                    : FlagCalculator.removeFlag(flags, flag));

            Messages.send(sender, "commands.op_overrideflag.global_flag_updated",
                    args[1], Formatter.getFlagState(targetState), land.getName());
        }

        Messages.send(sender, "commands.op_overrideflag.done");
    }

    /* Handles the world flags action. */
    private void handleWorldFlags(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Messages.send(sender, "commands.op_overrideflag.missing_arguments", getUsages());
            return;
        }

        final String flagInput = args[1];

        if (!WorldFlag.getFlags().contains(flagInput)) {
            Messages.send(sender, "commands.op_overrideflag.invalid_flag");
            return;
        }

        final long flag = WorldFlag.parse(flagInput);
        final String stateInput = args.length > 2 ? args[2] : null;

        for (Land land : LandManager.getAll()) {
            final long flags = land.getWorldFlags();
            final boolean targetState = resolveTargetState(FlagCalculator.isFlagSet(flags, flag), stateInput);

            land.setWorldFlags(targetState
                    ? FlagCalculator.addFlag(flags, flag)
                    : FlagCalculator.removeFlag(flags, flag));

            Messages.send(sender, "commands.op_overrideflag.world_flag_updated",
                    flagInput, Formatter.getFlagState(targetState), land.getName());
        }

        Messages.send(sender, "commands.op_overrideflag.done");
    }

    /* Parses the player flag. */
    private long parsePlayerFlag(CommandSender sender, String flagInput) {
        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(sender, "commands.op_overrideflag.invalid_flag");
            return -1;
        }
        return PlayerFlag.parse(flagInput);
    }

    /* Resolves the target state. */
    private boolean resolveTargetState(boolean currentState, String stateInput) {
        return stateInput == null ? !currentState : parseFlagState(stateInput);
    }

    /* Parses the flag state. */
    private boolean parseFlagState(String input) {
        return switch (input.toLowerCase()) {
            case "1", "t", "true", "allow" -> true;
            default -> false;
        };
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(List.of("member", "global", "world"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "member" -> {
                    if (player != null) {
                        suggestions.addAll(getAllMemberNames());
                    }
                }
                case "global" -> suggestions.addAll(PlayerFlag.getFlags());
                case "world" -> suggestions.addAll(WorldFlag.getFlags());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("member")) {
            suggestions.addAll(PlayerFlag.getFlags());
        } else if ((args.length == 3 && (args[0].equalsIgnoreCase("global") || args[0].equalsIgnoreCase("world")))
                || (args.length == 4 && args[0].equalsIgnoreCase("member"))) {
            suggestions.addAll(List.of("allow", "deny"));
        }

        return suggestions;
    }

    /* Returns all member names. */
    private List<String> getAllMemberNames() {
        final List<String> names = new ArrayList<>();

        for (Land land : LandManager.getAll()) {
            for (Member member : MemberManager.getMembersOfLand(land)) {
                final OfflinePlayer bukkitMember = member.getPlayer();
                if (bukkitMember != null) {
                    names.add(bukkitMember.getName());
                }
            }
        }

        return names;
    }
}








