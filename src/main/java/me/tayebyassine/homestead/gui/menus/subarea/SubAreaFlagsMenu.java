package me.tayebyassine.homestead.gui.menus.subarea;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Sub-area player flag configuration menu.
 */
public final class SubAreaFlagsMenu {
    private static final String MENU_KEY = "sub_area_flags";

    /* Creates the sub area flags menu. */
    public SubAreaFlagsMenu(Player player, Land region, SubsetArea subArea) {
        List<ItemStack> items = new ArrayList<>();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            boolean value = FlagCalculator.isFlagSet(subArea.getPlayerFlags(), PlayerFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, 0, flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
                .fillEmptySlots()
                .goBack((_player, event) -> new SubAreaMenu(player, region, subArea))
                .onClick((_player, context) -> handleFlagClick(player, region, subArea, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land region, SubsetArea subArea, PaginationMenu.ClickContext context) {
        if (RegionManager.findRegion(region.getUniqueId()) == null || SubAreaManager.findSubArea(subArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.regions.subareas.update.flags.global")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.MANAGE_SUBAREAS, true)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, "commands.flags.9");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        long flags = subArea.getPlayerFlags();
        long flag = PlayerFlag.parse(flagString);
        boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        subArea.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, subArea.getName(), Formatter.getFlagState(!isSet));

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, 0, flagString, !isSet));
    }
}
