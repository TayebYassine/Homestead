package me.tayebyassine.homestead.gui.menus.member;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.BulkDeleteInvitesEvent;
import me.tayebyassine.homestead.api.events.player.InvitePlayerEvent;
import me.tayebyassine.homestead.api.events.player.PlayerJoinLandEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Invite;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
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
import me.tayebyassine.homestead.managers.LandManager;

/**
 * Paginated invited players list for a land.
 */
public final class InvitedPlayersMenu {
    private static final String MENU_KEY = "land_invited_players";
    private List<Invite> invites;

    /* Creates the invited players menu. */
    public InvitedPlayersMenu(Player player, Land land) {
        this.invites = InviteManager.getInvitesOfLand(land);

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new PlayersManagementMenu(player, land))
                .onClick((_player, context) -> handleInviteClick(player, land, context))
                .actionButton(0, MenuButtons.getButton(MENU_KEY, 0), handleInvitePlayer(player, land))
                .actionButton(2, MenuButtons.getButton(MENU_KEY, 2), handleClearInvites(player, land))
                .build()
                .open(player);
    }

    /* Handles the invite player action. */
    private static BiConsumer<Player, InventoryClickEvent> handleInvitePlayer(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;

            if (!player.hasPermission("homestead.actions.lands.players.trust")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(6)
                    .validator(msg -> validateInvite(player, land, msg))
                    .callback((p, input) -> {
                        final OfflinePlayer targetPlayer = Homestead.getInstance().getOfflinePlayerSync(input);
                        if (targetPlayer == null) return;

                        if (Resources.<LandsFile>get(ResourceType.Lands).isInstantTrustSystemEnabled()) {
                            MemberManager.addMemberToLand(targetPlayer, land);

                            LogManager.addLog(land, targetPlayer, LogManager.PredefinedLog.JOIN_LAND);

                            Homestead.callEvent(new PlayerJoinLandEvent(land, targetPlayer));
                        } else {
                            InviteManager.invitePlayer(land, targetPlayer);

                            LogManager.addLog(land, player, LogManager.PredefinedLog.INVITE_PLAYER, targetPlayer.getName());

                            if (targetPlayer.isOnline()) {
                                Messages.send(player, "commands.trust.invitation_received", land.getName());
                            }

                            Homestead.callEvent(new InvitePlayerEvent(land, targetPlayer));
                        }

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                        Homestead.getInstance().runSyncTask(() -> new InvitedPlayersMenu(player, land));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new InvitedPlayersMenu(player, land)))
                    .build();
        };
    }

    /* Handles the clear invites action. */
    private static BiConsumer<Player, InventoryClickEvent> handleClearInvites(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.TRUST_PLAYERS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (InviteManager.getInvitesOfLand(land).isEmpty()) {
                Messages.send(player, "commands.untrust.no_invites");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            InviteManager.deleteInvitesOfLand(land);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            LogManager.addLog(land, player, LogManager.PredefinedLog.PURGE_INVITES);

            Homestead.callEvent(new BulkDeleteInvitesEvent(land));

            Homestead.getInstance().runSyncTask(() -> new InvitedPlayersMenu(player, land));
        };
    }

    /* Validates the invite. */
    private static boolean validateInvite(Player player, Land land, String message) {
        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(message);

        if (target == null) {
            Messages.send(player, "commands.trust.invalid_player_name", message);
            return false;
        }
        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.TRUST_PLAYERS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return false;
        }
        if (BanManager.isBanned(land, target)) {
            Messages.send(player, "commands.trust.player_banned");
            return false;
        }
        if (MemberManager.isMemberOfLand(land, target)) {
            Messages.send(player, "commands.trust.already_member");
            return false;
        }
        if (InviteManager.isInvited(land, target)) {
            Messages.send(player, "commands.trust.already_invited");
            return false;
        }
        if (land.isOwner(target) || PlayerIdentity.equals(player, target)) {
            Messages.send(player, "commands.trust.cannot_target_self");
            return false;
        }

        final SeRent rent = land.getRent();
        if (rent != null && rent.isRenterer(target)) {
            Messages.send(player, "commands.trust.cannot_trust_renter");
            return false;
        }
        if (Limits.hasReachedLimit(land, Limits.LimitType.MEMBERS_PER_LAND)) {
            Messages.send(player, "commands.trust.member_limit_reached");
            return false;
        }
        return true;
    }

    /* Handles the invite click action. */
    private void handleInviteClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= invites.size()) return;

        final Invite invite = invites.get(context.index());
        if (!context.event().isLeftClick()) return;
        if (!InviteManager.isInvited(land, invite.getPlayer())) return;

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.TRUST_PLAYERS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        InviteManager.deleteInvite(invite.getUniqueId());
        invites = InviteManager.getInvitesOfLand(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (Invite invite : invites) {
            items.add(MenuButtons.getButton(MENU_KEY, 1, new Placeholder()
                    .add("{playername}", invite.getPlayerName())));
        }

        return items;
    }
}
