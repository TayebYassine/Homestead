package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.AuditLogs;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Paginated region activity log viewer.
 */
public final class RegionLogsMenu {
    private static final String MENU_KEY = "audit_logs";

    private List<AuditLogs> logs;

    /* Creates the region logs menu. */
    public RegionLogsMenu(Player player, Land region) {
        this.logs = LogManager.getLogs(region);

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, region))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedRegionMainMenu(player, region))
                .onClick((_player, context) -> handleLogClick(player, region, context))
                .actionButton(0, MenuButtons.getButton(MENU_KEY, 2), handleMarkAllRead(player, region))
                .actionButton(2, MenuButtons.getButton(MENU_KEY, 3), handleDeleteAll(player, region))
                .build()
                .open(player);
    }

    /* Handles the mark all read action. */
    private static BiConsumer<Player, InventoryClickEvent> handleMarkAllRead(Player player, Land region) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (LogManager.getLogs(region).isEmpty()) {
                Messages.send(player, "commands.logs.1");
                return;
            }

            if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.MANAGE_LOGS, true)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            LogManager.markAllAsRead(region);


            Homestead.getInstance().runSyncTask(() -> new RegionLogsMenu(player, region));
        };
    }

    /* Handles the delete all action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeleteAll(Player player, Land region) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (LogManager.getLogs(region).isEmpty()) {
                Messages.send(player, "commands.logs.1");
                return;
            }

            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            LogManager.deleteLogsOfRegion(region);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.getInstance().runSyncTask(() -> new RegionLogsMenu(player, region));
        };
    }

    /* Handles the log click action. */
    private void handleLogClick(Player player, Land region, PaginationMenu.ClickContext context) {
        if (context.index() >= logs.size()) return;

        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.MANAGE_LOGS, true)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        AuditLogs log = logs.get(context.index());

        if (context.event().isLeftClick()) {
            log.setRead(true);
            refreshLogs(player, region, context);
        } else if (context.event().isRightClick()) {
            handleDeleteLog(player, region, log, context);
        }
    }

    /* Handles the delete log action. */
    private void handleDeleteLog(Player player, Land region, AuditLogs log, PaginationMenu.ClickContext context) {
        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            return;
        }

        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        LogManager.deleteLog(log);
        refreshLogs(player, region, context);
    }

    /* Refreshes the logs. */
    private void refreshLogs(Player player, Land region, PaginationMenu.ClickContext context) {
        logs = LogManager.getLogs(region);
        context.instance().setItems(getItems(player, region));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land region) {
        List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < logs.size(); i++) {
            AuditLogs log = logs.get(i);

            Placeholder placeholder = new Placeholder()
                    .add("{region}", region.getName())
                    .add("{index}", i + 1)
                    .add("{log-sentat}", Formatter.getDate(log.getSentAt()))
                    .add("{log-author}", log.getAuthor())
                    .add("{log-message}", wrapMessage(log.getMessage()));

            items.add(MenuButtons.getButton(MENU_KEY, log.isRead() ? 1 : 0, placeholder));
        }

        return items;
    }

    /* Wraps the message. */
    private String wrapMessage(String message) {
        return MenuButtons.wrapMessage(message);
    }
}
