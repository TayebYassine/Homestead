package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.TextInputMenu;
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
import me.tayebyassine.homestead.resources.files.MenusFile;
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
                .add("{subsetarea-groups}", subsetArea.getGroups().size())
                .add("{rent-enabled}", Formatter.getToggle(isRentEnabled));

        Menu.builder(MENU_KEY, new Placeholder().add("{subsetarea}", subsetArea.getName()), 9 * 3)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(11, MenuButtons.getButton(MENU_KEY, "rename_subsetarea", placeholder), handleRename(player, land, subsetArea))
                .button(12, MenuButtons.getButton(MENU_KEY, "flags", placeholder), handleFlags(player, land, subsetArea))
                .button(13, MenuButtons.getButton(MENU_KEY, "subsetarea_groups", placeholder), handleGroups(player, land, subsetArea))
                .button(14, MenuButtons.getButton(MENU_KEY, "rent", placeholder), handleOpenRentMenu(player, land, subsetArea))
                .button(15, MenuButtons.getButton(MENU_KEY, "delete", placeholder), handleDelete(player, land, subsetArea))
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
                Messages.send(player, MenusFile.class, "menus.subset_area.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("subsetarea_rename")
                    .defaultValue(subsetArea.getName())
                    .validator(msg -> validateRename(player, land, subsetArea, msg))
                    .requires(() -> checkValid(player, land, subsetArea)
                            && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS))
                    .callback((p, input) -> {
                        subsetArea.setName(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new SubsetAreaMenu(player, land, subsetArea))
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

    /* Handles the groups action. */
    private static BiConsumer<Player, InventoryClickEvent> handleGroups(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (checkValid(player, land, subsetArea) && event.isLeftClick()) {
                new SubsetAreaGroups(player, land, subsetArea);
            }
        };
    }

    /* Handles the open rent menu action. */
    private static BiConsumer<Player, InventoryClickEvent> handleOpenRentMenu(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!checkValid(player, land, subsetArea) || !event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.subset_area.messages.no_permission");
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
                Messages.send(player, MenusFile.class, "menus.subset_area.messages.no_permission");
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
    private static String validateRename(Player player, Land land, SubsetArea subsetArea, String message) {
        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            return null;
        }
        if (!SubsetAreaManager.isValidSubsetAreaName(message)) {
            return Messages.get(MenusFile.class, "menus.subset_area.messages.invalid_subset_area_name");
        }
        if (subsetArea.getName().equalsIgnoreCase(message)) {
            return Messages.get(MenusFile.class, "menus.subset_area.messages.no_changes");
        }
        if (SubsetAreaManager.isNameUsed(land.getUniqueId(), message)) {
            return Messages.get(MenusFile.class, "menus.subset_area.messages.subset_area_name_in_use");
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            return Messages.get(MenusFile.class, "menus.subset_area.messages.minimessage_forbidden");
        }
        return null;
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
