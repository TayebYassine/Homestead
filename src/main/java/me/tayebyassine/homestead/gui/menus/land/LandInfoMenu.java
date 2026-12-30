package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LandManager.LandSorting;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Read-only land information display.
 */
public final class LandInfoMenu {
    private static final String MENU_KEY = "land_info";

    /* Creates the land info menu. */
    public LandInfoMenu(Player player, Land land, Runnable backButton) {
        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{land-createdat}", Formatter.getDate(land.getCreatedAt()))
                .add("{land-members}", Formatter.getMembersOfLand(land))
                .add("{land-bank}", Formatter.getBalance(land.getBank()))
                .add("{land-rating}", Formatter.getRating(RateManager.getAverageRating(land)))
                .add("{land-owner}", land.getOwnerName())
                .add("{land-global-rank}", LandManager.getGlobalRank(land.getUniqueId()))
                .add("{land-rank-bank}", LandManager.getRank(LandSorting.BANK, land.getUniqueId()))
                .add("{land-rank-chunks}", LandManager.getRank(LandSorting.CHUNKS_COUNT, land.getUniqueId()))
                .add("{land-rank-members}", LandManager.getRank(LandSorting.MEMBERS_COUNT, land.getUniqueId()))
                .add("{land-rank-rating}", LandManager.getRank(LandSorting.RATING, land.getUniqueId()));

        Menu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 3)
                .item(11, MenuButtons.getButton(MENU_KEY, "land_info", placeholder))
                .item(13, MenuButtons.getButton(MENU_KEY, "members", placeholder))
                .button(15, MenuButtons.getButton(MENU_KEY, "rating", placeholder), handleRating(player, land, backButton))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, backButton))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rating click. */
    private static BiConsumer<Player, InventoryClickEvent> handleRating(Player player, Land land, Runnable backButton) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;

            new LandRating(player, land, () -> new LandInfoMenu(player, land, backButton));
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land, Runnable backButton) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            backButton.run();
        };
    }
}
