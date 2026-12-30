package me.tayebyassine.homestead.gui.menus.rent;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentStartEvent;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Rent acceptance/denial confirmation menu.
 */
public final class RentConfirmationMenu {
    private static final String MENU_KEY = "rent_confirmation";

    /* Creates the rent confirmation menu. */
    public RentConfirmationMenu(Player player, Land land, SubsetArea subsetArea, SeRent rentOffer) {
        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{subsetarea}", subsetArea != null ? subsetArea.getName() : Formatter.getNA())
                .add("{rent-price}", Formatter.getBalance(rentOffer.getPrice()))
                .add("{rent-duration}", Formatter.getDuration(rentOffer.getDuration()))
                .add("{rent-deposit}", rentOffer.getSecurityDeposit() > 0 ? Formatter.getBalance(rentOffer.getSecurityDeposit()) : Formatter.getNone())
                .add("{rent-total}", Formatter.getBalance(rentOffer.getPrice() + rentOffer.getSecurityDeposit()))
                .add("{player-balance}", Formatter.getBalance(PlayerBank.get(player)));

        Menu.builder(MENU_KEY, new Placeholder().add("{land-or-subsetarea}", subsetArea != null ? subsetArea.getName() : land.getName()), 9 * 3)
                .item(13, MenuButtons.getButton(MENU_KEY, "offer_details", placeholder))
                .button(11, MenuButtons.getButton(MENU_KEY, "accept_rent", placeholder), handleAccept(player, land, subsetArea, rentOffer))
                .button(15, MenuButtons.getButton(MENU_KEY, "decline_rent", placeholder), handleDeny(player, land, subsetArea))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the accept action. */
    private static BiConsumer<Player, InventoryClickEvent> handleAccept(Player player, Land land, SubsetArea subsetArea, SeRent rentOffer) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (subsetArea != null) {
                final SeRent currentRent = subsetArea.getRent();
                if (currentRent.hasRenter()) {
                    Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.already_rented");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
            } else {
                final SeRent currentRent = land.getRent();
                if (currentRent.hasRenter()) {
                    Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.already_rented");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
            }

            final double price = rentOffer.getPrice();
            final double deposit = rentOffer.getSecurityDeposit();
            final double totalCost = price + deposit;
            if (totalCost > PlayerBank.get(player)) {
                Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.too_expensive");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final long startedAt = System.currentTimeMillis();
            final long untilAt = rentOffer.isPermanent() ? -1L : startedAt + rentOffer.getDuration();

            final SeRent newRent = new SeRent(
                    player.getUniqueId(),
                    rentOffer.getDuration(),
                    startedAt,
                    untilAt,
                    deposit,
                    price
            );

            final RentStartEvent startEvent = new RentStartEvent(land, subsetArea, player, newRent);
            Homestead.callEvent(startEvent);
            if (startEvent.isCancelled()) return;

            // Nobody ends the rent before it is paid.
            synchronized (subsetArea != null ? subsetArea : land) {
                // Another player rented it, or it was deleted.
                if (LandManager.findLand(land.getUniqueId()) == null
                        || (subsetArea != null && SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null)
                        || !(subsetArea != null ? subsetArea.startRent(newRent) : land.startRent(newRent))) {
                    Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.already_rented");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }

                if (!PlayerBank.withdraw(player, totalCost)) {
                    if (subsetArea != null) {
                        subsetArea.setRent(rentOffer);
                    } else {
                        land.setRent(rentOffer);
                    }

                    Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.too_expensive");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
            }

            OwedMoney.pay(land.getOwnerId(), price);

            if (subsetArea != null) {
                Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.rent_success_subsetarea", untilAt > 0 ? Formatter.getRemainingTime(untilAt) : Formatter.getNever());
            } else {
                Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.rent_success_land", untilAt > 0 ? Formatter.getRemainingTime(untilAt) : Formatter.getNever());
            }

            player.closeInventory();

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
        };
    }

    /* Handles the deny action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeny(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            player.closeInventory();

            Messages.send(player, MenusFile.class, "menus.rent_confirmation.messages.rent_cancelled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        };
    }
}
