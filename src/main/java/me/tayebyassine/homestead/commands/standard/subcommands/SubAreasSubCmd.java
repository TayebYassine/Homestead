package me.tayebyassine.homestead.commands.standard.subcommands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerJoinSubAreaEvent;
import me.tayebyassine.homestead.api.events.player.PlayerLeftSubAreaEvent;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.menus.subarea.SubAreasMenu;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.StringUtils;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.subareas.SubAreaUtility;
import org.bukkit.Chunk;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Sub-command ({@code /hs subareas}) that manages the sub-areas of the current region: create,
 * configure, and manage their players and flags.
 */
public final class SubAreasSubCmd extends SubCommandBuilder {

    /* Creates the sub areas subcommand. */
    public SubAreasSubCmd() {
        super("subset_areas");
        setRegionPermission();
        setUsage("/hs subareas [create|conf] [args]");
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            Messages.send(player, "commands.subareas.0");
            return true;
        }

        if (args.length == 0) {
            new SubAreasMenu(player, region);
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.MANAGE_SUBAREAS, true)) {
            return true;
        }

        return switch (args[0]) {
            case "create" -> executeCreate(player, region, args);
            case "tool" -> executeTool(player);
            case "conf" -> executeConfig(player, region, args);
            default -> {
                Messages.send(player, "commands.subareas.1", getUsage());
                yield true;
            }
        };
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return new ArrayList<>();
        }

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(List.of("create", "conf", "tool"));
        } else if (args.length == 2 && args[0].equals("conf")) {
            Land region = TargetRegionSession.getLand(player);

            if (region != null) {
                suggestions.addAll(SubAreaManager.getSubAreasOfRegion(region.getUniqueId()).stream()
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

    /* Runs the sub area create command. */
    private boolean executeCreate(Player player, Land region, String[] args) {
        if (args.length < 2) {
            Messages.send(player, "commands.subareas.1", "/hs subareas create [name]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.regions.subareas.create")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        Selection session = SelectionToolListener.getPlayerSession(player);

        if (session == null) {
            Messages.send(player, "commands.subareas.2");
            return true;
        }

        Block firstCorner = session.getFirstPosition();
        Block secondCorner = session.getSecondPosition();

        for (Chunk chunk : ChunkUtility.getChunksInArea(firstCorner, secondCorner)) {
            if (!ChunkManager.isChunkClaimedByRegion(region, chunk)) {
                Messages.send(player, "commands.subareas.3");
                return true;
            }
        }

        if (SubAreaUtility.isIntersectingOtherSubArea(region.getUniqueId(), new SeBlock(firstCorner),
                new SeBlock(secondCorner))) {
            Messages.send(player, "commands.subareas.4");
            return true;
        }

        String name = args[1];

        if (!StringUtils.isValidSubAreaName(name)) {
            Messages.send(player, "commands.subareas.5");
            return true;
        }

        if (SubAreaManager.isNameUsed(region.getUniqueId(), name)) {
            Messages.send(player, "commands.subareas.6");
            return true;
        }

        if (Limits.hasReachedLimit(null, region, Limits.LimitType.SUBAREAS_PER_REGION)) {
            Messages.send(player, "commands.subareas.7");
            return true;
        }

        int volume = SubAreaUtility.getVolume(firstCorner, secondCorner);
        int maxVolume = Limits.getRegionLimit(region, Limits.LimitType.MAX_SUBAREA_VOLUME);

        if (volume > maxVolume) {
            Messages.send(player, "commands.subareas.8", volume, maxVolume);
            return true;
        }

        SubAreaManager.createSubArea(region, name, firstCorner.getWorld(), firstCorner, secondCorner);

        SelectionToolListener.cancelPlayerSession(player);

        Messages.send(player, "commands.subareas.9", region.getName(), volume);

        LogManager.addLog(region, player, LogManager.PredefinedLog.CREATE_SUBAREA);

        return true;
    }

    /* Runs the sub area tool command. */
    private boolean executeTool(Player player) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.SELECTION_TOOL)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        Map<Integer, ItemStack> leftover = player.getInventory().addItem(SelectionToolListener.getSelectionToolItem());

        for (ItemStack item : leftover.values()) {
            player.getWorld().dropItem(player.getLocation(), item);
        }

        Messages.send(player, "commands.subareas.26");

        Cooldown.startCooldown(player, Cooldown.Type.SELECTION_TOOL);

        return true;
    }

    /* Runs the sub area config command. */
    private boolean executeConfig(Player player, Land region, String[] args) {
        if (args.length < 3) {
            Messages.send(player, "commands.subareas.1", "/hs subareas conf [subarea name] [action] (params)");
            return true;
        }

        String subAreaName = args[1];

        SubsetArea subArea = SubAreaManager.findSubArea(region.getUniqueId(), subAreaName);

        if (subArea == null) {
            Messages.send(player, "commands.subareas.10");
            return true;
        }

        return switch (args[2]) {
            case "delete" -> configDelete(player, region, subArea);
            case "rename" -> configRename(player, region, subArea, args);
            case "resize" -> configResize(player, region, subArea);
            case "flags" -> configFlags(player, region, subArea, args);
            case "players" -> configPlayers(player, region, subArea, args);
            default -> {
                Messages.send(player, "commands.subareas.1",
                        "/hs subareas conf [subarea name] [delete|rename|resize|flags|players] (params)");
                yield true;
            }
        };
    }

    /* Runs the sub area delete command. */
    private boolean configDelete(Player player, Land region, SubsetArea subArea) {
        if (!player.hasPermission("homestead.actions.regions.subareas.delete")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        SubAreaManager.deleteSubArea(subArea.getUniqueId());

        Messages.send(player, "commands.subareas.11", subArea.getName());

        LogManager.addLog(region, player, LogManager.PredefinedLog.DELETE_SUBAREA);

        return true;
    }

    /* Runs the sub area rename command. */
    private boolean configRename(Player player, Land region, SubsetArea subArea, String[] args) {
        if (!player.hasPermission("homestead.actions.regions.subareas.update.name")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.subareas.1", "/hs subareas conf [subarea name] rename [new name]");
            return true;
        }

        String newName = args[3];

        if (!StringUtils.isValidSubAreaName(newName)) {
            Messages.send(player, "commands.subareas.5");
            return true;
        }

        if (subArea.getName().equalsIgnoreCase(newName)) {
            Messages.send(player, "commands.subareas.12");
            return true;
        }

        if (SubAreaManager.isNameUsed(region.getUniqueId(), newName)) {
            Messages.send(player, "commands.subareas.6");
            return true;
        }

        if (ColorTranslator.containsMiniMessageTag(newName)) {
            Messages.send(player, "commands.subareas.13");
            return true;
        }

        final String oldName = subArea.getName();

        subArea.setName(newName);

        Messages.send(player, "commands.subareas.14", oldName, newName);

        return true;
    }

    /* Runs the sub area resize command. */
    private boolean configResize(Player player, Land region, SubsetArea subArea) {
        if (!player.hasPermission("homestead.actions.regions.subareas.resize")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        Selection session = SelectionToolListener.getPlayerSession(player);

        if (session == null) {
            Messages.send(player, "commands.subareas.2");
            return true;
        }

        Block firstCorner = session.getFirstPosition();
        Block secondCorner = session.getSecondPosition();

        for (Chunk chunk : ChunkUtility.getChunksInArea(firstCorner, secondCorner)) {
            if (!(ChunkManager.isChunkClaimedByRegion(region, chunk)
                    && firstCorner.getWorld().getUID().equals(subArea.getWorldId()))) {
                Messages.send(player, "commands.subareas.3");
                return true;
            }
        }

        SubsetArea intersectedSubArea = SubAreaUtility.getIntersectedSubArea(region.getUniqueId(),
                new SeBlock(firstCorner), new SeBlock(secondCorner));

        if (intersectedSubArea != null && intersectedSubArea.getUniqueId() != subArea.getUniqueId()) {
            Messages.send(player, "commands.subareas.4");
            return true;
        }

        subArea.setPoint1(firstCorner);
        subArea.setPoint2(secondCorner);

        Messages.send(player, "commands.subareas.15");

        return true;
    }

    /* Runs the sub area flags command. */
    private boolean configFlags(Player player, Land region, SubsetArea subArea, String[] args) {
        if (!player.hasPermission("homestead.actions.regions.subareas.update.flags.global")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        if (args.length < 4) {
            Messages.send(player, "commands.subareas.1", "/hs subareas conf [subarea name] flags [flag] (state)");
            return true;
        }

        String flagInput = args[3];

        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.subareas.16");
            return true;
        }

        long flags = subArea.getPlayerFlags();
        long flag = PlayerFlag.parse(flagInput);

        boolean denyState = resolveDenyState(FlagCalculator.isFlagSet(flags, flag),
                args.length > 4 ? args[4] : null);

        subArea.setPlayerFlags(denyState ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        Messages.send(player, "commands.subareas.17", flagInput, Formatter.getFlagState(!denyState), subArea.getName());

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagInput, subArea.getName(), Formatter.getFlagState(!denyState));

        return true;
    }

    /* Runs the sub area players command. */
    private boolean configPlayers(Player player, Land region, SubsetArea subArea, String[] args) {
        if (args.length < 4) {
            Messages.send(player, "commands.subareas.1",
                    "/hs subareas conf [subarea name] players [add|remove|flags] ...");
            return true;
        }

        return switch (args[3].toLowerCase()) {
            case "add" -> playersAdd(player, region, subArea, args);
            case "remove" -> playersRemove(player, region, subArea, args);
            case "flags" -> playersFlags(player, region, subArea, args);
            default -> {
                Messages.send(player, "commands.subareas.1",
                        "/hs subareas conf [subarea name] players [add|remove|flags] ...");
                yield true;
            }
        };
    }

    /* Adds a player to the sub area. */
    private boolean playersAdd(Player player, Land region, SubsetArea subArea, String[] args) {
        if (args.length < 5) {
            Messages.send(player, "commands.subareas.1", "/hs subareas conf [subarea name] players add [player]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.regions.subareas.players.add")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subareas.19", args[4]);
            return true;
        }

        if (region.isOwner(target)) {
            Messages.send(player, "commands.subareas.20");
            return true;
        }

        if (!MemberManager.isMemberOfRegion(region, target)) {
            Messages.send(player, "commands.subareas.21");
            return true;
        }

        if (MemberManager.isMemberOfSubArea(subArea, target)) {
            Messages.send(player, "commands.subareas.22");
            return true;
        }

        MemberManager.addMemberToSubArea(target, subArea);

        Messages.send(player, "commands.subareas.23", target.getName());

        LogManager.addLog(region, player, LogManager.PredefinedLog.ADD_PLAYER_SUBAREA,
                target.getName(), subArea.getName());

        Homestead.callEvent(new PlayerJoinSubAreaEvent(subArea, target));

        return true;
    }

    /* Removes a player from the sub area. */
    private boolean playersRemove(Player player, Land region, SubsetArea subArea, String[] args) {
        if (args.length < 5) {
            Messages.send(player, "commands.subareas.1", "/hs subareas conf [subarea name] players remove [player]");
            return true;
        }

        if (!player.hasPermission("homestead.actions.regions.subareas.players.remove")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subareas.19", args[4]);
            return true;
        }

        if (!MemberManager.isMemberOfSubArea(subArea, target)) {
            Messages.send(player, "commands.subareas.24");
            return true;
        }

        MemberManager.removeMemberFromSubArea(target, subArea);

        Messages.send(player, "commands.subareas.25", target.getName());

        LogManager.addLog(region, player, LogManager.PredefinedLog.REMOVE_PLAYER_SUBAREA,
                target.getName(), subArea.getName());

        Homestead.callEvent(new PlayerLeftSubAreaEvent(subArea, player));

        return true;
    }

    /* Runs the sub area player flags command. */
    private boolean playersFlags(Player player, Land region, SubsetArea subArea, String[] args) {
        if (args.length < 6) {
            Messages.send(player, "commands.subareas.1",
                    "/hs subareas conf [subarea name] players flags [player] [flag] (state)");
            return true;
        }

        if (!player.hasPermission("homestead.actions.regions.subareas.update.flags.members")) {
            Messages.send(player, "common.no_permission");
            return true;
        }

        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(args[4]);

        if (target == null) {
            Messages.send(player, "commands.subareas.19", args[4]);
            return true;
        }

        LandMember member = MemberManager.getMemberOfSubArea(subArea, target);

        if (member == null) {
            Messages.send(player, "commands.subareas.24");
            return true;
        }

        String flagInput = args[5];

        if (!PlayerFlag.getFlags().contains(flagInput)) {
            Messages.send(player, "commands.subareas.16");
            return true;
        }

        long flags = member.getPlayerFlags();
        long flag = PlayerFlag.parse(flagInput);

        boolean denyState = resolveDenyState(FlagCalculator.isFlagSet(flags, flag),
                args.length > 6 ? args[6] : null);

        member.setPlayerFlags(denyState ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        Messages.send(player, "commands.subareas.18", flagInput, Formatter.getFlagState(!denyState),
                member.getPlayerName(), subArea.getName());

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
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

    /* Returns the member names. */
    private List<String> getMemberNames(Player player) {
        Land region = TargetRegionSession.getLand(player);

        if (region == null) {
            return new ArrayList<>();
        }

        List<String> names = new ArrayList<>();

        for (LandMember member : MemberManager.getMembersOfRegion(region)) {
            OfflinePlayer bukkitMember = member.getPlayer();

            if (bukkitMember != null) {
                names.add(bukkitMember.getName());
            }
        }

        return names;
    }
}






