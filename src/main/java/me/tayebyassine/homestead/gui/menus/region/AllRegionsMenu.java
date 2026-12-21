package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.ListUtils;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.DelayedTeleport;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Paginated list of all regions visible to the player.
 */
public final class AllRegionsMenu {
    private static final String MENU_KEY = "regions";
    private static final Set<UUID> ADMIN_SHOW_ALL = ConcurrentHashMap.newKeySet();

    private final List<Region> REGIONS_ADMIN;
    private List<Region> regions = new ArrayList<>();

    /* Creates the menu that lists all regions. */
    public AllRegionsMenu(Player player) {
        this.REGIONS_ADMIN = RegionManager.getAll();
        this.regions = computeRegionList(player);

        PaginationMenu gui = PaginationMenu.builder(MENU_KEY, 9 * 4)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player))
                .fillEmptySlots()
                .goBack((_player, event) -> _player.closeInventory())
                .onClick((_player, context) -> handleRegionClick(_player, player, context))
                .build();

        gui.open(player);
    }

    /* Checks whether the show all toggle is enabled. */
    private static boolean isShowAllEnabled(Player p) {
        return PlayerUtility.isOperator(p) && ADMIN_SHOW_ALL.contains(p.getUniqueId());
    }

    /* Toggles whether all regions are shown. */
    private static void toggleShowAll(Player p) {
        if (!PlayerUtility.isOperator(p)) return;
        if (!ADMIN_SHOW_ALL.add(p.getUniqueId())) ADMIN_SHOW_ALL.remove(p.getUniqueId());
        PlayerSound.play(p, PlayerSound.PredefinedSound.CLICK);
    }

    /* Handles the region click action. */
    private void handleRegionClick(Player clicker, Player menuPlayer, PaginationMenu.ClickContext context) {
        boolean hasToggle = PlayerUtility.isOperator(clicker);
        int index = context.index();

        if (hasToggle && index == 0) {
            if (context.event().isLeftClick()) {
                toggleShowAll(clicker);
                new AllRegionsMenu(clicker);
            }
            return;
        }

        if (hasToggle) index--;

        if (index < 0 || index >= regions.size()) return;

        Region region = regions.get(index);

        if (context.event().isShiftClick() && context.event().isRightClick()) {
            handleInfo(clicker, menuPlayer, region);
        } else if (context.event().isRightClick()) {
            handleTeleport(clicker, menuPlayer, region, context);
        } else if (context.event().isShiftClick() && context.event().isLeftClick()) {
            handleSelectTarget(clicker, menuPlayer, region, context);
        } else if (context.event().isLeftClick()) {
            handleOpenMenu(clicker, menuPlayer, region);
        }
    }

    /* Handles the info action. */
    private void handleInfo(Player clicker, Player menuPlayer, Region region) {
        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }
        new RegionInfoMenu(clicker, region, () -> new AllRegionsMenu(clicker));
    }

    /* Handles the teleport action. */
    private void handleTeleport(Player clicker, Player menuPlayer, Region region, PaginationMenu.ClickContext context) {
        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (region.getLocation() == null) {
            Messages.send(clicker, "commands.visit.6");
            return;
        }

        if (!menuPlayer.hasPermission("homestead.actions.regions.teleport")) {
            Messages.send(clicker, "common.no_permission");
            PlayerSound.play(clicker, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        boolean allowed = PlayerUtility.isOperator(clicker)
                || region.isOwner(menuPlayer)
                || (PlayerUtility.hasPermissionFlag(region, clicker, PlayerFlag.TELEPORT_SPAWN, false)
                && PlayerUtility.hasPermissionFlag(region, clicker, PlayerFlag.PASSTHROUGH, false))
                && clicker.hasPermission("homestead.actions.regions.teleport");

        if (!allowed) {
            Messages.send(clicker, "common.no_permission");
            PlayerSound.play(clicker, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        menuPlayer.closeInventory();
        new DelayedTeleport(clicker, region.getLocation().toBukkit());
    }

    /* Handles the select target action. */
    private void handleSelectTarget(Player clicker, Player menuPlayer, Region region, PaginationMenu.ClickContext context) {
        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (!PlayerUtility.belongsToRegion(region, clicker)) {
            menuPlayer.closeInventory();
            return;
        }

        Region current = TargetRegionSession.getRegion(clicker);
        if (current != null && current.getUniqueId() == region.getUniqueId()) return;

        TargetRegionSession.newSession(clicker, region);

        PlayerSound.play(menuPlayer, PlayerSound.PredefinedSound.CLICK);

        regions = computeRegionList(clicker);
        context.instance().setItems(getItems(clicker));
    }

    /* Handles the open menu action. */
    private void handleOpenMenu(Player clicker, Player menuPlayer, Region region) {
        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            menuPlayer.closeInventory();
            return;
        }

        if (!PlayerUtility.belongsToRegion(region, clicker)) {
            menuPlayer.closeInventory();
            return;
        }

        new SelectedRegionMainMenu(clicker, region);
    }

    /* Computes the region list. */
    private List<Region> computeRegionList(Player player) {
        if (isShowAllEnabled(player)) return REGIONS_ADMIN;

        List<Region> list = new ArrayList<>();
        list.addAll(RegionManager.getRegionsOwnedByPlayer(player));
        list.addAll(RegionManager.getRegionsHasPlayerAsMember(player));
        return ListUtils.removeDuplications(list);
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player) {
        List<ItemStack> items = new ArrayList<>();

        if (PlayerUtility.isOperator(player)) {
            items.add(isShowAllEnabled(player) ? MenuButtons.getButton(MENU_KEY, 2) : MenuButtons.getButton(MENU_KEY, 3));
        }

        Region targetRegion = TargetRegionSession.getRegion(player);

        for (Region region : regions) {
            Placeholder placeholder = new Placeholder()
                    .add("{region}", region.getName())
                    .add("{region-displayname}", region.getDisplayName())
                    .add("{region-owner}", region.getOwnerName())
                    .add("{region-bank}", Formatter.getBalance(region.getBank()))
                    .add("{region-createdat}", Formatter.getDate(region.getCreatedAt()));

            boolean isTarget = targetRegion != null && targetRegion.getUniqueId() == region.getUniqueId();
            items.add(MenuButtons.getButton(MENU_KEY, isTarget ? 1 : 0, placeholder));
        }

        return items;
    }
}
