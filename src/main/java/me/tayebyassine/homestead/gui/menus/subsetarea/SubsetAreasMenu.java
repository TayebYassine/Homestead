package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Paginated list of subset-areas within a land.
 */
public final class SubsetAreasMenu {
    private static final String MENU_KEY = "subset_areas";
    private final List<SubsetArea> subsetAreas;

    /* Creates the subset areas menu. */
    public SubsetAreasMenu(Player player, Land land) {
        this.subsetAreas = SubsetAreaManager.getSubsetAreasOfLand(land.getUniqueId());

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleSubsetAreaClick(player, land, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "information", new Placeholder()
                        .add("{max-subsetareas}", Limits.getLandLimit(land, Limits.LimitType.SUBSETAREAS_PER_LAND))), null)
                .build()
                .open(player);
    }

    /* Handles the subset area click action. */
    private void handleSubsetAreaClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= subsetAreas.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final SubsetArea subsetArea = subsetAreas.get(context.index());

        if (context.event().isLeftClick()) {
            new SubsetAreaMenu(player, land, subsetArea);
        }
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (SubsetArea subsetArea : subsetAreas) {
            items.add(MenuButtons.getButton(MENU_KEY, "subsetarea", new Placeholder()
                    .add("{land}", land.getName())
                    .add("{subsetarea}", subsetArea.getName())
                    .add("{subsetarea-volume}", subsetArea.getVolume())
                    .add("{subsetarea-createdat}", Formatter.getDate(subsetArea.getCreatedAt()))));
        }

        return items;
    }
}
