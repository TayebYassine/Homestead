package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.ListUtility;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated list of lands with welcome signs.
 */
public final class LandsWithWelcomeSignsMenu {
    private static final String MENU_KEY = "lands_with_welcome_signs";

    private final List<Land> lands;

    /* Creates the lands with welcome signs menu. */
    public LandsWithWelcomeSignsMenu(Player player) {
        this.lands = ListUtility.removeDuplications(
                new ArrayList<>(LandManager.getLandsWithWelcomeSigns()));

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player))
                .fillEmptySlots()
                .goBack((_player, event) -> _player.closeInventory())
                .onClick((_player, context) -> handleTeleport(player, context))
                .build()
                .open(player);
    }

    /* Handles the teleport action. */
    private void handleTeleport(Player player, PaginationMenu.ClickContext context) {
        if (context.index() >= lands.size()) return;

        final Land land = lands.get(context.index());

        if (!context.event().isLeftClick()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.teleport")) {
            Messages.send(player, MenusFile.class, "menus.lands_with_welcome_signs.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final SeLocation location = land.getWelcomeSign();
        if (location == null) return;
        final Location bukkitLocation = location.toBukkit();
        if (bukkitLocation == null) return;

        player.closeInventory();
        new DelayedTeleport(player, bukkitLocation);
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player) {
        final List<ItemStack> items = new ArrayList<>();

        for (Land land : lands) {
            items.add(MenuButtons.getButton(MENU_KEY, "land", new Placeholder()
                    .add("{land}", land.getName())
                    .add("{land-displayname}", land.getDisplayName())
                    .add("{land-owner}", land.getOwnerName())
                    .add("{land-bank}", Formatter.getBalance(land.getBank()))
                    .add("{land-createdat}", Formatter.getDate(land.getCreatedAt()))
                    .add("{land-rating}", Formatter.getRating(RateManager.getAverageRating(land)))));
        }

        return items;
    }
}
