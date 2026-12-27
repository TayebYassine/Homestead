package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.gui.menus.flag.GlobalPlayerFlagsMenu;
import me.tayebyassine.homestead.gui.menus.flag.LandWorldFlagsMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs flags}) that manages global and world flags of the current land.
 */
public final class FlagsSubCmd extends SubCommandBuilder {

    private static final List<String> SET_TYPES = List.of("global", "world");
    private static final List<String> FLAG_STATES = List.of("allow", "deny");
    private static final List<String> ALLOW_INPUTS = List.of("1", "t", "true", "allow");
    private static final List<String> DENY_INPUTS = List.of("0", "f", "false", "deny");

    /* Creates the flags subcommand. */
    public FlagsSubCmd() {
        super("flags");
        setLandPermission();
        setUsages(List.of(
                "/hs flags global [flag] (allow/deny)",
                "/hs flags world [flag] (allow/deny)"
        ));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (args.length < 1) {
            Messages.send(player, "commands.flags.missing_arguments", String.join(", ", getUsages()));
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.flags.no_selected_land");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "global" -> handleGlobalFlags(player, land, args);
            case "world" -> handleWorldFlags(player, land, args);
            default -> Messages.send(player, "commands.flags.invalid_set_type");
        }

        return true;
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();
        final String setType = args[0].toLowerCase();

        switch (args.length) {
            case 1 -> suggestions.addAll(SET_TYPES);
            case 2 -> {
                switch (setType) {
                    case "global" -> suggestions.addAll(PlayerFlag.getFlags());
                    case "world" -> suggestions.addAll(WorldFlag.getFlags());
                }
            }
            case 3 -> {
                if (setType.equals("global") || setType.equals("world")) {
                    suggestions.addAll(FLAG_STATES);
                }
            }
        }

        return suggestions;
    }

    /* Handles the global flags action. */
    private void handleGlobalFlags(Player player, Land land, String[] args) {
        if (!PlayerPermissions.isOperator(player) && !(player.hasPermission("homestead.actions.lands.update.flags.global") && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_GLOBAL_FLAGS))) {
            Messages.send(player, "commands.flags.no_player_flags_permission");
            return;
        }

        if (args.length == 1) {
            new GlobalPlayerFlagsMenu(player, land);
            return;
        }

        final String flagInput = args[1];

        if (!PlayerFlag.hasFlag(flagInput)) {
            Messages.send(player, "commands.flags.invalid_flag");
            return;
        }

        if (!Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagInput)) {
            Messages.send(player, "commands.flags.flag_disabled");
            return;
        }

        final long flag = PlayerFlag.parse(flagInput);
        final boolean newState = toggleFlag(land.getPlayerFlags(), flag, args);

        land.setPlayerFlags(applyFlag(land.getPlayerFlags(), flag, newState));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagInput, land.getName(), Formatter.getFlagState(newState));

        Messages.send(player, "commands.flags.global_flag_updated", flagInput, Formatter.getFlagState(newState), land.getName());
    }

    /* Handles the world flags action. */
    private void handleWorldFlags(Player player, Land land, String[] args) {
        if (!PlayerPermissions.isOperator(player) && !(player.hasPermission("homestead.actions.lands.update.flags.world") && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_WORLD_FLAGS))) {
            Messages.send(player, "commands.flags.no_world_flags_permission");
            return;
        }

        if (args.length == 1) {
            new LandWorldFlagsMenu(player, land);
            return;
        }

        final String flagInput = args[1];

        if (!WorldFlag.hasFlag(flagInput)) {
            Messages.send(player, "commands.flags.invalid_flag");
            return;
        }

        if (!Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagInput)) {
            Messages.send(player, "commands.flags.flag_disabled");
            return;
        }

        final long flag = WorldFlag.parse(flagInput);

        if (flag == WorldFlag.WARS.getBitmask() && Cooldown.hasCooldown(player, Cooldown.Type.WAR_FLAG_DISABLED)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        final boolean newState = toggleFlag(land.getWorldFlags(), flag, args);

        land.setWorldFlags(applyFlag(land.getWorldFlags(), flag, newState));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagInput, land.getName(), Formatter.getFlagState(newState));

        Messages.send(player, "commands.flags.world_flag_updated", flagInput, Formatter.getFlagState(newState), land.getName());
    }

    /* Toggles the flag. */
    private boolean toggleFlag(long currentFlags, long flag, String[] args) {
        final boolean currentState = FlagCalculator.isFlagSet(currentFlags, flag);

        if (args.length > 2) {
            final String input = args[2].toLowerCase();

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
}
