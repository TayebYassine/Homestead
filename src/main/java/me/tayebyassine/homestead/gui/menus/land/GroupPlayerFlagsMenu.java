package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Player flag configuration menu for a group.
 */
public final class GroupPlayerFlagsMenu {
    private static final String MENU_KEY = "land_group_player_flags";
    private static final int BULK_INDEX = 0;

    /* Creates the group player flags menu. */
    public GroupPlayerFlagsMenu(Player player, Land land, Group group) {
        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{group}", group.getName()), 9 * 5)
                .requires(() -> canManage(player, land, group))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(buildItemsList(group))
                .fillEmptySlots()
                .goBack((_player, event) -> new LandGroupMenu(player, land, group))
                .onClick((_player, context) -> handleFlagClick(player, land, group, context))
                .build()
                .open(player);
    }

    /* Checks whether the player can manage the group. */
    private static boolean canManage(Player player, Land land, Group group) {
        return LandManager.findLand(land.getUniqueId()) != null
                && GroupManager.findGroup(group.getUniqueId()) == group
                && (PlayerPermissions.isOperator(player) || land.isOwner(player));
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, Group group, PaginationMenu.ClickContext context) {
        if (!canManage(player, land, group)) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        final int index = context.index();

        if (index == BULK_INDEX) {
            handleBulkToggle(player, land, group, context);
            return;
        }

        handleSingleToggle(player, land, group, context, index);
    }

    /* Handles the bulk toggle action. */
    private void handleBulkToggle(Player player, Land land, Group group, PaginationMenu.ClickContext context) {
        final boolean enableAll = context.event().isLeftClick();
        final boolean disableAll = context.event().isRightClick();
        if (!enableAll && !disableAll) return;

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
            Messages.send(player, MenusFile.class, "menus.land_group_player_flags.messages.no_changes");
            return;
        }

        group.setPlayerFlags(newFlags);
        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().setItems(buildItemsList(group));
        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);
    }

    /* Handles the single toggle action. */
    private void handleSingleToggle(Player player, Land land, Group group,
                                    PaginationMenu.ClickContext context, int index) {
        final List<String> menuFlags = Resources.<FlagsFile>get(ResourceType.Flags)
                .getMenuFlags(PlayerFlag.getFlags());

        final int flagListIndex = index - 1;
        if (flagListIndex < 0 || flagListIndex >= menuFlags.size()) return;

        final String flagString = menuFlags.get(flagListIndex);

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            Messages.send(player, MenusFile.class, "menus.land_group_player_flags.messages.flag_disabled");
            return;
        }

        if (!context.event().isLeftClick()) return;

        final long flags = group.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        group.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagString, group.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().replaceSlot(index, MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, !isSet));
    }

    /* Builds the flag item list. */
    private List<ItemStack> buildItemsList(Group group) {
        final List<ItemStack> items = new ArrayList<>();
        items.add(MenuButtons.getButton(MENU_KEY, "bulk_toggle"));

        final long flags = group.getPlayerFlags();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(flags, PlayerFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, value));
        }

        return items;
    }
}
