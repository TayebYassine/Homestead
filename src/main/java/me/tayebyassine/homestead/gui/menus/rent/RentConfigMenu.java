package me.tayebyassine.homestead.gui.menus.rent;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentConfigUpdateEvent;
import me.tayebyassine.homestead.api.events.rent.RentEndEvent;
import me.tayebyassine.homestead.api.events.rent.RentNoticeEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.SelectedLandMainMenu;
import me.tayebyassine.homestead.gui.menus.subsetarea.SubsetAreaMenu;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeNoticeToVacate;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Rent configuration menu for a land or subset-area.
 */
public final class RentConfigMenu {
    private static final String MENU_KEY = "rent_config";

    /* Creates the rent config menu. */
    public RentConfigMenu(Player player, Land land, SubsetArea subsetArea) {
        LandsFile landsConfig = Resources.get(ResourceType.Lands);
        boolean isRentEnabled = Homestead.VAULT.isEconomyReady() && landsConfig.isRentingEnabled();

        SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

        Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{subsetarea}", subsetArea != null ? subsetArea.getName() : Formatter.getNA())
                .add("{rent-enabled}", Formatter.getToggle(isRentEnabled))
                .add("{rent-renter}", rent.hasRenter() ? rent.getRenterName() : Formatter.getNone())
                .add("{rent-price}", rent.getPrice() > 0 ? Formatter.getBalance(rent.getPrice()) : Formatter.getNone())
                .add("{min-price}", Formatter.getBalance(landsConfig.getMinRentPrice()))
                .add("{max-price}", Formatter.getBalance(landsConfig.getMaxRentPrice()))
                .add("{rent-duration}", rent.getDuration() > 0 ? Formatter.getDuration(rent.getDuration()) : (rent.isPermanent() ? Formatter.getPermanent() : Formatter.getNone()))
                .add("{min-days}", landsConfig.getMinRentDays())
                .add("{max-days}", landsConfig.getMaxRentDays())
                .add("{rent-until}", rent.getUntilAt() > 0 ? Formatter.getRemainingTime(rent.getUntilAt()) : Formatter.getNever())
                .add("{rent-deposit}", rent.getSecurityDeposit() > 0 ? Formatter.getBalance(rent.getSecurityDeposit()) : Formatter.getNone())
                .add("{min-deposit}", Formatter.getBalance(landsConfig.getMinSecurityDeposit()))
                .add("{max-deposit}", Formatter.getBalance(landsConfig.getMaxSecurityDeposit()))
                .add("{rent-notice}", rent.hasNoticeToVacate()
                        ? Formatter.applyPlaceholders(
                        Resources.<LanguageFile>get(ResourceType.Language).getVariableRentVacateNotice(),
                        new Placeholder().add("{days}", Objects.requireNonNull(rent.getNoticeToVacate()).getDaysToVacate())
                )
                        : Formatter.getNone());

        Menu.builder(MENU_KEY, new Placeholder().add("{land-or-subsetarea}", subsetArea != null ? subsetArea.getName() : land.getName()), 9 * 3)
                .requires(() -> PlayerUtility.belongsToLand(land, player))
                .button(10, MenuButtons.getButton(MENU_KEY, 0, placeholder), handlePrice(player, land, subsetArea, placeholder))
                .button(11, MenuButtons.getButton(MENU_KEY, 1, placeholder), handleDuration(player, land, subsetArea, placeholder))
                .button(12, MenuButtons.getButton(MENU_KEY, 2, placeholder), handleSetPermanent(player, land, subsetArea))
                .button(13, MenuButtons.getButton(MENU_KEY, 3, placeholder), handleSecurityDeposit(player, land, subsetArea, placeholder))
                .button(14, MenuButtons.getButton(MENU_KEY, 4, placeholder), handleNoticeToVacate(player, land, subsetArea))
                .button(15, MenuButtons.getButton(MENU_KEY, 5, placeholder), handleCancelRent(player, land, subsetArea))
                .button(16, MenuButtons.getButton(MENU_KEY, 6, placeholder), handleEndRent(player, land, subsetArea))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, subsetArea))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the price action. */
    private static BiConsumer<Player, InventoryClickEvent> handlePrice(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            LandsFile config = Resources.get(ResourceType.Lands);
            double min = config.getMinRentPrice();
            double max = config.getMaxRentPrice();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(10, placeholder)
                    .validator(msg -> validatePrice(player, msg, min, max))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true))
                    .callback((p, input) -> {
                        double price = Double.parseDouble(input);
                        SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();
                        double oldPrice = rent.getPrice();
                        rent.setPrice(price);
                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "price", oldPrice, price));
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea)))
                    .build();
        };
    }

    /* Handles the duration action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDuration(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            LandsFile config = Resources.get(ResourceType.Lands);
            int minDays = config.getMinRentDays();
            int maxDays = config.getMaxRentDays();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(11, placeholder)
                    .validator(msg -> validateDuration(player, msg, minDays, maxDays))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true))
                    .callback((p, input) -> {
                        long days = Long.parseLong(input);
                        long duration = days == -1 ? -1L : days * 24L * 60 * 60 * 1000;
                        SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

                        if (rent.hasRenter() && rent.hasNoticeToVacate()) {
                            Messages.send(player, "commands.rent.15");
                            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                            return;
                        }

                        long oldDuration = rent.getDuration();
                        rent.setDuration(duration);
                        if (days != -1 && rent.getStartedAt() > 0) {
                            rent.setUntilAt(rent.getStartedAt() + duration);
                        } else if (days == -1) {
                            rent.setUntilAt(-1L);
                        }

                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "duration", oldDuration, duration));

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea)))
                    .build();
        };
    }

    /* Handles the security deposit action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSecurityDeposit(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            LandsFile config = Resources.get(ResourceType.Lands);
            double min = config.getMinSecurityDeposit();
            double max = config.getMaxSecurityDeposit();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(12, placeholder)
                    .validator(msg -> validatePrice(player, msg, min, max))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true))
                    .callback((p, input) -> {
                        double deposit = Double.parseDouble(input);
                        SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();
                        double oldDeposit = rent.getSecurityDeposit();
                        rent.setSecurityDeposit(deposit);
                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "securityDeposit", oldDeposit, deposit));
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea)))
                    .build();
        };
    }

    /* Handles the notice to vacate action. */
    private static BiConsumer<Player, InventoryClickEvent> handleNoticeToVacate(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, "commands.rent.3");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (rent.isPermanent()) {
                Messages.send(player, "commands.rent.4");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (rent.hasNoticeToVacate()) {
                rent.setNoticeToVacate(null);
                rent.setUntilAt(rent.getStartedAt() + rent.getDuration());
                Homestead.callEvent(new RentNoticeEvent(land, subsetArea, rent, true));
                Messages.send(player, "commands.rent.5");
                PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                new RentConfigMenu(player, land, subsetArea);
                return;
            }

            player.closeInventory();

            LandsFile config = Resources.get(ResourceType.Lands);
            int noticeDays = config.getNoticeToVacateDays();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(13)
                    .validator(msg -> validateNoticeDays(player, msg, 1, 30))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true))
                    .callback((p, input) -> {
                        int days = input.isEmpty() ? noticeDays : Integer.parseInt(input);
                        long noticeAt = System.currentTimeMillis();
                        long vacateAt = noticeAt + (days * 24L * 60 * 60 * 1000);

                        if (vacateAt > rent.getUntilAt()) {
                            vacateAt = rent.getUntilAt();
                        }

                        rent.setNoticeToVacate(new SeNoticeToVacate(noticeAt, days));
                        rent.setUntilAt(vacateAt);
                        Homestead.callEvent(new RentNoticeEvent(land, subsetArea, rent, false));
                        Messages.send(player, "commands.rent.6", days);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new RentConfigMenu(player, land, subsetArea)))
                    .build();
        };
    }

    /* Handles the cancel rent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleCancelRent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, "commands.rent.0");
                return;
            }

            OfflinePlayer renter = rent.getRenter();

            if (renter != null) {
                RentEndEvent endEvent = new RentEndEvent(land, subsetArea, renter, rent);
                Homestead.callEvent(endEvent);
                if (endEvent.isCancelled()) return;
            }

            if (!(subsetArea != null ? subsetArea.endRent() : land.endRent())) return;

            Messages.send(player, "commands.rent.7");
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Handles the end rent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleEndRent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true) && !PlayerUtility.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, "commands.rent.0");
                return;
            }

            OfflinePlayer renter = rent.getRenter();

            if (renter != null) {
                RentEndEvent endEvent = new RentEndEvent(land, subsetArea, renter, rent);
                Homestead.callEvent(endEvent);
                if (endEvent.isCancelled()) return;
            }

            if (!(subsetArea != null ? subsetArea.endRent() : land.endRent())) return;

            Messages.send(player, "commands.rent.7");
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Handles the set permanent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSetPermanent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerUtility.hasControlPermissionFlag(land, player, ControlFlag.MANAGE_SUBSETAREAS, true)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (rent.hasRenter()) {
                Messages.send(player, "commands.rent.16");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            long oldDuration = rent.getDuration();
            rent.setDuration(-1L);
            rent.setUntilAt(-1L);
            rent.setNoticeToVacate(null);

            Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "duration", oldDuration, -1L));

            Messages.send(player, "commands.rent.8");
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (checkValid(player, land, subsetArea) && event.isLeftClick()) {
                if (subsetArea != null) {
                    new SubsetAreaMenu(player, land, subsetArea);
                } else {
                    new SelectedLandMainMenu(player, land);
                }
            }
        };
    }

    /* Validates the price. */
    private static boolean validatePrice(Player player, String input, double min, double max) {
        try {
            double value = Double.parseDouble(input);
            if (value < min || value > max) {
                Messages.send(player, "commands.rent.9", Formatter.getBalance(min), Formatter.getBalance(max));
                return false;
            }
            return true;
        } catch (NumberFormatException e) {
            Messages.send(player, "commands.rent.10");
            return false;
        }
    }

    /* Validates the duration. */
    private static boolean validateDuration(Player player, String input, int minDays, int maxDays) {
        try {
            long days = Long.parseLong(input);
            if (days != -1 && (days < minDays || days > maxDays)) {
                Messages.send(player, "commands.rent.11", minDays, maxDays);
                return false;
            }
            return true;
        } catch (NumberFormatException e) {
            Messages.send(player, "commands.rent.10");
            return false;
        }
    }

    /* Validates the notice days. */
    private static boolean validateNoticeDays(Player player, String input, int min, int max) {
        if (input.isEmpty()) return true;
        try {
            int value = Integer.parseInt(input);
            if (value < min || value > max) {
                Messages.send(player, "commands.rent.12", min, max);
                return false;
            }
            return true;
        } catch (NumberFormatException e) {
            Messages.send(player, "commands.rent.10");
            return false;
        }
    }

    /* Checks whether the price is valid. */
    private static boolean checkValid(Player player, Land land, SubsetArea subsetArea) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return false;
        }
        if (subsetArea != null && SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return false;
        }
        return true;
    }
}
