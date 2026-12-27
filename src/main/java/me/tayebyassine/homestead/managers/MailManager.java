package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Mail;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages {@link Mail} entries.
 */
public final class MailManager {
    private MailManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Sends a new mail to a land.
     *
     * @param land Target land.
     * @param author Name of the author.
     * @param message Message to send.
     * @return New mail to a land.
     */
    public static Mail sendMail(@NotNull Land land, @NotNull String author, @NotNull String message) {
        return sendMail(land.getUniqueId(), author, message);
    }

    /**
     * Sends a new mail to a land.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @param message Message to send.
     * @return New mail to a land.
     */
    public static Mail sendMail(long landId, @NotNull String author, @NotNull String message) {
        final Mail mail = new Mail(landId, author, message);
        Homestead.MAILS_CACHE.putOrUpdate(mail);
        return mail;
    }

    /**
     * Returns an immutable view of every loaded mail.
     *
     * @return Immutable view of every loaded mail.
     */
    public static List<Mail> getAll() {
        return Homestead.MAILS_CACHE.getAll();
    }

    /**
     * Returns the number of mails in the server.
     *
     * @return Number of mails in the server.
     */
    public static int getMailCount() {
        return getAll().size();
    }

    /**
     * Returns the number of mails of a land.
     *
     * @param land Target land.
     * @return Number of mails of a land.
     */
    public static int getMailCount(@NotNull Land land) {
        return getMailCount(land.getUniqueId());
    }

    /**
     * Returns the number of mails of a land.
     *
     * @param landId ID of the land.
     * @return Number of mails of a land.
     */
    public static int getMailCount(long landId) {
        return getMails(landId).size();
    }

    /**
     * Retrieves a mail by its unique ID, or {@code null} if none exists.
     *
     * @param id ID of the mail.
     * @return Mail by its unique ID, or {@code null} if none exists.
     */
    @Nullable
    public static Mail findMail(long id) {
        return Homestead.MAILS_CACHE.get(id);
    }

    /**
     * Returns the mails of a land, sorted newest first.
     *
     * @param land Target land.
     * @return Mails of a land, sorted newest first.
     */
    public static List<Mail> getMails(@NotNull Land land) {
        return getMails(land.getUniqueId());
    }

    /**
     * Returns the mails of a land, sorted newest first.
     *
     * @param landId ID of the land.
     * @return Mails of a land, sorted newest first.
     */
    public static List<Mail> getMails(long landId) {
        return Homestead.MAILS_CACHE.getAll().stream()
                .filter(m -> m.getLandId() == landId)
                .sorted(Comparator.comparingLong(Mail::getSentAt).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Returns the unread mails of a land, sorted newest first.
     *
     * @param land Target land.
     * @return Unread mails of a land, sorted newest first.
     */
    public static List<Mail> getUnreadMails(@NotNull Land land) {
        return getUnreadMails(land.getUniqueId());
    }

    /**
     * Returns the unread mails of a land, sorted newest first.
     *
     * @param landId ID of the land.
     * @return Unread mails of a land, sorted newest first.
     */
    public static List<Mail> getUnreadMails(long landId) {
        return getMails(landId).stream()
                .filter(m -> !m.isRead())
                .collect(Collectors.toList());
    }

    /**
     * Returns the number of unread mails of a land.
     *
     * @param land Target land.
     * @return Number of unread mails of a land.
     */
    public static int getUnreadCount(@NotNull Land land) {
        return getUnreadCount(land.getUniqueId());
    }

    /**
     * Returns the number of unread mails of a land.
     *
     * @param landId ID of the land.
     * @return Number of unread mails of a land.
     */
    public static int getUnreadCount(long landId) {
        return getUnreadMails(landId).size();
    }

    /**
     * Returns the mails of a land from a specific author.
     *
     * @param land Target land.
     * @param author Name of the author.
     * @return Mails of a land from a specific author.
     */
    public static List<Mail> getMailsByAuthor(@NotNull Land land, @NotNull String author) {
        return getMailsByAuthor(land.getUniqueId(), author);
    }

    /**
     * Returns the mails of a land from a specific author.
     *
     * @param landId ID of the land.
     * @param author Name of the author.
     * @return Mails of a land from a specific author.
     */
    public static List<Mail> getMailsByAuthor(long landId, @NotNull String author) {
        return getMails(landId).stream()
                .filter(m -> m.getAuthor().equalsIgnoreCase(author))
                .collect(Collectors.toList());
    }

    /**
     * Marks a mail as read.
     *
     * @param id ID of the mail.
     * @return Whether the message was marked as read.
     */
    public static boolean markAsRead(long id) {
        final Mail mail = findMail(id);
        if (mail == null) return false;
        mail.setRead(true);
        return true;
    }

    /**
     * Marks a mail as unread.
     *
     * @param id ID of the mail.
     * @return Whether the message was marked as unread.
     */
    public static boolean markAsUnread(long id) {
        final Mail mail = findMail(id);
        if (mail == null) return false;
        mail.setRead(false);
        return true;
    }

    /**
     * Marks all mails of a land as read.
     *
     * @param land Target land.
     */
    public static void markAllAsRead(@NotNull Land land) {
        markAllAsRead(land.getUniqueId());
    }

    /**
     * Marks all mails of a land as read.
     *
     * @param landId ID of the land.
     */
    public static void markAllAsRead(long landId) {
        getMails(landId).forEach(m -> m.setRead(true));
    }

    /**
     * Marks all mails of a land as unread.
     *
     * @param land Target land.
     */
    public static void markAllAsUnread(@NotNull Land land) {
        markAllAsUnread(land.getUniqueId());
    }

    /**
     * Marks all mails of a land as unread.
     *
     * @param landId ID of the land.
     */
    public static void markAllAsUnread(long landId) {
        getMails(landId).forEach(m -> m.setRead(false));
    }

    /**
     * Deletes a mail.
     *
     * @param mail Target mail.
     */
    public static void deleteMail(@NotNull Mail mail) {
        deleteMail(mail.getUniqueId());
    }

    /**
     * Deletes a mail.
     *
     * @param id ID of the mail.
     */
    public static void deleteMail(long id) {
        Homestead.MAILS_CACHE.remove(id);
    }

    /**
     * Deletes all mails of a land.
     *
     * @param land Land to remove.
     */
    public static void deleteMailsOfLand(@NotNull Land land) {
        deleteMailsOfLand(land.getUniqueId());
    }

    /**
     * Deletes all mails of a land.
     *
     * @param landId ID of the land.
     */
    public static void deleteMailsOfLand(long landId) {
        for (Mail mail : getMails(landId)) {
            deleteMail(mail.getUniqueId());
        }
    }

    /**
     * Deletes all read mails of a land.
     *
     * @param land Land to remove.
     * @return Number of deleted All read mails of a lands.
     */
    public static int deleteReadMails(@NotNull Land land) {
        return deleteReadMails(land.getUniqueId());
    }

    /**
     * Deletes all read mails of a land.
     *
     * @param landId ID of the land.
     * @return Number of deleted All read mails of a lands.
     */
    public static int deleteReadMails(long landId) {
        final List<Long> toRemove = getMails(landId).stream()
                .filter(Mail::isRead)
                .map(Mail::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteMail(id);
        }
        return toRemove.size();
    }

    /**
     * Deletes every mail in the cache.
     *
     * @return Number of deleted Every mails.
     */
    public static int deleteAllMails() {
        final List<Long> ids = Homestead.MAILS_CACHE.getAll().stream()
                .map(Mail::getUniqueId)
                .toList();

        for (Long id : ids) {
            deleteMail(id);
        }
        return ids.size();
    }

    /**
     * Removes all mails whose land no longer exists.
     *
     * @return Number of removed All mails whose land no longer exists.
     */
    public static int cleanupInvalidMails() {
        final List<Long> toRemove = new ArrayList<>();

        for (Mail mail : Homestead.MAILS_CACHE.getAll()) {
            if (mail.getLand() == null) {
                toRemove.add(mail.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteMail(id);
        }
        return toRemove.size();
    }
}
