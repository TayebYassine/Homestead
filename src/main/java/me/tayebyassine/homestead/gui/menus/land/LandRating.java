package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RateManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Land rating menu allowing players to rate a land from 1 to 5 stars.
 */
public final class LandRating {
    private static final String MENU_KEY = "land_rating";
    private static final int[] RATING_SLOTS = {11, 12, 13, 14, 15};
    private static final String[] RATING_BUTTON_IDS = {"rate_1", "rate_2", "rate_3", "rate_4", "rate_5"};

    /* Creates a new LandRating instance. */
    public LandRating(Player player, Land land, Runnable backButton) {
        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{player-rate}", RateManager.hasRatedLand(player, land)
                        ? Formatter.getRating(RateManager.getPlayerRate(player, land).getRate())
                        : Formatter.getNone());

        final Menu.Builder<?> builder = Menu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 3);

        for (int i = 0; i < RATING_SLOTS.length; i++) {
            final int rating = i + 1;
            builder.button(RATING_SLOTS[i], MenuButtons.getButton(MENU_KEY, RATING_BUTTON_IDS[i], placeholder),
                    handleRate(player, land, rating, backButton));
        }

        builder.item(22, RateManager.hasRatedLand(player, land)
                        ? MenuButtons.getButton(MENU_KEY, "rated_land", placeholder)
                        : MenuButtons.getButton(MENU_KEY, "not_rated_land"))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, backButton))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rate action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRate(Player player, Land land, int rating, Runnable backButton) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.rate")) {
                Messages.send(player, MenusFile.class, "menus.land_rating.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!event.isLeftClick()) return;

            RateManager.rateLand(land, player, rating);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            new LandRating(player, land, backButton);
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