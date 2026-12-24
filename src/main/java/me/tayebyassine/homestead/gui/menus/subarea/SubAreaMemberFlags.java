package me.tayebyassine.homestead.gui.menus.subarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-member player flag configuration menu for a sub-area.
 */
public final class SubAreaMemberFlags {
    private static final String MENU_KEY = "sub_area_member_flags";
    private static final int BULK_INDEX = 0;

    /* Creates a new SubAreaMemberFlags instance. */
    public SubAreaMemberFlags(Player player, Land region, SubsetArea subArea, LandMember member) {
        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{playername}", member.getPlayerName()), 9 * 5)
                .requires(() -> PlayerUtility.belongsToRegion(region, player)
                        && Homestead.LAND_MEMBER_CACHE.get(member.getUniqueId()) == member)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(buildItemsList(member))
                .fillEmptySlots()
                .goBack((_player, event) -> new SubAreaMembers(player, region, subArea))
                .onClick((_player, context) -> handleFlagClick(player, region, subArea, member, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land region, SubsetArea subArea, LandMember member, PaginationMenu.ClickContext context) {
        if (RegionManager.findRegion(region.getUniqueId()) == null || SubAreaManager.findSubArea(subArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfSubArea(subArea, member)) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.regions.subareas.update.flags.members")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.MANAGE_SUBAREAS, true)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (player.getUniqueId().equals(member.getPlayerId())) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        int index = context.index();

        if (index == BULK_INDEX) {
            handleBulkToggle(player, member, context);
            return;
        }

        handleSingleToggle(player, region, subArea, member, context, index);
    }

    /* Handles the bulk toggle action. */
    private void handleBulkToggle(Player player, LandMember member, PaginationMenu.ClickContext context) {
        boolean enableAll = context.event().isLeftClick();
        boolean disableAll = context.event().isRightClick();
        if (!enableAll && !disableAll) return;

        long newFlags = member.getPlayerFlags();
        int changed = 0;

        for (String flagString : PlayerFlag.getFlags()) {
            if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) continue;

            long flag = PlayerFlag.parse(flagString);
            boolean isSet = FlagCalculator.isFlagSet(newFlags, flag);

            if (enableAll && !isSet) {
                newFlags = FlagCalculator.addFlag(newFlags, flag);
                changed++;
            } else if (disableAll && isSet) {
                newFlags = FlagCalculator.removeFlag(newFlags, flag);
                changed++;
            }
        }

        if (changed == 0) {
            Messages.send(player, "commands.flags.13");
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);
        member.setPlayerFlags(newFlags);

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().setItems(buildItemsList(member));
    }

    /* Handles the single toggle action. */
    private void handleSingleToggle(Player player, Land region, SubsetArea subArea, LandMember member, PaginationMenu.ClickContext context, int index) {
        List<String> menuFlags = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags());

        int flagListIndex = index - 1;
        if (flagListIndex < 0 || flagListIndex >= menuFlags.size()) return;

        String flagString = menuFlags.get(flagListIndex);

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            Messages.send(player, "commands.flags.9");
            return;
        }

        if (!context.event().isLeftClick()) return;

        long flags = member.getPlayerFlags();
        long flag = PlayerFlag.parse(flagString);
        boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        member.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, subArea.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        context.instance().replaceSlot(index, MenuButtons.getFlagButton(MENU_KEY, 1, flagString, !isSet));
    }

    /* Builds the items list. */
    private List<ItemStack> buildItemsList(LandMember member) {
        List<ItemStack> items = new ArrayList<>();
        items.add(MenuButtons.getButton(MENU_KEY, 0));

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            boolean value = FlagCalculator.isFlagSet(member.getPlayerFlags(), PlayerFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, 1, flagString, value));
        }

        return items;
    }
}
