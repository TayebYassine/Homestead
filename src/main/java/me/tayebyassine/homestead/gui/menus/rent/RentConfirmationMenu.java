package me.tayebyassine.homestead.gui.menus.rent;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentStartEvent;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.SubArea;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Rent acceptance/denial confirmation menu.
 *
 * <p>Displays rent details (price, duration, deposit, total cost, player balance) and allows the
 * player to accept or deny the rent offer.</p>
 */
public final class RentConfirmationMenu {
    private static final String MENU_KEY = "rent_confirmation";

    public RentConfirmationMenu(Player player, Region region, SubArea subArea, SeRent rentOffer) {
        Placeholder placeholder = new Placeholder()
                .add("{region}", region.getName())
                .add("{subarea}", subArea != null ? subArea.getName() : Formatter.getNA())
                .add("{rent-price}", Formatter.getBalance(rentOffer.getPrice()))
                .add("{rent-duration}", Formatter.getDuration(rentOffer.getDuration()))
                .add("{rent-deposit}", rentOffer.getSecurityDeposit() > 0 ? Formatter.getBalance(rentOffer.getSecurityDeposit()) : Formatter.getNone())
                .add("{rent-total}", Formatter.getBalance(rentOffer.getPrice() + rentOffer.getSecurityDeposit()))
                .add("{player-balance}", Formatter.getBalance(PlayerBank.get(player)));

        Menu.builder(MENU_KEY, new Placeholder().add("{region-or-subarea}", subArea != null ? subArea.getName() : region.getName()), 9 * 3)
                .item(13, MenuButtons.getButton(MENU_KEY, 0, placeholder))
                .button(11, MenuButtons.getButton(MENU_KEY, 1, placeholder), handleAccept(player, region, subArea, rentOffer))
                .button(15, MenuButtons.getButton(MENU_KEY, 2, placeholder), handleDeny(player, region, subArea))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    private static BiConsumer<Player, InventoryClickEvent> handleAccept(Player player, Region region, SubArea subArea, SeRent rentOffer) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (subArea != null) {
                SeRent currentRent = subArea.getRent();
                if (currentRent.hasRenter()) {
                    Messages.send(player, "commands.rent.13");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
            } else {
                SeRent currentRent = region.getRent();
                if (currentRent.hasRenter()) {
                    Messages.send(player, "commands.rent.13");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
            }

            double price = rentOffer.getPrice();
            double deposit = rentOffer.getSecurityDeposit();
            double totalCost = price + deposit;
            if (totalCost > PlayerBank.get(player)) {
                Messages.send(player, "signs.4");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            long startedAt = System.currentTimeMillis();
            long untilAt = rentOffer.isPermanent() ? -1L : startedAt + rentOffer.getDuration();

            SeRent newRent = new SeRent(
                    player.getUniqueId(),
                    rentOffer.getDuration(),
                    startedAt,
                    untilAt,
                    deposit,
                    price
            );

            RentStartEvent startEvent = new RentStartEvent(region, subArea, player, newRent);
            Homestead.callEvent(startEvent);
            if (startEvent.isCancelled()) return;

            // Nobody ends the rent before it is paid.
            synchronized (subArea != null ? subArea : region) {
                // Another player rented it, or it was deleted.
                if (RegionManager.findRegion(region.getUniqueId()) == null
                        || (subArea != null && SubAreaManager.findSubArea(subArea.getUniqueId()) == null)
                        || !(subArea != null ? subArea.startRent(newRent) : region.startRent(newRent))) {
                    Messages.send(player, "commands.rent.13");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }

                if (!PlayerBank.withdraw(player, totalCost)) {
                    if (subArea != null) {
                        subArea.setRent(rentOffer);
                    } else {
                        region.setRent(rentOffer);
                    }

                    Messages.send(player, "signs.4");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }

            }

            OwedMoney.pay(region.getOwnerId(), price);

            if (subArea != null) {
                Messages.send(player, "signs.9", untilAt > 0 ? Formatter.getRemainingTime(untilAt) : Formatter.getNever());
            } else {
                Messages.send(player, "signs.8", untilAt > 0 ? Formatter.getRemainingTime(untilAt) : Formatter.getNever());
            }

            player.closeInventory();

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
        };
    }

    private static BiConsumer<Player, InventoryClickEvent> handleDeny(Player player, Region region, SubArea subArea) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            player.closeInventory();

            Messages.send(player, "commands.rent.14");
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
        };
    }
}
