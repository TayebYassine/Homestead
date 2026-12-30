package me.tayebyassine.homestead.gui.menus.member;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.InviteManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Player management hub for a land.
 */
public final class PlayersManagementMenu {
    private static final String MENU_KEY = "land_players_management";

    /* Creates the players management menu. */
    public PlayersManagementMenu(Player player, Land land) {
        final Placeholder placeholder = new Placeholder()
                .add("{land-members}", MemberManager.getMembersOfLand(land).size())
                .add("{land-members-max}", Limits.getLandLimit(land, Limits.LimitType.MEMBERS_PER_LAND))
                .add("{land-banned-players}", BanManager.getBansOfLand(land).size())
                .add("{land-invited-players}", InviteManager.getInvitesOfLand(land).size());

        Menu.builder(MENU_KEY, 9 * 3)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(11, MenuButtons.getButton(MENU_KEY, "trusted_players", placeholder), handleMembers(player, land))
                .button(13, MenuButtons.getButton(MENU_KEY, "banned_players", placeholder), handleBanned(player, land))
                .button(15, MenuButtons.getButton(MENU_KEY, "invited_players", placeholder), handleInvited(player, land))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the members action. */
    private static BiConsumer<Player, InventoryClickEvent> handleMembers(Player player, Land land) {
        return (_player, event) -> {
            if (checkLand(player, land) && event.isLeftClick()) {
                new TrustedPlayersMenu(player, land);
            }
        };
    }

    /* Handles the banned action. */
    private static BiConsumer<Player, InventoryClickEvent> handleBanned(Player player, Land land) {
        return (_player, event) -> {
            if (checkLand(player, land) && event.isLeftClick()) {
                new BannedPlayersMenu(player, land);
            }
        };
    }

    /* Handles the invited action. */
    private static BiConsumer<Player, InventoryClickEvent> handleInvited(Player player, Land land) {
        return (_player, event) -> {
            if (checkLand(player, land) && event.isLeftClick()) {
                new InvitedPlayersMenu(player, land);
            }
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land) {
        return (_player, event) -> {
            if (checkLand(player, land) && event.isLeftClick()) {
                new SelectedLandMainMenu(player, land);
            }
        };
    }

    /* Checks the land. */
    private static boolean checkLand(Player player, Land land) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return false;
        }
        return true;
    }
}
