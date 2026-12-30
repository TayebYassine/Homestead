package me.tayebyassine.homestead.gui.menus.member;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftLandEvent;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.PlayerInfoMenu;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated list of land members.
 */
public final class TrustedPlayersMenu {
    private static final String MENU_KEY = "land_trusted_players";

    private List<Member> members;

    /* Creates the trusted players menu. */
    public TrustedPlayersMenu(Player player, Land land) {
        this.members = MemberManager.getMembersOfLand(land);

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new PlayersManagementMenu(player, land))
                .onClick((_player, context) -> handleMemberClick(player, land, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "information", new Placeholder()
                        .add("{max-members}", Limits.getLandLimit(land, Limits.LimitType.MEMBERS_PER_LAND))), null)
                .build()
                .open(player);
    }

    /* Handles the member click action. */
    private void handleMemberClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= members.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final Member member = members.get(context.index());

        if (member.getPlayer() == null || !MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) {
            player.closeInventory();
            return;
        }

        if (context.event().isLeftClick()) {
            handleAssignNextGroup(player, land, member, context);
        } else if (context.event().isRightClick()) {
            handleUntrust(player, land, member, context);
        } else if (context.event().isShiftClick() && context.event().isLeftClick()) {
            new PlayerInfoMenu(player, member.getPlayer(), () -> new TrustedPlayersMenu(player, land));
        }
    }

    /* Assigns the member to the next group, ordered by priority, and wraps at the highest group. */
    private void handleAssignNextGroup(Player player, Land land, Member member, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) {
            player.closeInventory();
            return;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.land_trusted_players.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final List<Group> groups = GroupManager.getGroupsOfLand(land);

        if (groups.isEmpty()) {
            Messages.send(player, MenusFile.class, "menus.land_trusted_players.messages.no_groups");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        int currentIndex = -1;

        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).getUniqueId() == member.getGroupId()) {
                currentIndex = i;
                break;
            }
        }

        final int nextIndex = currentIndex < 0 ? 0 : (currentIndex + 1) % groups.size();
        final Group next = groups.get(nextIndex);

        if (member.getGroupId() == next.getUniqueId()) {
            Messages.send(player, MenusFile.class, "menus.land_trusted_players.messages.group_unchanged");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        member.setGroupId(next.getUniqueId());

        Messages.send(player, MenusFile.class, "menus.land_trusted_players.messages.player_assigned_to_group",
                member.getPlayerName(), next.getName());
        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        context.instance().setItems(getItems(player, land));
    }

    /* Handles the untrust action. */
    private void handleUntrust(Player player, Land land, Member member, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.players.untrust")) {
            Messages.send(player, MenusFile.class, "menus.land_trusted_players.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNTRUST_PLAYERS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        MemberManager.removeMemberFromLand(member.getPlayer(), land);

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNTRUST_PLAYER, member.getPlayerName());

        Homestead.callEvent(new PlayerLeftLandEvent(land, player));

        members = MemberManager.getMembersOfLand(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();
        final boolean taxesEnabled = Homestead.VAULT.isEconomyReady()
                && Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled();

        for (Member member : members) {
            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{player}", member.getPlayerName())
                    .add("{group}", member.getGroupName())
                    .add("{joined-at}", Formatter.getDate(member.getJoinedAt()))
                    .add("{taxes-dueon}", taxesEnabled && land.getTaxes() > 0
                            ? Formatter.getRemainingTime(member.getTaxesAt())
                            : Formatter.getNever())
                    .add("{taxes-amount}", Formatter.getBalance(land.getTaxes()));

            items.add(MenuButtons.getButton(MENU_KEY, "member", placeholder, member.getPlayer()));
        }

        return items;
    }
}
