package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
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
 * Control flag configuration menu for a group.
 */
public final class GroupControlFlagsMenu {
    private static final String MENU_KEY = "land_group_control_flags";

    /* Creates the group control flags menu. */
    public GroupControlFlagsMenu(Player player, Land land, Group group) {
        final List<ItemStack> items = new ArrayList<>();
        final long flags = group.getControlFlags();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(ControlFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(flags, ControlFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{group}", group.getName()), 9 * 5)
                .requires(() -> canManage(player, land, group))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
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

        final List<String> menuFlags = Resources.<FlagsFile>get(ResourceType.Flags)
                .getMenuFlags(ControlFlag.getFlags());

        if (context.index() < 0 || context.index() >= menuFlags.size()) return;

        final String flagString = menuFlags.get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, MenusFile.class, "menus.land_group_control_flags.messages.flag_disabled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        final long flags = group.getControlFlags();
        final long flag = ControlFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        group.setControlFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE,
                flagString, group.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, !isSet));
    }
}
