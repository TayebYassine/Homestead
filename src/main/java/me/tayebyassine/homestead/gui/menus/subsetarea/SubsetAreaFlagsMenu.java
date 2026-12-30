package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Subset-area player flag configuration menu.
 */
public final class SubsetAreaFlagsMenu {
    private static final String MENU_KEY = "subset_area_flags";

    /* Creates the subset area flags menu. */
    public SubsetAreaFlagsMenu(Player player, Land land, SubsetArea subsetArea) {
        final List<ItemStack> items = new ArrayList<>();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(subsetArea.getPlayerFlags(), PlayerFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
                .fillEmptySlots()
                .goBack((_player, event) -> new SubsetAreaMenu(player, land, subsetArea))
                .onClick((_player, context) -> handleFlagClick(player, land, subsetArea, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, SubsetArea subsetArea, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.lands.subsetareas.update.flags.global")) {
            Messages.send(player, MenusFile.class, "menus.subset_area_flags.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, MenusFile.class, "menus.subset_area_flags.messages.flag_disabled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        final long flags = subsetArea.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        subsetArea.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, subsetArea.getName(), Formatter.getFlagState(!isSet));

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, !isSet));
    }
}
