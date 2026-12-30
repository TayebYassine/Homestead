package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.TextInputMenu;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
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
 * Paginated list of groups of a land.
 */
public final class LandGroupsMenu {
    private static final String MENU_KEY = "land_groups";

    private List<Group> groups;

    /* Creates the land groups menu. */
    public LandGroupsMenu(Player player, Land land) {
        if (LandManager.findLand(land.getUniqueId()) == null) return;

        this.groups = GroupManager.getGroupsOfLand(land);

        final Placeholder titlePlaceholder = new Placeholder().add("{land}", land.getName());

        PaginationMenu.builder(MENU_KEY, titlePlaceholder, 9 * 5)
                .requires(() -> canManage(player, land))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleGroupClick(player, land, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "create_group", titlePlaceholder),
                        handleCreate(player, land))
                .build()
                .open(player);
    }

    /* Checks whether the player can manage groups. */
    private static boolean canManage(Player player, Land land) {
        return LandManager.findLand(land.getUniqueId()) != null
                && (PlayerPermissions.isOperator(player) || land.isOwner(player));
    }

    /* Handles the group click action. */
    private void handleGroupClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= groups.size()) return;

        if (!canManage(player, land)) {
            player.closeInventory();
            return;
        }

        final Group group = groups.get(context.index());

        if (GroupManager.findGroup(group.getUniqueId()) != group) {
            groups = GroupManager.getGroupsOfLand(land);
            context.instance().setItems(getItems(land));
            return;
        }

        if (context.event().isLeftClick()) {
            new LandGroupMenu(player, land, group);
        }
    }

    /* Handles the create group action. */
    private static BiConsumer<Player, InventoryClickEvent> handleCreate(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick() || !canManage(player, land)) return;

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("group_create")
                    .validator(input -> validateCreate(land, input))
                    .requires(() -> canManage(player, land))
                    .callback((p, input) -> {
                        final Land currentLand = LandManager.findLand(land.getUniqueId());
                        if (currentLand == null) return;

                        final Group highest = GroupManager.getHighestGroup(currentLand);
                        final int priority = highest == null ? 0 : highest.getPriority() + 1;

                        GroupManager.createGroup(currentLand, input, priority);

                        Messages.send(p, MenusFile.class, "menus.land_groups.messages.group_created", input);
                        PlayerSound.play(p, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new LandGroupsMenu(player, land))
                    .build();
        };
    }

    /* Validates a new group name and returns an error message when invalid. */
    private static String validateCreate(Land land, String input) {
        if (!GroupManager.isValidGroupName(input)) {
            return Messages.get(MenusFile.class, "menus.land_groups.messages.invalid_group_name");
        }
        if (GroupManager.isNameUsed(land.getUniqueId(), input)) {
            return Messages.get(MenusFile.class, "menus.land_groups.messages.group_name_in_use");
        }
        return null;
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (Group group : groups) {
            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{group}", group.getName())
                    .add("{group-priority}", group.getPriority())
                    .add("{group-members}", MemberManager.getMembersOfGroup(land, group).size());

            items.add(MenuButtons.getButton(MENU_KEY, "group", placeholder));
        }

        return items;
    }
}
