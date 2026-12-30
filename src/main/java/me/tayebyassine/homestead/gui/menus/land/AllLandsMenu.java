package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.ListUtility;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Paginated list of all lands visible to the player.
 */
public final class AllLandsMenu {
    private static final String MENU_KEY = "lands";
    private static final Set<UUID> ADMIN_SHOW_ALL = ConcurrentHashMap.newKeySet();

    private final List<Land> LANDS_ADMIN;
    private List<Land> lands = new ArrayList<>();

    /* Creates the menu that lists all lands. */
    public AllLandsMenu(Player player) {
        this.LANDS_ADMIN = LandManager.getAll();
        this.lands = computeLandList(player);

        final PaginationMenu gui = PaginationMenu.builder(MENU_KEY, 9 * 5)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player))
                .fillEmptySlots()
                .goBack((_player, event) -> _player.closeInventory())
                .onClick((_player, context) -> handleLandClick(_player, player, context))
                .build();

        gui.open(player);
    }

    /* Checks whether the show all toggle is enabled. */
    private static boolean isShowAllEnabled(Player p) {
        return PlayerPermissions.isOperator(p) && ADMIN_SHOW_ALL.contains(p.getUniqueId());
    }

    /* Toggles whether all lands are shown. */
    private static void toggleShowAll(Player p) {
        if (!PlayerPermissions.isOperator(p)) return;
        if (!ADMIN_SHOW_ALL.add(p.getUniqueId())) ADMIN_SHOW_ALL.remove(p.getUniqueId());
        PlayerSound.play(p, PlayerSound.PredefinedSound.CLICK);
    }

    /* Handles the land click action. */
    private void handleLandClick(Player clicker, Player menuPlayer, PaginationMenu.ClickContext context) {
        final boolean hasToggle = PlayerPermissions.isOperator(clicker);
        int index = context.index();

        if (hasToggle && index == 0) {
            if (context.event().isLeftClick()) {
                toggleShowAll(clicker);
                new AllLandsMenu(clicker);
            }
            return;
        }

        if (hasToggle) index--;

        if (index < 0 || index >= lands.size()) return;

        final Land land = lands.get(index);

        if (context.event().isShiftClick() && context.event().isRightClick()) {
            handleInfo(clicker, menuPlayer, land);
        } else if (context.event().isRightClick()) {
            handleTeleport(clicker, menuPlayer, land, context);
        } else if (context.event().isShiftClick() && context.event().isLeftClick()) {
            handleSelectTarget(clicker, menuPlayer, land, context);
        } else if (context.event().isLeftClick()) {
            handleOpenMenu(clicker, menuPlayer, land);
        }
    }

    /* Handles the info action. */
    private void handleInfo(Player clicker, Player menuPlayer, Land land) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }
        new LandInfoMenu(clicker, land, () -> new AllLandsMenu(clicker));
    }

    /* Handles the teleport action. */
    private void handleTeleport(Player clicker, Player menuPlayer, Land land, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (land.getLocation() == null) {
            Messages.send(clicker, MenusFile.class, "menus.lands.messages.location_not_set");
            return;
        }

        if (!menuPlayer.hasPermission("homestead.actions.lands.teleport")) {
            Messages.send(clicker, MenusFile.class, "menus.lands.messages.no_permission");
            PlayerSound.play(clicker, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final boolean allowed = PlayerPermissions.isOperator(clicker)
                || land.isOwner(menuPlayer)
                || (PlayerPermissions.hasPlayerFlagPermission(land, clicker, PlayerFlag.TELEPORT_SPAWN)
                && PlayerPermissions.hasPlayerFlagPermission(land, clicker, PlayerFlag.PASSTHROUGH))
                && clicker.hasPermission("homestead.actions.lands.teleport");

        if (!allowed) {
            Messages.send(clicker, MenusFile.class, "menus.lands.messages.no_permission");
            PlayerSound.play(clicker, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        menuPlayer.closeInventory();
        new DelayedTeleport(clicker, land.getLocation().toBukkit());
    }

    /* Handles the select target action. */
    private void handleSelectTarget(Player clicker, Player menuPlayer, Land land, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (!PlayerPermissions.hasPermissionToManageLand(land, clicker)) {
            menuPlayer.closeInventory();
            return;
        }

        final Land current = SelectedLandSession.get(clicker);
        if (current != null && current.getUniqueId() == land.getUniqueId()) return;

        SelectedLandSession.set(clicker, land);

        PlayerSound.play(menuPlayer, PlayerSound.PredefinedSound.CLICK);

        lands = computeLandList(clicker);
        context.instance().setItems(getItems(clicker));
    }

    /* Handles the open menu action. */
    private void handleOpenMenu(Player clicker, Player menuPlayer, Land land) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (!PlayerPermissions.hasPermissionToManageLand(land, clicker)) {
            menuPlayer.closeInventory();
            return;
        }

        new SelectedLandMainMenu(clicker, land);
    }

    /* Computes the land list. */
    private List<Land> computeLandList(Player player) {
        if (isShowAllEnabled(player)) return LANDS_ADMIN;

        final List<Land> list = new ArrayList<>();
        list.addAll(LandManager.getLandsOwnedByPlayer(player));
        list.addAll(LandManager.getLandsHasPlayerAsMember(player));
        return ListUtility.removeDuplications(list);
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player) {
        final List<ItemStack> items = new ArrayList<>();

        if (PlayerPermissions.isOperator(player)) {
            items.add(isShowAllEnabled(player) ? MenuButtons.getButton(MENU_KEY, "show_all_on") : MenuButtons.getButton(MENU_KEY, "show_all_off"));
        }

        final Land targetLand = SelectedLandSession.get(player);

        for (Land land : lands) {
            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{land-displayname}", land.getDisplayName())
                    .add("{land-owner}", land.getOwnerName())
                    .add("{land-bank}", Formatter.getBalance(land.getBank()))
                    .add("{land-createdat}", Formatter.getDate(land.getCreatedAt()));

            final boolean isTarget = targetLand != null && targetLand.getUniqueId() == land.getUniqueId();
            items.add(MenuButtons.getButton(MENU_KEY, isTarget ? "selected_land" : "land", placeholder));
        }

        return items;
    }
}
