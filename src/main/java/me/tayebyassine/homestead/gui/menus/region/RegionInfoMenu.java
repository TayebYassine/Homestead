package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.RegionManager.RegionSorting;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Read-only region information display.
 */
public final class RegionInfoMenu {
    private static final String MENU_KEY = "region_info";

    /* Creates the region info menu. */
    public RegionInfoMenu(Player player, Land region, Runnable backButton) {
        Placeholder placeholder = new Placeholder()
                .add("{region}", region.getName())
                .add("{region-createdat}", Formatter.getDate(region.getCreatedAt()))
                .add("{region-members}", Formatter.getMembersOfRegion(region))
                .add("{region-bank}", Formatter.getBalance(region.getBank()))
                .add("{region-rating}", Formatter.getRating(RateManager.getAverageRating(region)))
                .add("{region-owner}", region.getOwnerName())
                .add("{region-global-rank}", RegionManager.getGlobalRank(region.getUniqueId()))
                .add("{region-rank-bank}", RegionManager.getRank(RegionSorting.BANK, region.getUniqueId()))
                .add("{region-rank-chunks}", RegionManager.getRank(RegionSorting.CHUNKS_COUNT, region.getUniqueId()))
                .add("{region-rank-members}", RegionManager.getRank(RegionSorting.MEMBERS_COUNT, region.getUniqueId()))
                .add("{region-rank-rating}", RegionManager.getRank(RegionSorting.RATING, region.getUniqueId()));

        Menu.builder(MENU_KEY, new Placeholder().add("{region}", region.getName()), 9 * 3)
                .item(11, MenuButtons.getButton(MENU_KEY, 0, placeholder))
                .item(13, MenuButtons.getButton(MENU_KEY, 1, placeholder))
                .button(15, MenuButtons.getButton(MENU_KEY, 2, placeholder), handleRating(player, region, backButton))
                .button(18, MenuButtons.getBackButton(), handleBack(player, region, backButton))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rating click. */
    private static BiConsumer<Player, InventoryClickEvent> handleRating(Player player, Land region, Runnable backButton) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;

            new RegionRating(player, region, () -> new RegionInfoMenu(player, region, backButton));
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land region, Runnable backButton) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            backButton.run();
        };
    }
}
