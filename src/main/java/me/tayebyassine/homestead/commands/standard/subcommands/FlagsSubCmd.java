package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.gui.menus.flag.GlobalPlayerFlagsMenu;
import me.tayebyassine.homestead.gui.menus.flag.LandWorldFlagsMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs flags}) that manages player, global, and world flags of the current land.
 */
public final class FlagsSubCmd extends SubCommandBuilder {

    private static final List<String> SET_TYPES = List.of("member", "global", "world");
    private static final List<String> FLAG_STATES = List.of("allow", "deny");
    private static final List<String> ALLOW_INPUTS = List.of("1", "t", "true", "allow");
    private static final List<String> DENY_INPUTS = List.of("0", "f", "false", "deny");

    /* Creates the flags subcommand. */
    public FlagsSubCmd() {
        super("flags");
        setLandPermission();
        setUsages(List.of("/hs flags [global/world/member] {member} [flag] (allow/deny)"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.flags.0");
            return true;
        }

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            Messages.send(player, "commands.flags.1");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "member" -> handleMemberFlags(player, land, args);
            case "global" -> handleGlobalFlags(player, land, args);
            case "world" -> handleWorldFlags(player, land, args);
            default -> Messages.send(player, "commands.flags.4", getUsages());
        }

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();
        String setType = args[0].toLowerCase();

        switch (args.length) {
            case 1 -> suggestions.addAll(SET_TYPES);
            case 2 -> {
                switch (setType) {
                    case "member" -> suggestions.addAll(getMemberNames(player));
                    case "global" -> suggestions.addAll(PlayerFlag.getFlags());
                    case "world" -> suggestions.addAll(WorldFlag.getFlags());
                }
            }
            case 3 -> {
                if (setType.equals("member")) {
                    suggestions.addAll(PlayerFlag.getFlags());
                } else if (setType.equals("global") || setType.equals("world")) {
                    suggestions.addAll(FLAG_STATES);
                }
            }
            case 4 -> {
                if (setType.equals("member")) {
                    suggestions.addAll(FLAG_STATES);
                }
            }
        }

        return suggestions;
    }

    /* Handles the member flags action. */
    private void handleMemberFlags(Player player, Land land, String[] args) {
        if (!checkPermission(player, land, "homestead.actions.lands.update.flags.members", ControlFlag.SET_MEMBER_FLAGS)) {
            return;
        }

        if (args.length < 3) {
            Messages.send(player, "commands.flags.4", getUsages());
            return;
        }

        OfflinePlayer target = resolveTarget(player, args[1]);

        if (target == null) {
            return;
        }

        Member member = MemberManager.getMemberOfLand(land, target);

        if (member == null) {
            Messages.send(player, "commands.flags.6");
            return;
        }

        if (!canModifyMemberFlags(player, land, target)) {
            Messages.send(player, "commands.flags.7");
            return;
        }

        String flagInput = args[2];

        if (!isValidPlayerFlag(player, flagInput)) {
            return;
        }

        Group group = member.getGroup();

        if (group == null) {
            Messages.send(player, "common.no_permission");
            return;
        }

        long flag = PlayerFlag.parse(flagInput);
        boolean newState = toggleFlag(group.getPlayerFlags(), flag, args, 3);

        group.setPlayerFlags(applyFlag(group.getPlayerFlags(), flag, newState));

        Messages.send(player, "commands.flags.10", flagInput, Formatter.getFlagState(newState),
                target.getName(), land.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, member.getPlayerName(), Formatter.getFlagState(newState));
    }

    /* Handles the global flags action. */
    private void handleGlobalFlags(Player player, Land land, String[] args) {
        if (!checkPermission(player, land, "homestead.actions.lands.update.flags.global", ControlFlag.SET_GLOBAL_FLAGS)) {
            return;
        }

        if (args.length == 1) {
            new GlobalPlayerFlagsMenu(player, land);
            return;
        }

        String flagInput = args[1];

        if (!isValidPlayerFlag(player, flagInput)) {
            return;
        }

        long flag = PlayerFlag.parse(flagInput);
        boolean newState = toggleFlag(land.getPlayerFlags(), flag, args, 2);

        land.setPlayerFlags(applyFlag(land.getPlayerFlags(), flag, newState));

        Messages.send(player, "commands.flags.11", flagInput, Formatter.getFlagState(newState), land.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, land.getName(), Formatter.getFlagState(newState));
    }

    /* Handles the world flags action. */
    private void handleWorldFlags(Player player, Land land, String[] args) {
        if (!checkPermission(player, land, "homestead.actions.lands.update.flags.world", ControlFlag.SET_WORLD_FLAGS)) {
            return;
        }

        if (args.length == 1) {
            new LandWorldFlagsMenu(player, land);
            return;
        }

        String flagInput = args[1];

        if (!isValidWorldFlag(player, flagInput)) {
            return;
        }

        long flag = WorldFlag.parse(flagInput);

        if (flag == WorldFlag.WARS.getBitmask() && Cooldown.hasCooldown(player, Cooldown.Type.WAR_FLAG_DISABLED)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        boolean newState = toggleFlag(land.getWorldFlags(), flag, args, 2);

        land.setWorldFlags(applyFlag(land.getWorldFlags(), flag, newState));

        Messages.send(player, "commands.flags.12", flagInput, Formatter.getFlagState(newState), land.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, land.getName(), Formatter.getFlagState(newState));
    }

    /* Checks the permission. */
    private boolean checkPermission(Player player, Land land, String permission, ControlFlag flag) {
        if (!player.hasPermission(permission)) {
            // TODO remove this in the future
            // Messages.send(player, "commands.flags.2");
            return false;
        }

        return PlayerUtility.hasControlPermissionFlag(land, player, flag, true);
    }

    /* Resolves the target. */
    private OfflinePlayer resolveTarget(Player player, String targetName) {
        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(targetName);

        if (target == null) {
            Messages.send(player, "commands.flags.5");
        }

        return target;
    }

    /* Checks whether the player can modify member flags. */
    private boolean canModifyMemberFlags(Player player, Land land, OfflinePlayer target) {
        return PlayerUtility.isOperator(player) || land.isOwner(player) || !PlayerUtility.equals(player, target);
    }

    /* Checks whether the player flag is valid. */
    private boolean isValidPlayerFlag(Player player, String flagInput) {
        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.flags.8");
            return false;
        }

        return isFlagEnabled(player, flagInput);
    }

    /* Checks whether the world flag is valid. */
    private boolean isValidWorldFlag(Player player, String flagInput) {
        if (!WorldFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.flags.8");
            return false;
        }

        return isFlagEnabled(player, flagInput);
    }

    /* Checks whether the flag is enabled. */
    private boolean isFlagEnabled(Player player, String flagInput) {
        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagInput)) {
            Messages.send(player, "commands.flags.9");
            return false;
        }

        return true;
    }

    /* Toggles the flag. */
    private boolean toggleFlag(long currentFlags, long flag, String[] args, int stateIndex) {
        boolean currentState = FlagCalculator.isFlagSet(currentFlags, flag);

        if (args.length > stateIndex) {
            String input = args[stateIndex].toLowerCase();

            if (ALLOW_INPUTS.contains(input)) {
                return true;
            }

            if (DENY_INPUTS.contains(input)) {
                return false;
            }
        }

        return !currentState;
    }

    /* Applies the flag. */
    private long applyFlag(long flags, long flag, boolean set) {
        return set ? FlagCalculator.addFlag(flags, flag) : FlagCalculator.removeFlag(flags, flag);
    }

    /* Returns the member names. */
    private List<String> getMemberNames(Player player) {
        List<String> names = new ArrayList<>();

        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            return names;
        }

        for (Member member : MemberManager.getMembersOfLand(land)) {
            OfflinePlayer bukkitMember = member.getPlayer();

            if (bukkitMember != null) {
                names.add(bukkitMember.getName());
            }
        }

        return names;
    }
}






