package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.ListUtility;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Paginated top lands leaderboard with sorting and public/private toggle.
 */
public final class TopLandsMenu {
    private static final String MENU_KEY = "top_lands";

    private final boolean isPublicLandsOnly;
    private List<Land> lands;

    /* Creates the top lands menu. */
    public TopLandsMenu(Player player, boolean isPublic) {
        this(player, isPublic, SortMode.BANK);
    }

    /* Creates the top lands menu. */
    public TopLandsMenu(Player player, boolean isPublic, SortMode sortMode) {
        this.isPublicLandsOnly = isPublic;

        this.lands = new ArrayList<>(LandManager.sortLands(sortMode.sorting));
        this.lands = ListUtility.removeDuplications(lands);

        final PaginationMenu.Builder builder = PaginationMenu.builder(MENU_KEY, 9 * 5)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player))
                .fillEmptySlots()
                .goBack((_player, event) -> _player.closeInventory())
                .onClick((_player, context) -> handleLandClick(player, context, sortMode))
                .actionButton(0, MenuButtons.getButton(MENU_KEY, sortMode.buttonKey), handleCycleSort(player, sortMode))
                .actionButton(2, MenuButtons.getButton(MENU_KEY, "public_toggle", new Placeholder()
                        .add("{is-public-lands}", Formatter.getToggle(this.isPublicLandsOnly))), handleTogglePublic(player, sortMode));

        final Land selected = SelectedLandSession.get(player);

        if (selected != null) {
            builder.actionButton(1, MenuButtons.getButton(MENU_KEY, "your_rank", new Placeholder()
                            .add("{selected-land}", selected.getName())
                            .add("{selected-land-rank}", LandManager.getRank(sortMode.sorting, selected.getUniqueId()))),
                    null
            );
        }

        builder.build().open(player);
    }

    /* Handles the land click action. */
    private void handleLandClick(Player player, PaginationMenu.ClickContext context, SortMode sortMode) {
        if (context.index() >= lands.size()) return;

        final Land land = lands.get(context.index());

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (context.event().isLeftClick()) {
            new LandInfoMenu(player, land, () -> new TopLandsMenu(player, this.isPublicLandsOnly, sortMode));
        }
    }

    /* Handles the cycle sort action. */
    private BiConsumer<Player, InventoryClickEvent> handleCycleSort(Player player, SortMode sortMode) {
        return (_player, event) -> {
            if (event.isLeftClick()) {
                new TopLandsMenu(player, this.isPublicLandsOnly, sortMode.next());
            } else if (event.isRightClick()) {
                new TopLandsMenu(player, this.isPublicLandsOnly, sortMode.previous());
            }
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        };
    }

    /* Handles the toggle public action. */
    private BiConsumer<Player, InventoryClickEvent> handleTogglePublic(Player player, SortMode sortMode) {
        return (_player, event) -> {
            if (event.isLeftClick()) {
                new TopLandsMenu(player, !this.isPublicLandsOnly, sortMode);
            }
        };
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player) {
        final List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < lands.size(); i++) {
            final Land land = lands.get(i);

            if (this.isPublicLandsOnly && !land.isPublic()) continue;

            final Placeholder placeholder = new Placeholder()
                    .add("{rank}", String.valueOf(i + 1))
                    .add("{land}", land.getName())
                    .add("{land-displayname}", land.getDisplayName())
                    .add("{land-owner}", land.getOwnerName())
                    .add("{land-bank}", Formatter.getBalance(land.getBank()))
                    .add("{land-createdat}", Formatter.getDate(land.getCreatedAt()))
                    .add("{land-rating}", Formatter.getRating(RateManager.getAverageRating(land)))
                    .add("{land-members}", String.valueOf(MemberManager.getMembersOfLand(land).size()))
                    .add("{land-chunks}", String.valueOf(ChunkManager.getChunksOfLand(land).size()));

            items.add(MenuButtons.getButton(MENU_KEY, "land", placeholder));
        }

        return items;
    }

    /* Sorting options of the top lands menu. */
    public enum SortMode {
        BANK("filter_bank", LandManager.LandSorting.BANK),
        CHUNKS("filter_chunks", LandManager.LandSorting.CHUNKS_COUNT),
        MEMBERS("filter_members", LandManager.LandSorting.MEMBERS_COUNT),
        OLDEST("filter_oldest", LandManager.LandSorting.CREATION_DATE),
        RATING("filter_rating", LandManager.LandSorting.RATING);

        final String buttonKey;
        final LandManager.LandSorting sorting;

        /* Creates a new SortMode instance. */
        SortMode(String buttonKey, LandManager.LandSorting sorting) {
            this.buttonKey = buttonKey;
            this.sorting = sorting;
        }

        /* Returns the next option. */
        public SortMode next() {
            final SortMode[] values = values();
            return values[(this.ordinal() + 1) % values.length];
        }

        /* Returns the previous option. */
        public SortMode previous() {
            final SortMode[] values = values();
            return values[(this.ordinal() - 1 + values.length) % values.length];
        }
    }
}