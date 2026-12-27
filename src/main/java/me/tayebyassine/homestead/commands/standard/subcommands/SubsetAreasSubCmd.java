package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerJoinSubsetAreaEvent;
import me.tayebyassine.homestead.api.events.player.PlayerLeftSubsetAreaEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.menus.subsetarea.SubsetAreasMenu;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.subsetarea.SubsetAreaUtility;
import org.bukkit.Chunk;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs subsetareas}) that manages the subset-areas of the current land: create,
 * configure, and manage their players and flags.
 */
public final class SubsetAreasSubCmd extends SubCommandBuilder {

    /* Creates the subset areas subcommand. */
    public SubsetAreasSubCmd() {
        super("subset_areas");
        setLandPermission();
        setUsages(List.of("/hs subsetareas [create|conf] [args]"));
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
            Messages.send(player, "commands.subsetareas.no_selected_land");
            return true;
        }

        if (args.length == 0) {
            new SubsetAreasMenu(player, land);
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            return true;
        }

        return switch (args[0]) {
            case "create" -> executeCreate(player, land, args);
            case "tool" -> executeTool(player);
            case "conf" -> executeConfig(player, land, args);
            default -> {
                Messages.send(player, "commands.subsetareas.missing_arguments", getUsages());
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

        if (args.length == 1) {
            suggestions.addAll(List.of("create", "conf", "tool"));
        } else if (args.length == 2 && args[0].equals("conf")) {
            final Land land = SelectedLandSession.get(player);

            if (land != null) {
                suggestions.addAll(SubsetAreaManager.getSubsetAreasOfLand(land.getUniqueId()).stream()
                        .map(SubsetArea::getName).toList());
            }
        } else if (args.length == 3 && args[0].equals("conf")) {
            suggestions.addAll(List.of("delete", "rename", "resize", "flags", "players"));
        } else if (args.length == 4 && args[0].equals("conf")) {
            if (args[2].equals("flags")) {
                suggestions.addAll(PlayerFlag.getFlags());
            } else if (args[2].equals("players")) {
                suggestions.addAll(List.of("add", "remove", "flags"));
            }
        } else if (args.length == 5 && args[0].equals("conf") && args[2].equals("players")) {
            if (args[3].equals("add") || args[3].equals("remove") || args[3].equals("flags")) {
                suggestions.addAll(getMemberNames(player));
            }
        } else if (args.length == 5 && args[0].equals("conf") && args[2].equals("flags")) {
            suggestions.addAll(List.of("allow", "deny"));
        } else if (args.length == 6 && args[0].equals("conf") && args[2].equals("players")
                && args[3].equals("flags")) {
            suggestions.addAll(PlayerFlag.getFlags());
        } else if (args.length == 7 && args[0].equals("conf") && args[2].equals("players")
                && args[3].equals("flags")) {
            suggestions.addAll(List.of("allow", "deny"));
        }

        return suggestions;
    }

    /* Runs the subset area create command. */
    private boolean executeCreate(Player player, Land land, String[] args) {
        if (args.length < 2) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas create [name]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.create")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        final Selection session = SelectionToolListener.getPlayerSession(player);

        if (session == null) {
            Messages.send(player, "commands.subsetareas.corners_not_selected");
            return true;
        }

        final Block firstCorner = session.getFirstPosition();
        final Block secondCorner = session.getSecondPosition();

        if (!isSelectionInsideLand(land, firstCorner, secondCorner)) {
            Messages.send(player, "commands.subsetareas.area_outside_land");
            return true;
        }

        if (SubsetAreaUtility.isIntersectingOtherSubsetArea(land.getUniqueId(), new SeBlock(firstCorner),
                new SeBlock(secondCorner))) {
            Messages.send(player, "commands.subsetareas.area_overlaps_subset_area");
            return true;
        }

        final String name = args[1];

        if (!SubsetAreaManager.isValidSubsetAreaName(name)) {
            Messages.send(player, "commands.subsetareas.invalid_subset_area_name");
            return true;
        }

        if (SubsetAreaManager.isNameUsed(land.getUniqueId(), name)) {
            Messages.send(player, "commands.subsetareas.subset_area_name_in_use");
            return true;
        }

        if (Limits.hasReachedLimit(land, Limits.LimitType.SUBSETAREAS_PER_LAND)) {
            Messages.send(player, "commands.subsetareas.subset_area_limit_reached");
            return true;
        }

        final int volume = SubsetAreaUtility.getVolume(firstCorner, secondCorner);
        final int maxVolume = Limits.getLandLimit(land, Limits.LimitType.MAX_SUBSETAREA_VOLUME);

        if (volume > maxVolume) {
            Messages.send(player, "commands.subsetareas.area_too_big", volume, maxVolume);
            return true;
        }

        SubsetAreaManager.createSubsetArea(land, name, firstCorner.getWorld(), firstCorner, secondCorner);

        SelectionToolListener.cancelPlayerSession(player);

        Messages.send(player, "commands.subsetareas.subset_area_created", land.getName(), volume);

        LogManager.addLog(land, player, LogManager.PredefinedLog.CREATE_SUBSETAREA);

        return true;
    }

    /* Runs the subset area tool command. */
    private boolean executeTool(Player player) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.SELECTION_TOOL)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        final Map<Integer, ItemStack> leftover = player.getInventory().addItem(SelectionToolListener.getSelectionToolItem());

        for (ItemStack item : leftover.values()) {
            player.getWorld().dropItem(player.getLocation(), item);
        }

        Messages.send(player, "commands.subsetareas.selection_tool_received");

        Cooldown.startCooldown(player, Cooldown.Type.SELECTION_TOOL);

        return true;
    }

    /* Runs the subset area config command. */
    private boolean executeConfig(Player player, Land land, String[] args) {
        if (args.length < 3) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas conf [subsetarea name] [action] (params)");
            return true;
        }

        final String subsetAreaName = args[1];

        final SubsetArea subsetArea = SubsetAreaManager.findSubsetArea(land.getUniqueId(), subsetAreaName);

        if (subsetArea == null) {
            Messages.send(player, "commands.subsetareas.subset_area_not_found");
            return true;
        }

        return switch (args[2]) {
            case "delete" -> configDelete(player, land, subsetArea);
            case "rename" -> configRename(player, land, subsetArea, args);
            case "resize" -> configResize(player, land, subsetArea);
            case "flags" -> configFlags(player, land, subsetArea, args);
            case "players" -> configPlayers(player, land, subsetArea, args);
            default -> {
                Messages.send(player, "commands.subsetareas.missing_arguments",
                        "/hs subsetareas conf [subsetarea name] [delete|rename|resize|flags|players] (params)");
                yield true;
            }
        };
    }

    /* Runs the subset area delete command. */
    private boolean configDelete(Player player, Land land, SubsetArea subsetArea) {
        if (!player.hasPermission("homestead.actions.lands.subsetareas.delete")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        SubsetAreaManager.deleteSubsetArea(subsetArea.getUniqueId());

        Messages.send(player, "commands.subsetareas.subset_area_deleted", subsetArea.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.DELETE_SUBSETAREA);

        return true;
    }

    /* Runs the subset area rename command. */
    private boolean configRename(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (!player.hasPermission("homestead.actions.lands.subsetareas.update.name")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas conf [subsetarea name] rename [new name]");
            return true;
        }

        final String newName = args[3];

        if (!SubsetAreaManager.isValidSubsetAreaName(newName)) {
            Messages.send(player, "commands.subsetareas.invalid_subset_area_name");
            return true;
        }

        if (subsetArea.getName().equalsIgnoreCase(newName)) {
            Messages.send(player, "commands.subsetareas.no_changes");
            return true;
        }

        if (SubsetAreaManager.isNameUsed(land.getUniqueId(), newName)) {
            Messages.send(player, "commands.subsetareas.subset_area_name_in_use");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(newName)) {
            Messages.send(player, "commands.subsetareas.minimessage_forbidden");
            return true;
        }

        final String oldName = subsetArea.getName();

        subsetArea.setName(newName);

        Messages.send(player, "commands.subsetareas.subset_area_renamed", oldName, newName);

        return true;
    }

    /* Runs the subset area resize command. */
    private boolean configResize(Player player, Land land, SubsetArea subsetArea) {
        if (!player.hasPermission("homestead.actions.lands.subsetareas.resize")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        final Selection session = SelectionToolListener.getPlayerSession(player);

        if (session == null) {
            Messages.send(player, "commands.subsetareas.corners_not_selected");
            return true;
        }

        final Block firstCorner = session.getFirstPosition();
        final Block secondCorner = session.getSecondPosition();

        if (!firstCorner.getWorld().getUID().equals(subsetArea.getWorldId())
                || !isSelectionInsideLand(land, firstCorner, secondCorner)) {
            Messages.send(player, "commands.subsetareas.area_outside_land");
            return true;
        }

        final SubsetArea intersectedSubsetArea = SubsetAreaUtility.getIntersectedSubsetArea(land.getUniqueId(),
                new SeBlock(firstCorner), new SeBlock(secondCorner));

        if (intersectedSubsetArea != null && intersectedSubsetArea.getUniqueId() != subsetArea.getUniqueId()) {
            Messages.send(player, "commands.subsetareas.area_overlaps_subset_area");
            return true;
        }

        subsetArea.setPoint1(firstCorner);
        subsetArea.setPoint2(secondCorner);

        Messages.send(player, "commands.subsetareas.subset_area_resized");

        return true;
    }

    /* Runs the subset area flags command. */
    private boolean configFlags(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (!player.hasPermission("homestead.actions.lands.subsetareas.update.flags.global")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas conf [subsetarea name] flags [flag] (state)");
            return true;
        }

        final String flagInput = args[3];

        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.subsetareas.invalid_flag");
            return true;
        }

        final long flags = subsetArea.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagInput);

        final boolean denyState = resolveDenyState(FlagCalculator.isFlagSet(flags, flag),
                args.length > 4 ? args[4] : null);

        subsetArea.setPlayerFlags(denyState ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        Messages.send(player, "commands.subsetareas.subset_area_member_flag_updated", flagInput, Formatter.getFlagState(!denyState), subsetArea.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, subsetArea.getName(), Formatter.getFlagState(!denyState));

        return true;
    }

    /* Runs the subset area players command. */
    private boolean configPlayers(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (args.length < 4) {
            Messages.send(player, "commands.subsetareas.missing_arguments",
                    "/hs subsetareas conf [subsetarea name] players [add|remove|flags] ...");
            return true;
        }

        return switch (args[3].toLowerCase()) {
            case "add" -> playersAdd(player, land, subsetArea, args);
            case "remove" -> playersRemove(player, land, subsetArea, args);
            case "flags" -> playersFlags(player, land, subsetArea, args);
            default -> {
                Messages.send(player, "commands.subsetareas.missing_arguments",
                        "/hs subsetareas conf [subsetarea name] players [add|remove|flags] ...");
                yield true;
            }
        };
    }

    /* Adds a player to the subset area. */
    private boolean playersAdd(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (args.length < 5) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas conf [subsetarea name] players add [player]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.players.add")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subsetareas.invalid_player_name", args[4]);
            return true;
        }

        if (land.isOwner(target)) {
            Messages.send(player, "commands.subsetareas.cannot_target_self");
            return true;
        }

        if (!MemberManager.isMemberOfLand(land, target)) {
            Messages.send(player, "commands.subsetareas.player_not_trusted");
            return true;
        }

        if (MemberManager.isMemberOfSubsetArea(subsetArea, target)) {
            Messages.send(player, "commands.subsetareas.player_already_in_subset_area");
            return true;
        }

        MemberManager.addMemberToSubsetArea(target, subsetArea);

        Messages.send(player, "commands.subsetareas.player_added_to_subset_area", target.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.ADD_PLAYER_SUBSETAREA,
                target.getName(), subsetArea.getName());

        Homestead.callEvent(new PlayerJoinSubsetAreaEvent(subsetArea, target));

        return true;
    }

    /* Removes a player from the subset area. */
    private boolean playersRemove(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (args.length < 5) {
            Messages.send(player, "commands.subsetareas.missing_arguments", "/hs subsetareas conf [subsetarea name] players remove [player]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.players.remove")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subsetareas.invalid_player_name", args[4]);
            return true;
        }

        if (!MemberManager.isMemberOfSubsetArea(subsetArea, target)) {
            Messages.send(player, "commands.subsetareas.player_not_in_subset_area");
            return true;
        }

        MemberManager.removeMemberFromSubsetArea(target, subsetArea);

        Messages.send(player, "commands.subsetareas.player_removed_from_subset_area", target.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.REMOVE_PLAYER_SUBSETAREA,
                target.getName(), subsetArea.getName());

        Homestead.callEvent(new PlayerLeftSubsetAreaEvent(subsetArea, player));

        return true;
    }

    /* Runs the subset area player flags command. */
    private boolean playersFlags(Player player, Land land, SubsetArea subsetArea, String[] args) {
        if (args.length < 6) {
            Messages.send(player, "commands.subsetareas.missing_arguments",
                    "/hs subsetareas conf [subsetarea name] players flags [player] [flag] (state)");
            return true;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.update.flags.members")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subsetareas.invalid_player_name", args[4]);
            return true;
        }

        final Member member = MemberManager.getMemberOfSubsetArea(subsetArea, target);

        if (member == null) {
            Messages.send(player, "commands.subsetareas.player_not_in_subset_area");
            return true;
        }

        final String flagInput = args[5];

        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.subsetareas.invalid_flag");
            return true;
        }

        final Group group = member.getGroup();

        if (group == null) {
            Messages.send(player, "commands.subsetareas.player_not_in_subset_area");
            return true;
        }

        final long flags = group.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagInput);

        final boolean denyState = resolveDenyState(FlagCalculator.isFlagSet(flags, flag),
                args.length > 6 ? args[6] : null);

        group.setPlayerFlags(denyState ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        Messages.send(player, "commands.subsetareas.subset_area_global_flag_updated", flagInput, Formatter.getFlagState(!denyState),
                member.getPlayerName(), subsetArea.getName());

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, member.getPlayerName(), Formatter.getFlagState(!denyState));

        return true;
    }

    /* Resolves the deny state. */
    private boolean resolveDenyState(boolean currentDenyState, String stateInput) {
        if (stateInput == null) {
            return currentDenyState;
        }

        return switch (stateInput.toLowerCase()) {
            case "1", "t", "true", "allow" -> false;
            case "0", "f", "false", "deny" -> true;
            default -> currentDenyState;
        };
    }

    /* Checks whether the selection is inside the land. */
    private boolean isSelectionInsideLand(Land land, Block firstCorner, Block secondCorner) {
        if (!firstCorner.getWorld().getUID().equals(secondCorner.getWorld().getUID())) {
            return false;
        }

        if (land.isArea()) {
            return isBlockInsideLandArea(land, firstCorner) && isBlockInsideLandArea(land, secondCorner);
        }

        for (Chunk chunk : ChunkUtility.getChunksInArea(firstCorner, secondCorner)) {
            if (!ChunkManager.isChunkClaimedByLand(land, chunk)) {
                return false;
            }
        }

        return true;
    }

    /* Checks whether a block column is inside an area of the land. */
    private boolean isBlockInsideLandArea(Land land, Block block) {
        final Area area = AreaManager.findAreaAt(block.getWorld(), block.getX(), block.getZ());

        return area != null && area.getLandId() == land.getUniqueId();
    }

    /* Returns the member names. */
    private List<String> getMemberNames(Player player) {
        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            return new ArrayList<>();
        }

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
