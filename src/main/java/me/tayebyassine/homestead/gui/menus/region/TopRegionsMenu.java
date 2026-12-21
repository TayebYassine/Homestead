package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.ListUtils;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Paginated top regions leaderboard with sorting and public/private toggle.
 */
public final class TopRegionsMenu {
    private static final String MENU_KEY = "top_regions";

    private final boolean isPublicRegionsOnly;
    private List<Region> regions;

    /* Creates the top regions menu. */
    public TopRegionsMenu(Player player, boolean isPublic) {
        this(player, isPublic, SortMode.BANK);
    }

    /* Creates the top regions menu. */
    public TopRegionsMenu(Player player, boolean isPublic, SortMode sortMode) {
        this.isPublicRegionsOnly = isPublic;

        this.regions = new ArrayList<>(RegionManager.sortRegions(sortMode.sorting));
        this.regions = ListUtils.removeDuplications(regions);

        PaginationMenu.Builder builder = PaginationMenu.builder(MENU_KEY, 9 * 5)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player))
                .fillEmptySlots()
                .goBack((_player, event) -> _player.closeInventory())
                .onClick((_player, context) -> handleRegionClick(player, context, sortMode))
                .actionButton(0, MenuButtons.getButton(MENU_KEY, sortMode.buttonId), handleCycleSort(player, sortMode))
                .actionButton(2, MenuButtons.getButton(MENU_KEY, 6, new Placeholder()
                        .add("{is-public-regions}", Formatter.getToggle(this.isPublicRegionsOnly))), handleTogglePublic(player, sortMode));

        Region selected = TargetRegionSession.getRegion(player);

        if (selected != null) {
            builder.actionButton(1, MenuButtons.getButton(MENU_KEY, 7, new Placeholder()
                            .add("{selected-region}", selected.getName())
                            .add("{selected-region-rank}", RegionManager.getRank(sortMode.sorting, selected.getUniqueId()))),
                    null
            );
        }

        builder.build().open(player);
    }

    /* Handles the region click action. */
    private void handleRegionClick(Player player, PaginationMenu.ClickContext context, SortMode sortMode) {
        if (context.index() >= regions.size()) return;

        Region region = regions.get(context.index());

        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (context.event().isLeftClick()) {
            new RegionInfoMenu(player, region, () -> new TopRegionsMenu(player, this.isPublicRegionsOnly, sortMode));
        }
    }

    /* Handles the cycle sort action. */
    private BiConsumer<Player, InventoryClickEvent> handleCycleSort(Player player, SortMode sortMode) {
        return (_player, event) -> {
            if (event.isLeftClick()) {
                new TopRegionsMenu(player, this.isPublicRegionsOnly, sortMode.next());
            } else if (event.isRightClick()) {
                new TopRegionsMenu(player, this.isPublicRegionsOnly, sortMode.previous());
            }
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        };
    }

    /* Handles the toggle public action. */
    private BiConsumer<Player, InventoryClickEvent> handleTogglePublic(Player player, SortMode sortMode) {
        return (_player, event) -> {
            if (event.isLeftClick()) {
                new TopRegionsMenu(player, !this.isPublicRegionsOnly, sortMode);
            }
        };
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player) {
        List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < regions.size(); i++) {
            Region region = regions.get(i);

            if (this.isPublicRegionsOnly && !region.isPublic()) continue;

            Placeholder placeholder = new Placeholder()
                    .add("{rank}", String.valueOf(i + 1))
                    .add("{region}", region.getName())
                    .add("{region-displayname}", region.getDisplayName())
                    .add("{region-owner}", region.getOwnerName())
                    .add("{region-bank}", Formatter.getBalance(region.getBank()))
                    .add("{region-createdat}", Formatter.getDate(region.getCreatedAt()))
                    .add("{region-rating}", Formatter.getRating(RateManager.getAverageRating(region)))
                    .add("{region-members}", String.valueOf(MemberManager.getMembersOfRegion(region).size()))
                    .add("{region-chunks}", String.valueOf(ChunkManager.getChunksOfRegion(region).size()));

            items.add(MenuButtons.getButton(MENU_KEY, 0, placeholder));
        }

        return items;
    }

    /* Sorting options of the top regions menu. */
    public enum SortMode {
        BANK(1, RegionManager.RegionSorting.BANK),
        CHUNKS(2, RegionManager.RegionSorting.CHUNKS_COUNT),
        MEMBERS(3, RegionManager.RegionSorting.MEMBERS_COUNT),
        OLDEST(4, RegionManager.RegionSorting.CREATION_DATE),
        RATING(5, RegionManager.RegionSorting.RATING);

        final int buttonId;
        final RegionManager.RegionSorting sorting;

        /* Creates a new SortMode instance. */
        SortMode(int buttonId, RegionManager.RegionSorting sorting) {
            this.buttonId = buttonId;
            this.sorting = sorting;
        }

        /* Returns the next option. */
        public SortMode next() {
            SortMode[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }

        /* Returns the previous option. */
        public SortMode previous() {
            SortMode[] values = values();
            return values[(this.ordinal() - 1 + values.length) % values.length];
        }
    }
}