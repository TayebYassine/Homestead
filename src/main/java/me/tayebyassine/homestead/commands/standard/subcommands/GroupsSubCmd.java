package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.menus.land.LandGroupsMenu;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-command ({@code /hs groups}) that manages groups of a land.
 */
public final class GroupsSubCmd extends SubCommandBuilder {

    private static final List<String> FLAG_STATES = List.of("allow", "deny");
    private static final List<String> ALLOW_INPUTS = List.of("1", "t", "true", "allow");
    private static final List<String> DENY_INPUTS = List.of("0", "f", "false", "deny");

    /* Creates the groups subcommand. */
    public GroupsSubCmd() {
        super("groups");
        setLandPermission();
        setUsages(List.of(
                "/hs groups create [name]",
                "/hs groups delete [name]",
                "/hs groups rename [name] [new name]",
                "/hs groups configure [name] flag players [flag] (state)",
                "/hs groups configure [name] flag control [flag] (state)",
                "/hs groups configure [name] priority up",
                "/hs groups configure [name] priority down",
                "/hs groups assign [player] [name]",
                "/hs groups unassign [player] (name)"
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

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.groups.no_selected_land");
            return true;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "commands.groups.owner_only");
            return true;
        }

        if (args.length == 0) {
            new LandGroupsMenu(player, land);
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "create" -> executeCreate(player, land, args);
            case "delete" -> executeDelete(player, land, args);
            case "rename" -> executeRename(player, land, args);
            case "configure" -> executeConfigure(player, land, args);
            case "assign" -> executeAssign(player, land, args);
            case "unassign" -> executeUnassign(player, land, args);
            default -> {
                sendUsage(player);
                yield true;
            }
        };
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        final List<String> suggestions = new ArrayList<>();
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            return suggestions;
        }

        if (args.length == 1) {
            suggestions.addAll(List.of("create", "delete", "rename", "configure", "assign", "unassign"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "delete", "rename", "configure" -> suggestions.addAll(GroupManager.getGroupNames(land));
                case "assign", "unassign" -> suggestions.addAll(getMemberNames(land));
            }
        } else if (args.length == 3) {
            switch (args[0].toLowerCase()) {
                case "configure" -> suggestions.addAll(List.of("flag", "priority"));
                case "assign", "unassign" -> suggestions.addAll(GroupManager.getGroupNames(land));
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("configure")) {
            if (args[2].equalsIgnoreCase("flag")) {
                suggestions.addAll(List.of("players", "control"));
            } else if (args[2].equalsIgnoreCase("priority")) {
                suggestions.addAll(List.of("up", "down"));
            }
        } else if (args.length == 5 && args[0].equalsIgnoreCase("configure")
                && args[2].equalsIgnoreCase("flag")) {
            if (args[3].equalsIgnoreCase("players")) {
                suggestions.addAll(PlayerFlag.getFlags());
            } else if (args[3].equalsIgnoreCase("control")) {
                suggestions.addAll(ControlFlag.getFlags());
            }
        } else if (args.length == 6 && args[0].equalsIgnoreCase("configure")
                && args[2].equalsIgnoreCase("flag")) {
            suggestions.addAll(FLAG_STATES);
        }

        return suggestions;
    }

    /* Runs the group create command. */
    private boolean executeCreate(Player player, Land land, String[] args) {
        if (args.length < 2) {
            sendUsage(player);
            return true;
        }

        final String name = args[1];

        if (!GroupManager.isValidGroupName(name)) {
            Messages.send(player, "commands.groups.invalid_group_name");
            return true;
        }

        if (GroupManager.isNameUsed(land.getUniqueId(), name)) {
            Messages.send(player, "commands.groups.group_name_in_use");
            return true;
        }

        final Group highest = GroupManager.getHighestGroup(land);
        final int priority = highest == null ? 0 : highest.getPriority() + 1;

        GroupManager.createGroup(land, name, priority);

        Messages.send(player, "commands.groups.group_created", name);

        return true;
    }

    /* Runs the group delete command. */
    private boolean executeDelete(Player player, Land land, String[] args) {
        if (args.length < 2) {
            sendUsage(player);
            return true;
        }

        final Group group = GroupManager.findGroup(land, args[1]);

        if (group == null) {
            Messages.send(player, "commands.groups.group_not_found", args[1]);
            return true;
        }

        if (GroupManager.getGroupCount(land) <= 1) {
            Messages.send(player, "commands.groups.cannot_delete_only_group");
            return true;
        }

        GroupManager.deleteGroup(group.getUniqueId());

        Messages.send(player, "commands.groups.group_deleted", group.getName());

        return true;
    }

    /* Runs the group rename command. */
    private boolean executeRename(Player player, Land land, String[] args) {
        if (args.length < 3) {
            sendUsage(player);
            return true;
        }

        final Group group = GroupManager.findGroup(land, args[1]);

        if (group == null) {
            Messages.send(player, "commands.groups.group_not_found", args[1]);
            return true;
        }

        final String newName = args[2];

        if (!GroupManager.isValidGroupName(newName)) {
            Messages.send(player, "commands.groups.invalid_group_name");
            return true;
        }

        if (GroupManager.isNameUsed(land.getUniqueId(), newName)) {
            Messages.send(player, "commands.groups.group_name_in_use");
            return true;
        }

        final String oldName = group.getName();

        GroupManager.renameGroup(group, newName);

        Messages.send(player, "commands.groups.group_renamed", oldName, newName);

        return true;
    }

    /* Runs the group configure command. */
    private boolean executeConfigure(Player player, Land land, String[] args) {
        if (args.length < 4) {
            sendUsage(player);
            return true;
        }

        final Group group = GroupManager.findGroup(land, args[1]);

        if (group == null) {
            Messages.send(player, "commands.groups.group_not_found", args[1]);
            return true;
        }

        return switch (args[2].toLowerCase()) {
            case "flag" -> configureFlag(player, group, args);
            case "priority" -> configurePriority(player, land, group, args);
            default -> {
                sendUsage(player);
                yield true;
            }
        };
    }

    /* Runs the group flag command. */
    private boolean configureFlag(Player player, Group group, String[] args) {
        if (args.length < 5) {
            sendUsage(player);
            return true;
        }

        final String type = args[3].toLowerCase();
        final String flagInput = args[4];
        final String stateInput = args.length > 5 ? args[5] : null;
        final boolean state;

        if (type.equals("players")) {
            if (!PlayerFlag.getFlags().contains(flagInput)) {
                Messages.send(player, "commands.groups.invalid_flag");
                return true;
            }

            if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagInput)) {
                Messages.send(player, "commands.groups.flag_disabled");
                return true;
            }

            final long flag = PlayerFlag.parse(flagInput);
            final long flags = group.getPlayerFlags();

            state = resolveState(flags, flag, stateInput);

            group.setPlayerFlags(applyFlag(flags, flag, state));
        } else if (type.equals("control")) {
            if (!ControlFlag.getFlags().contains(flagInput)) {
                Messages.send(player, "commands.groups.invalid_flag");
                return true;
            }

            final long flag = ControlFlag.parse(flagInput);
            final long flags = group.getControlFlags();

            state = resolveState(flags, flag, stateInput);

            group.setControlFlags(applyFlag(flags, flag, state));
        } else {
            sendUsage(player);
            return true;
        }

        Messages.send(player, "commands.groups.group_flag_updated", flagInput, Formatter.getFlagState(state), group.getName());

        return true;
    }

    /* Runs the group priority command. */
    private boolean configurePriority(Player player, Land land, Group group, String[] args) {
        final int direction = switch (args[3].toLowerCase()) {
            case "up" -> 1;
            case "down" -> -1;
            default -> 0;
        };

        if (direction == 0) {
            sendUsage(player);
            return true;
        }

        final List<Group> groups = GroupManager.getGroupsOfLand(land);
        int index = -1;

        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getUniqueId() == group.getUniqueId()) {
                index = i;
                break;
            }
        }

        if (index < 0) {
            Messages.send(player, "commands.groups.group_not_found", group.getName());
            return true;
        }

        final int targetIndex = index + direction;

        if (targetIndex < 0) {
            Messages.send(player, "commands.groups.group_already_lowest_rank");
            return true;
        }

        if (targetIndex >= groups.size()) {
            Messages.send(player, "commands.groups.group_already_highest_rank");
            return true;
        }

        groups.remove(index);
        groups.add(targetIndex, group);

        for (int i = 0; i < groups.size(); i++) {
            final Group current = groups.get(i);

            if (current.getPriority() != i) {
                current.setPriority(i);
            }
        }

        Messages.send(player, "commands.groups.group_priority_updated", group.getName());

        return true;
    }

    /* Runs the group assign command. */
    private boolean executeAssign(Player player, Land land, String[] args) {
        if (args.length < 3) {
            sendUsage(player);
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[1]);

        if (target == null) {
            Messages.send(player, "commands.groups.invalid_player_name", args[1]);
            return true;
        }

        final Group group = GroupManager.findGroup(land, args[2]);

        if (group == null) {
            Messages.send(player, "commands.groups.group_not_found", args[2]);
            return true;
        }

        final Member member = MemberManager.getMemberOfLand(land, target);

        if (member == null) {
            Messages.send(player, "commands.groups.player_not_member");
            return true;
        }

        member.setGroupId(group.getUniqueId());

        Messages.send(player, "commands.groups.player_assigned_to_group", target.getName(), group.getName());

        return true;
    }

    /* Runs the group unassign command. */
    private boolean executeUnassign(Player player, Land land, String[] args) {
        if (args.length < 2) {
            sendUsage(player);
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[1]);

        if (target == null) {
            Messages.send(player, "commands.groups.invalid_player_name", args[1]);
            return true;
        }

        final Member member = MemberManager.getMemberOfLand(land, target);
        final Group group = member == null ? null : member.getGroup();

        if (group == null) {
            Messages.send(player, "commands.groups.player_not_in_group");
            return true;
        }

        if (args.length > 2 && !group.getName().equalsIgnoreCase(args[2])) {
            Messages.send(player, "commands.groups.player_not_in_group");
            return true;
        }

        final Group lowest = GroupManager.getLowestGroup(land);

        if (lowest == null || lowest.getUniqueId() == group.getUniqueId()) {
            Messages.send(player, "commands.groups.cannot_unassign_lowest_group");
            return true;
        }

        if (!MemberManager.moveToLowestGroup(member)) {
            Messages.send(player, "commands.groups.player_not_in_group");
            return true;
        }

        Messages.send(player, "commands.groups.player_unassigned_to_lowest_group",
                target.getName(), group.getName(), lowest.getName());

        return true;
    }

    /* Sends the command usage. */
    private void sendUsage(Player player) {
        Messages.send(player, "commands.groups.missing_arguments", String.join(", ", getUsages()));
    }

    /* Resolves the new state of a flag. */
    private boolean resolveState(long flags, long flag, String stateInput) {
        if (stateInput == null) {
            return !FlagCalculator.isFlagSet(flags, flag);
        }

        final String input = stateInput.toLowerCase();

        if (ALLOW_INPUTS.contains(input)) {
            return true;
        }

        if (DENY_INPUTS.contains(input)) {
            return false;
        }

        return !FlagCalculator.isFlagSet(flags, flag);
    }

    /* Applies the flag. */
    private long applyFlag(long flags, long flag, boolean set) {
        return set ? FlagCalculator.addFlag(flags, flag) : FlagCalculator.removeFlag(flags, flag);
    }

    /* Returns the member names. */
    private List<String> getMemberNames(Land land) {
        final List<String> names = new ArrayList<>();

        for (Member member : MemberManager.getMembersOfLand(land)) {
            final OfflinePlayer bukkitMember = member.getPlayer();

            if (bukkitMember != null) {
                names.add(bukkitMember.getName());
            }
        }

        return names;
    }
}
