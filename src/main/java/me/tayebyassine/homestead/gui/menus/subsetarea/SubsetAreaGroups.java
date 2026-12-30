package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.ChoiceInputMenu;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Paginated group list for a subset-area.
 */
public final class SubsetAreaGroups {
    private static final String MENU_KEY = "subset_area_groups";
    private List<Group> groups;

    /* Creates a new SubsetAreaGroups instance. */
    public SubsetAreaGroups(Player player, Land land, SubsetArea subsetArea) {
        this.groups = subsetArea.getGroups();

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SubsetAreaMenu(player, land, subsetArea))
                .onClick((_player, context) -> handleGroupClick(player, land, subsetArea, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "add_group"), handleAddGroup(player, land, subsetArea))
                .build()
                .open(player);
    }

    /* Handles the group click action. */
    private void handleGroupClick(Player player, Land land, SubsetArea subsetArea, PaginationMenu.ClickContext context) {
        if (context.index() >= groups.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!context.event().isShiftClick() || !context.event().isLeftClick()) return;

        final Group group = groups.get(context.index());

        if (GroupManager.findGroup(group.getUniqueId()) != group || !subsetArea.hasGroup(group.getUniqueId())) {
            groups = subsetArea.getGroups();
            context.instance().setItems(getItems(land));
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.groups.remove")) {
            Messages.send(player, MenusFile.class, "menus.subset_area_groups.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        subsetArea.removeGroup(group.getUniqueId());

        Messages.send(player, MenusFile.class, "menus.subset_area_groups.messages.group_removed", group.getName());
        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        groups = subsetArea.getGroups();
        context.instance().setItems(getItems(land));
    }

    /* Handles the add group action. */
    private static BiConsumer<Player, InventoryClickEvent> handleAddGroup(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.subsetareas.groups.add")) {
                Messages.send(player, MenusFile.class, "menus.subset_area_groups.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<Group> candidates = new ArrayList<>();
            final List<ItemStack> options = new ArrayList<>();

            for (Group candidate : GroupManager.getGroupsOfLand(land)) {
                if (subsetArea.hasGroup(candidate.getUniqueId())) continue;

                candidates.add(candidate);
                options.add(MenuButtons.getButton(MENU_KEY, "group_option",
                        new Placeholder().add("{group}", candidate.getName())));
            }

            if (options.isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.subset_area_groups.messages.no_groups_available");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            ChoiceInputMenu.builder(player)
                    .input("subsetarea_add_group")
                    .options(options)
                    .onChoose((p, index) -> {
                        if (index < 0 || index >= candidates.size()) return;

                        final Land currentLand = LandManager.findLand(land.getUniqueId());

                        if (currentLand == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) return;
                        if (!PlayerPermissions.hasPermissionToManageLand(currentLand, p)) return;

                        final Group group = candidates.get(index);

                        if (GroupManager.findGroup(group.getUniqueId()) != group) return;
                        if (subsetArea.hasGroup(group.getUniqueId())) return;

                        subsetArea.addGroup(group);

                        Messages.send(p, MenusFile.class, "menus.subset_area_groups.messages.group_added", group.getName());
                        PlayerSound.play(p, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> {
                        if (LandManager.findLand(land.getUniqueId()) != null
                                && SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) != null) {
                            new SubsetAreaGroups(player, land, subsetArea);
                        }
                    })
                    .build();
        };
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (Group group : groups) {
            final Placeholder placeholder = new Placeholder()
                    .add("{group}", group.getName())
                    .add("{group-priority}", group.getPriority())
                    .add("{group-members}", MemberManager.getMembersOfGroup(land, group).size());

            items.add(MenuButtons.getButton(MENU_KEY, "group", placeholder));
        }

        return items;
    }
}
