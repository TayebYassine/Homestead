package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.AuditLog;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Paginated land activity log viewer.
 */
public final class LandLogsMenu {
    private static final String MENU_KEY = "land_logs";

    private List<AuditLog> logs;

    /* Creates the land logs menu. */
    public LandLogsMenu(Player player, Land land) {
        this.logs = LogManager.getLogs(land);

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleLogClick(player, land, context))
                .actionButton(0, MenuButtons.getButton(MENU_KEY, "mark_all_read"), handleMarkAllRead(player, land))
                .actionButton(2, MenuButtons.getButton(MENU_KEY, "purge"), handleDeleteAll(player, land))
                .build()
                .open(player);
    }

    /* Handles the mark all read action. */
    private static BiConsumer<Player, InventoryClickEvent> handleMarkAllRead(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (LogManager.getLogs(land).isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_logs.messages.no_logs_to_purge");
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_LOGS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            LogManager.markAllAsRead(land);


            Homestead.getInstance().runSyncTask(() -> new LandLogsMenu(player, land));
        };
    }

    /* Handles the delete all action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeleteAll(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.land_logs.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (LogManager.getLogs(land).isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_logs.messages.no_logs_to_purge");
                return;
            }

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            LogManager.deleteLogsOfLand(land);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.getInstance().runSyncTask(() -> new LandLogsMenu(player, land));
        };
    }

    /* Handles the log click action. */
    private void handleLogClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= logs.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_LOGS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final AuditLog log = logs.get(context.index());

        if (context.event().isLeftClick()) {
            log.setRead(true);
            refreshLogs(player, land, context);
        } else if (context.event().isRightClick()) {
            handleDeleteLog(player, land, log, context);
        }
    }

    /* Handles the delete log action. */
    private void handleDeleteLog(Player player, Land land, AuditLog log, PaginationMenu.ClickContext context) {
        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.land_logs.messages.no_permission");
            return;
        }

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        LogManager.deleteLog(log);
        refreshLogs(player, land, context);
    }

    /* Refreshes the logs. */
    private void refreshLogs(Player player, Land land, PaginationMenu.ClickContext context) {
        logs = LogManager.getLogs(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < logs.size(); i++) {
            final AuditLog log = logs.get(i);

            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{index}", i + 1)
                    .add("{log-sentat}", Formatter.getDate(log.getSentAt()))
                    .add("{log-author}", log.getAuthor())
                    .add("{log-message}", wrapMessage(log.getMessage()));

            items.add(MenuButtons.getButton(MENU_KEY, log.isRead() ? "log_read" : "log_unread", placeholder));
        }

        return items;
    }

    /* Wraps the message. */
    private String wrapMessage(String message) {
        return MenuButtons.wrapMessage(message);
    }
}
