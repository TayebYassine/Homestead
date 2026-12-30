package me.tayebyassine.homestead.gui.menus.rent;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.rent.RentConfigUpdateEvent;
import me.tayebyassine.homestead.api.events.rent.RentEndEvent;
import me.tayebyassine.homestead.api.events.rent.RentNoticeEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.TextInputMenu;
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
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;
import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Rent configuration menu for a land or subset-area.
 */
public final class RentConfigMenu {
    private static final String MENU_KEY = "rent_config";

    /* Creates the rent config menu. */
    public RentConfigMenu(Player player, Land land, SubsetArea subsetArea) {
        final LandsFile landsConfig = Resources.get(ResourceType.Lands);
        final boolean isRentEnabled = Homestead.VAULT.isEconomyReady() && landsConfig.isRentingEnabled();

        final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

        final Placeholder placeholder = new Placeholder()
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
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(10, MenuButtons.getButton(MENU_KEY, "rent_price", placeholder), handlePrice(player, land, subsetArea, placeholder))
                .button(11, MenuButtons.getButton(MENU_KEY, "rent_duration", placeholder), handleDuration(player, land, subsetArea, placeholder))
                .button(12, MenuButtons.getButton(MENU_KEY, "set_permanent", placeholder), handleSetPermanent(player, land, subsetArea))
                .button(13, MenuButtons.getButton(MENU_KEY, "security_deposit", placeholder), handleSecurityDeposit(player, land, subsetArea, placeholder))
                .button(14, MenuButtons.getButton(MENU_KEY, "notice_to_vacate", placeholder), handleNoticeToVacate(player, land, subsetArea))
                .button(15, MenuButtons.getButton(MENU_KEY, "cancel_rent", placeholder), handleCancelRent(player, land, subsetArea))
                .button(16, MenuButtons.getButton(MENU_KEY, "end_rent", placeholder), handleEndRent(player, land, subsetArea))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, subsetArea))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the price action. */
    private static BiConsumer<Player, InventoryClickEvent> handlePrice(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            final LandsFile config = Resources.get(ResourceType.Lands);
            final double min = config.getMinRentPrice();
            final double max = config.getMaxRentPrice();

            TextInputMenu.builder(player)
                    .input("rent_price", placeholder)
                    .validator(msg -> validatePrice(player, msg, min, max))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        final double price = Double.parseDouble(input);
                        final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();
                        final double oldPrice = rent.getPrice();
                        rent.setPrice(price);
                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "price", oldPrice, price));
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new RentConfigMenu(player, land, subsetArea))
                    .build();
        };
    }

    /* Handles the duration action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDuration(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            final LandsFile config = Resources.get(ResourceType.Lands);
            final int minDays = config.getMinRentDays();
            final int maxDays = config.getMaxRentDays();

            TextInputMenu.builder(player)
                    .input("rent_duration", placeholder)
                    .validator(msg -> validateDuration(player, msg, minDays, maxDays))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        final long days = Long.parseLong(input);
                        final long duration = days == -1 ? -1L : days * 24L * 60 * 60 * 1000;
                        final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

                        if (rent.hasRenter() && rent.hasNoticeToVacate()) {
                            Messages.send(player, MenusFile.class, "menus.rent_config.messages.only_owner");
                            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                            return;
                        }

                        final long oldDuration = rent.getDuration();
                        rent.setDuration(duration);
                        if (days != -1 && rent.getStartedAt() > 0) {
                            rent.setUntilAt(rent.getStartedAt() + duration);
                        } else if (days == -1) {
                            rent.setUntilAt(-1L);
                        }

                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "duration", oldDuration, duration));

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new RentConfigMenu(player, land, subsetArea))
                    .build();
        };
    }

    /* Handles the security deposit action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSecurityDeposit(Player player, Land land, SubsetArea subsetArea, Placeholder placeholder) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            final LandsFile config = Resources.get(ResourceType.Lands);
            final double min = config.getMinSecurityDeposit();
            final double max = config.getMaxSecurityDeposit();

            TextInputMenu.builder(player)
                    .input("rent_deposit", placeholder)
                    .validator(msg -> validatePrice(player, msg, min, max))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        final double deposit = Double.parseDouble(input);
                        final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();
                        final double oldDeposit = rent.getSecurityDeposit();
                        rent.setSecurityDeposit(deposit);
                        Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "securityDeposit", oldDeposit, deposit));
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new RentConfigMenu(player, land, subsetArea))
                    .build();
        };
    }

    /* Handles the notice to vacate action. */
    private static BiConsumer<Player, InventoryClickEvent> handleNoticeToVacate(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_renter_to_vacate");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (rent.isPermanent()) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.cannot_vacate_permanent");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (rent.hasNoticeToVacate()) {
                rent.setNoticeToVacate(null);
                rent.setUntilAt(rent.getStartedAt() + rent.getDuration());
                Homestead.callEvent(new RentNoticeEvent(land, subsetArea, rent, true));
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.notice_cancelled");
                PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                new RentConfigMenu(player, land, subsetArea);
                return;
            }

            player.closeInventory();

            final LandsFile config = Resources.get(ResourceType.Lands);
            final int noticeDays = config.getNoticeToVacateDays();

            TextInputMenu.builder(player)
                    .input("rent_notice_days")
                    .validator(msg -> validateNoticeDays(player, msg, 1, 30))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        final int days = input.isEmpty() ? noticeDays : Integer.parseInt(input);
                        final long noticeAt = System.currentTimeMillis();
                        long vacateAt = noticeAt + (days * 24L * 60 * 60 * 1000);

                        if (vacateAt > rent.getUntilAt()) {
                            vacateAt = rent.getUntilAt();
                        }

                        rent.setNoticeToVacate(new SeNoticeToVacate(noticeAt, days));
                        rent.setUntilAt(vacateAt);
                        Homestead.callEvent(new RentNoticeEvent(land, subsetArea, rent, false));
                        Messages.send(player, MenusFile.class, "menus.rent_config.messages.notice_issued", days);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new RentConfigMenu(player, land, subsetArea))
                    .build();
        };
    }

    /* Handles the cancel rent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleCancelRent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.not_rented");
                return;
            }

            final OfflinePlayer renter = rent.getRenter();

            if (renter != null) {
                final RentEndEvent endEvent = new RentEndEvent(land, subsetArea, renter, rent);
                Homestead.callEvent(endEvent);
                if (endEvent.isCancelled()) return;
            }

            if (!(subsetArea != null ? subsetArea.endRent() : land.endRent())) return;

            Messages.send(player, MenusFile.class, "menus.rent_config.messages.rent_cancelled_successfully");
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Handles the end rent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleEndRent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS) && !PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (!rent.hasRenter()) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.not_rented");
                return;
            }

            final OfflinePlayer renter = rent.getRenter();

            if (renter != null) {
                final RentEndEvent endEvent = new RentEndEvent(land, subsetArea, renter, rent);
                Homestead.callEvent(endEvent);
                if (endEvent.isCancelled()) return;
            }

            if (!(subsetArea != null ? subsetArea.endRent() : land.endRent())) return;

            Messages.send(player, MenusFile.class, "menus.rent_config.messages.rent_cancelled_successfully");
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Handles the set permanent action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSetPermanent(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final SeRent rent = subsetArea != null ? subsetArea.getRent() : land.getRent();

            if (rent.hasRenter()) {
                Messages.send(player, MenusFile.class, "menus.rent_config.messages.rented_cannot_change");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final long oldDuration = rent.getDuration();
            rent.setDuration(-1L);
            rent.setUntilAt(-1L);
            rent.setNoticeToVacate(null);

            Homestead.callEvent(new RentConfigUpdateEvent(land, subsetArea, rent, "duration", oldDuration, -1L));

            Messages.send(player, MenusFile.class, "menus.rent_config.messages.rent_set_permanent");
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
    private static String validatePrice(Player player, String input, double min, double max) {
        try {
            final double value = Double.parseDouble(input);
            if (value < min || value > max) {
                return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_price_range", Formatter.getBalance(min), Formatter.getBalance(max));
            }
            return null;
        } catch (NumberFormatException e) {
            return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_number");
        }
    }

    /* Validates the duration. */
    private static String validateDuration(Player player, String input, int minDays, int maxDays) {
        try {
            final long days = Long.parseLong(input);
            if (days != -1 && (days < minDays || days > maxDays)) {
                return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_duration_range", minDays, maxDays);
            }
            return null;
        } catch (NumberFormatException e) {
            return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_number");
        }
    }

    /* Validates the notice days. */
    private static String validateNoticeDays(Player player, String input, int min, int max) {
        if (input.isEmpty()) return null;
        try {
            final int value = Integer.parseInt(input);
            if (value < min || value > max) {
                return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_notice_range", min, max);
            }
            return null;
        } catch (NumberFormatException e) {
            return Messages.get(MenusFile.class, "menus.rent_config.messages.invalid_number");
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
