package me.tayebyassine.homestead.gui.menus.flag;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Global player flag configuration menu for a land.
 */
public final class GlobalPlayerFlagsMenu {
    private static final String MENU_KEY = "land_global_player_flags";

    /* Creates the global player flags menu. */
    public GlobalPlayerFlagsMenu(Player player, Land land) {
        final List<ItemStack> flagItems = new ArrayList<>();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(land.getPlayerFlags(), PlayerFlag.parse(flagString));
            flagItems.add(MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, value));
        }

        final PaginationMenu gui = PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(flagItems)
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleFlagClick(player, land, context))
                .build();

        gui.open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (!context.event().isLeftClick()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.lands.update.flags.global")) {
            Messages.send(player, MenusFile.class, "menus.land_global_player_flags.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_GLOBAL_FLAGS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(PlayerFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, MenusFile.class, "menus.land_global_player_flags.messages.flag_disabled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final long flags = land.getPlayerFlags();
        final long flag = PlayerFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        land.setPlayerFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, "flag", flagString, !isSet));
    }
}
