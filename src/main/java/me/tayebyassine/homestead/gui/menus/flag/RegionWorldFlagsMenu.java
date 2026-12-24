package me.tayebyassine.homestead.gui.menus.flag;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.region.SelectedRegionMainMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * World flag configuration menu for a region.
 */
public final class RegionWorldFlagsMenu {
    private static final String MENU_KEY = "region_world_flags";

    /* Creates the region world flags menu. */
    public RegionWorldFlagsMenu(Player player, Land region) {
        List<ItemStack> items = new ArrayList<>();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(WorldFlag.getFlags())) {
            boolean value = FlagCalculator.isFlagSet(region.getWorldFlags(), WorldFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, 0, flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedRegionMainMenu(player, region))
                .onClick((_player, context) -> handleFlagClick(player, region, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land region, PaginationMenu.ClickContext context) {
        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.regions.update.flags.world")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_WORLD_FLAGS, true)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(WorldFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, "commands.flags.9");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        long flags = region.getWorldFlags();
        long flag = WorldFlag.parse(flagString);

        OfflinePlayer offlineOwner = region.getOwner();
        Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner != null && Cooldown.hasCooldown(owner, Cooldown.Type.WAR_FLAG_DISABLED) && flag == WorldFlag.WARS.getBitmask()) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        region.setWorldFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, region.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, 0, flagString, !isSet));
    }
}
