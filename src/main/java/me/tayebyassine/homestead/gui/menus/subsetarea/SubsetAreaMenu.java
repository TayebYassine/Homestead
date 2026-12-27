package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.rent.RentConfigMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Subset-area management hub menu.
 */
public final class SubsetAreaMenu {
    private static final String MENU_KEY = "subset_area";

    /* Creates the subset area menu. */
    public SubsetAreaMenu(Player player, Land land, SubsetArea subsetArea) {
        final boolean isEconomyEnabled = Homestead.VAULT.isEconomyReady();
        final boolean isRentEnabled = isEconomyEnabled && Resources.<LandsFile>get(ResourceType.Lands).isRentingEnabled();

        final SeRent rent = subsetArea.getRent();

        final Placeholder placeholder = new Placeholder()
                .add("{subsetarea}", subsetArea.getName())
                .add("{subsetarea-players}", MemberManager.getMembersOfLand(land).size())
                .add("{rent-enabled}", Formatter.getToggle(isRentEnabled));

        Menu.builder(MENU_KEY, new Placeholder().add("{subsetarea}", subsetArea.getName()), 9 * 3)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(11, MenuButtons.getButton(MENU_KEY, 0, placeholder), handleRename(player, land, subsetArea))
                .button(12, MenuButtons.getButton(MENU_KEY, 1, placeholder), handleFlags(player, land, subsetArea))
                .button(13, MenuButtons.getButton(MENU_KEY, 2, placeholder), handleMembers(player, land, subsetArea))
                .button(14, MenuButtons.getButton(MENU_KEY, 3, placeholder), handleOpenRentMenu(player, land, subsetArea))
                .button(15, MenuButtons.getButton(MENU_KEY, 4, placeholder), handleDelete(player, land, subsetArea))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, subsetArea))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rename action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRename(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.subsetareas.update.name")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(7)
                    .validator(msg -> validateRename(player, land, subsetArea, msg))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        subsetArea.setName(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new SubsetAreaMenu(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new SubsetAreaMenu(player, land, subsetArea)))
                    .build();
        };
    }

    /* Handles the flags action. */
    private static BiConsumer<Player, InventoryClickEvent> handleFlags(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (checkValid(player, land, subsetArea) && event.isLeftClick()) {
                new SubsetAreaFlagsMenu(player, land, subsetArea);
            }
        };
    }

    /* Handles the members action. */
    private static BiConsumer<Player, InventoryClickEvent> handleMembers(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (checkValid(player, land, subsetArea) && event.isLeftClick()) {
                new SubsetAreaMembers(player, land, subsetArea);
            }
        };
    }

    /* Handles the open rent menu action. */
    private static BiConsumer<Player, InventoryClickEvent> handleOpenRentMenu(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            new RentConfigMenu(player, land, subsetArea);
        };
    }

    /* Handles the delete action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDelete(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!player.hasPermission("homestead.actions.lands.subsetareas.delete")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }
            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                return;
            }

            SubsetAreaManager.deleteSubsetArea(subsetArea.getUniqueId());

            LogManager.addLog(land, player, LogManager.PredefinedLog.DELETE_SUBSETAREA);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            new SubsetAreasMenu(player, land);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (checkValid(player, land, subsetArea) && event.isLeftClick()) {
                new SubsetAreasMenu(player, land);
            }
        };
    }

    /* Validates the new name. */
    private static boolean validateRename(Player player, Land land, SubsetArea subsetArea, String message) {
        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            return false;
        }
        if (!SubsetAreaManager.isValidSubsetAreaName(message)) {
            Messages.send(player, "commands.subsetareas.invalid_subset_area_name");
            return false;
        }
        if (subsetArea.getName().equalsIgnoreCase(message)) {
            Messages.send(player, "commands.subsetareas.no_changes");
            return false;
        }
        if (SubsetAreaManager.isNameUsed(land.getUniqueId(), message)) {
            Messages.send(player, "commands.subsetareas.subset_area_name_in_use");
            return false;
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.subsetareas.minimessage_forbidden");
            return false;
        }
        return true;
    }

    /* Checks whether the input is valid. */
    private static boolean checkValid(Player player, Land land, SubsetArea subsetArea) {
        if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return false;
        }
        return true;
    }
}
