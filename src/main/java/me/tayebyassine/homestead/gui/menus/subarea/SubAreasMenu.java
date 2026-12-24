package me.tayebyassine.homestead.gui.menus.subarea;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.region.SelectedRegionMainMenu;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated list of sub-areas within a region.
 */
public final class SubAreasMenu {
    private static final String MENU_KEY = "sub_areas";
    private final List<SubsetArea> subAreas;

    /* Creates the sub areas menu. */
    public SubAreasMenu(Player player, Land region) {
        this.subAreas = SubAreaManager.getSubAreasOfRegion(region.getUniqueId());

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, region))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedRegionMainMenu(player, region))
                .onClick((_player, context) -> handleSubAreaClick(player, region, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, 1, new Placeholder()
                        .add("{max-subareas}", Limits.getRegionLimit(region, Limits.LimitType.SUBAREAS_PER_REGION))), null)
                .build()
                .open(player);
    }

    /* Handles the sub area click action. */
    private void handleSubAreaClick(Player player, Land region, PaginationMenu.ClickContext context) {
        if (context.index() >= subAreas.size()) return;

        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        SubsetArea subArea = subAreas.get(context.index());

        if (context.event().isLeftClick()) {
            new SubAreaMenu(player, region, subArea);
        }
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land region) {
        List<ItemStack> items = new ArrayList<>();

        for (SubsetArea subArea : subAreas) {
            items.add(MenuButtons.getButton(MENU_KEY, 0, new Placeholder()
                    .add("{region}", region.getName())
                    .add("{subarea}", subArea.getName())
                    .add("{subarea-volume}", subArea.getVolume())
                    .add("{subarea-createdat}", Formatter.getDate(subArea.getCreatedAt()))));
        }

        return items;
    }
}
