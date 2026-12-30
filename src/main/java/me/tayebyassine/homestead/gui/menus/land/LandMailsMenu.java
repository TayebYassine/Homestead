package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Mail;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MailManager;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Formatter;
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
 * Paginated land mail viewer.
 */
public final class LandMailsMenu {
    private static final String MENU_KEY = "land_mails";

    private List<Mail> mails;

    /* Creates the land mails menu. */
    public LandMailsMenu(Player player, Land land) {
        this.mails = MailManager.getMails(land);

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleMailClick(player, land, context))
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

            if (MailManager.getMails(land).isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_mails.messages.no_mails_to_purge");
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_LOGS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            MailManager.markAllAsRead(land);

            Homestead.getInstance().runSyncTask(() -> new LandMailsMenu(player, land));
        };
    }

    /* Handles the delete all action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeleteAll(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.land_mails.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (MailManager.getMails(land).isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_mails.messages.no_mails_to_purge");
                return;
            }

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            MailManager.deleteMailsOfLand(land);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.getInstance().runSyncTask(() -> new LandMailsMenu(player, land));
        };
    }

    /* Handles the mail click action. */
    private void handleMailClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= mails.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_LOGS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final Mail mail = mails.get(context.index());

        if (context.event().isLeftClick()) {
            mail.setRead(true);
            refreshMails(player, land, context);
        } else if (context.event().isRightClick()) {
            handleDeleteMail(player, land, mail, context);
        }
    }

    /* Handles the delete mail action. */
    private void handleDeleteMail(Player player, Land land, Mail mail, PaginationMenu.ClickContext context) {
        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.land_mails.messages.no_permission");
            return;
        }

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        MailManager.deleteMail(mail);
        refreshMails(player, land, context);
    }

    /* Refreshes the mails. */
    private void refreshMails(Player player, Land land, PaginationMenu.ClickContext context) {
        mails = MailManager.getMails(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < mails.size(); i++) {
            final Mail mail = mails.get(i);

            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{index}", i + 1)
                    .add("{mail-sentat}", Formatter.getDate(mail.getSentAt()))
                    .add("{mail-author}", mail.getAuthor())
                    .add("{mail-message}", wrapMessage(mail.getMessage()));

            items.add(MenuButtons.getButton(MENU_KEY, mail.isRead() ? "mail_read" : "mail_unread", placeholder));
        }

        return items;
    }

    /* Wraps the message. */
    private String wrapMessage(String message) {
        return MenuButtons.wrapMessage(message);
    }
}
