package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Per-member player flag configuration menu for a subset-area.
 */
public final class SubsetAreaMemberFlags {
    private static final String MENU_KEY = "subset_area_member_flags";
    private static final int BULK_INDEX = 0;

    /* Creates a new SubsetAreaMemberFlags instance. */
    public SubsetAreaMemberFlags(Player player, Land land, SubsetArea subsetArea, Member member) {
        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{playername}", member.getPlayerName()), 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player)
                        && Homestead.MEMBER_CACHE.get(member.getUniqueId()) == member)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(buildItemsList(member))
                .fillEmptySlots()
                .goBack((_player, event) -> new SubsetAreaMembers(player, land, subsetArea))
                .onClick((_player, context) -> handleFlagClick(player, land, subsetArea, member, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, SubsetArea subsetArea, Member member, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfSubsetArea(subsetArea, member)) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.lands.subsetareas.update.flags.members")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (player.getUniqueId().equals(member.getPlayerId())) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final int index = context.index();

        if (index == BULK_INDEX) {
            handleBulkToggle(player, member, context);
            return;
        }

        handleSingleToggle(player, land, subsetArea, member, context, index);
    }

    /* Handles the bulk toggle action. */
    private void handleBulkToggle(Player player, Member member, PaginationMenu.ClickContext context) {
        final boolean enableAll = context.event().isLeftClick();
        final boolean disableAll = context.event().isRightClick();
        if (!enableAll && !disableAll) return;

        final Group group = member.getGroup();

        if (group == null) return;

        long newFlags = group.getPlayerFlags();
        int changed = 0;

        for (String flagString : PlayerFlag.getFlags()) {
            if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) continue;

            final long flag = PlayerFlag.parse(flagString);
            final boolean isSet = FlagCalculator.isFlagSet(newFlags, flag);

            if (enableAll && !isSet) {
                newFlags = FlagCalculator.addFlag(newFlags, flag);
                changed++;
            } else if (disableAll && isSet) {
                newFlags = FlagCalculator.removeFlag(newFlags, flag);
                changed++;
            }
        }

        if (changed == 0) {
            Messages.send(player, "commands.flags.no_changes");
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);
        group.setPlayerFlags(newFlags);

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().setItems(buildItemsList(member));
    }

    /* Handles the single toggle action. */
    private void handleSingleToggle(Player player, Land land, SubsetArea subsetArea, Member member, PaginationMenu.ClickContext context, int index) {
        final List<String> menuFlags = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags());

        final int flagListIndex = index - 1;
        if (flagListIndex < 0 || flagListIndex >= menuFlags.size()) return;

        final String flagString = menuFlags.get(flagListIndex);

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            Messages.send(player, "commands.flags.flag_disabled");
            return;
        }

        if (!context.event().isLeftClick()) return;

        final Group group = member.getGroup();

        if (group == null) return;

        final long flags = group.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        group.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, subsetArea.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().replaceSlot(index, MenuButtons.getFlagButton(MENU_KEY, 1, flagString, !isSet));
    }

    /* Builds the items list. */
    private List<ItemStack> buildItemsList(Member member) {
        final List<ItemStack> items = new ArrayList<>();
        items.add(MenuButtons.getButton(MENU_KEY, 0));

        final Group group = member.getGroup();
        final long flags = group == null ? 0L : group.getPlayerFlags();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(flags, PlayerFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, 1, flagString, value));
        }

        return items;
    }
}
