package me.tayebyassine.homestead.gui.menus.member;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.BanPlayerEvent;
import me.tayebyassine.homestead.api.events.player.BulkUnbanPlayersEvent;
import me.tayebyassine.homestead.api.events.player.UnbanPlayerEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.ChoiceInputMenu;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Ban;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerIdentity;

/**
 * Paginated banned players list for a land.
 */
public final class BannedPlayersMenu {
    private static final String MENU_KEY = "land_banned_players";
    private List<Ban> bannedPlayers;

    /* Creates the banned players menu. */
    public BannedPlayersMenu(Player player, Land land) {
        this.bannedPlayers = BanManager.getBansOfLand(land);

        final PaginationMenu gui = PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new PlayersManagementMenu(player, land))
                .onClick((_player, context) -> handleUnban(player, land, context))
                .build();

        gui.addActionButton(0, MenuButtons.getButton(MENU_KEY, "ban_player"), handleBanPlayer(player, land))
                .addActionButton(2, MenuButtons.getButton(MENU_KEY, "unban_all"), handleUnbanAll(player, land));

        gui.open(player);
    }

    /* Handles the ban player action. */
    private static BiConsumer<Player, InventoryClickEvent> handleBanPlayer(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.players.ban")) {
                Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<Player> candidates = Homestead.getInstance().getOnlinePlayersSync();
            final List<ItemStack> options = new ArrayList<>();

            for (Player candidate : candidates) {
                options.add(MenuButtons.getButton(MENU_KEY, "ban_target",
                        new Placeholder().add("{playername}", candidate.getName()), candidate));
            }

            if (options.isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.no_players_available");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            ChoiceInputMenu.builder(player)
                    .input("ban_player")
                    .options(options)
                    .onChoose((p, index) -> {
                        if (LandManager.findLand(land.getUniqueId()) == null) return;
                        if (index < 0 || index >= candidates.size()) return;

                        final OfflinePlayer targetPlayer = candidates.get(index);

                        if (!validateBan(player, land, targetPlayer)) {
                            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                            Homestead.getInstance().runSyncTask(() -> new BannedPlayersMenu(player, land));
                            return;
                        }

                        final String reason = Resources.<LanguageFile>get(ResourceType.Language).getDefaultBanReason();

                        final BanPlayerEvent banEvent = new BanPlayerEvent(land, targetPlayer, reason);
                        Homestead.callEvent(banEvent);
                        if (banEvent.isCancelled()) return;

                        BanManager.banPlayer(land, targetPlayer, reason);
                        if (MemberManager.isMemberOfLand(land, targetPlayer))
                            MemberManager.removeMemberFromLand(targetPlayer, land);
                        if (InviteManager.isInvited(land, targetPlayer))
                            InviteManager.deleteInvitesOfPlayer(land, targetPlayer);

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(land, player, LogManager.PredefinedLog.BAN_PLAYER, targetPlayer.getName());

                        Homestead.getInstance().runSyncTask(() -> new BannedPlayersMenu(player, land));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new BannedPlayersMenu(player, land)))
                    .build();
        };
    }

    /* Handles the unban all action. */
    private static BiConsumer<Player, InventoryClickEvent> handleUnbanAll(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.players.unban")) {
                Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNBAN_PLAYERS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final int bannedCount = BanManager.getBansOfLand(land).size();
            if (bannedCount == 0) {
                Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.no_bans_to_purge");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            BanManager.unbanAllPlayers(land);

            LogManager.addLog(land, player, LogManager.PredefinedLog.PURGE_BANS);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.callEvent(new BulkUnbanPlayersEvent(land));

            Homestead.getInstance().runSyncTask(() -> new BannedPlayersMenu(player, land));
        };
    }

    /* Validates the ban. */
    private static boolean validateBan(Player player, Land land, OfflinePlayer target) {
        if (target == null) {
            Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.invalid_player_name", "");
            return false;
        }
        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.BAN_PLAYERS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return false;
        }
        if (BanManager.isBanned(land, target)) {
            Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.already_banned", target.getName());
            return false;
        }
        if (land.isOwner(target) || PlayerIdentity.equals(player, target)) {
            Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.cannot_ban_self_or_owner");
            return false;
        }
        final SeRent rent = land.getRent();
        if (rent.hasRenter() && rent.isRenterer(target)) {
            Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.renter_cannot_be_banned", target.getName());
            return false;
        }
        return true;
    }

    /* Handles the unban action. */
    private void handleUnban(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= bannedPlayers.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.players.unban")) {
            Messages.send(player, MenusFile.class, "menus.land_banned_players.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final Ban bannedPlayer = bannedPlayers.get(context.index());
        if (!context.event().isLeftClick()) return;
        if (!BanManager.isBanned(land, bannedPlayer.getPlayer())) return;

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNBAN_PLAYERS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final UnbanPlayerEvent unbanEvent = new UnbanPlayerEvent(land, bannedPlayer.getPlayer());
        Homestead.callEvent(unbanEvent);
        if (unbanEvent.isCancelled()) return;

        BanManager.unbanPlayer(land, bannedPlayer.getPlayer());
        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNBAN_PLAYER, bannedPlayer.getPlayerName());

        bannedPlayers = BanManager.getBansOfLand(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (Ban bannedPlayer : bannedPlayers) {
            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{player}", bannedPlayer.getPlayerName())
                    .add("{ban-date}", Formatter.getDate(bannedPlayer.getBannedAt()))
                    .add("{ban-reason}", wrapMessage(bannedPlayer.getReason()));

            items.add(MenuButtons.getButton(MENU_KEY, "banned_player", placeholder, bannedPlayer.getPlayer()));
        }

        return items;
    }

    /* Wraps the message. */
    private String wrapMessage(String message) {
        return MenuButtons.wrapMessage(message);
    }
}
