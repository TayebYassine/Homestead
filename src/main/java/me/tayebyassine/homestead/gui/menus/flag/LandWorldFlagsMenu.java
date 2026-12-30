package me.tayebyassine.homestead.gui.menus.flag;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * World flag configuration menu for a land.
 */
public final class LandWorldFlagsMenu {
    private static final String MENU_KEY = "land_world_flags";

    /* Creates the land world flags menu. */
    public LandWorldFlagsMenu(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(WorldFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(land.getWorldFlags(), WorldFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleFlagClick(player, land, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.lands.update.flags.world")) {
            Messages.send(player, MenusFile.class, "menus.land_world_flags.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_WORLD_FLAGS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(WorldFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, MenusFile.class, "menus.land_world_flags.messages.flag_disabled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        final long flags = land.getWorldFlags();
        final long flag = WorldFlag.parse(flagString);

        final OfflinePlayer offlineOwner = land.getOwner();
        final Player owner = offlineOwner != null && offlineOwner.isOnline() ? (Player) offlineOwner : null;

        if (owner != null && Cooldown.hasCooldown(owner, Cooldown.Type.WAR_FLAG_DISABLED) && flag == WorldFlag.WARS.getBitmask()) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        land.setWorldFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_FLAG_STATE, flagString, land.getName(), Formatter.getFlagState(!isSet));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, !isSet));
    }
}
