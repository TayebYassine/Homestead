package me.tayebyassine.homestead.gui.menus.subsetarea;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerJoinSubsetAreaEvent;
import me.tayebyassine.homestead.api.events.player.PlayerLeftSubsetAreaEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.land.PlayerInfoMenu;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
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
 * Paginated member list for a subset-area.
 */
public final class SubsetAreaMembers {
    private static final String MENU_KEY = "subset_area_members";
    private List<Member> members;

    /* Creates a new SubsetAreaMembers instance. */
    public SubsetAreaMembers(Player player, Land land, SubsetArea subsetArea) {
        this.members = MemberManager.getMembersOfSubsetArea(subsetArea);

        PaginationMenu.builder(MENU_KEY, 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land, subsetArea))
                .fillEmptySlots()
                .goBack((_player, event) -> new SubsetAreaMenu(player, land, subsetArea))
                .onClick((_player, context) -> handleMemberClick(player, land, subsetArea, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, 0), handleAddMember(player, land, subsetArea))
                .build()
                .open(player);
    }

    /* Handles the add member action. */
    private static BiConsumer<Player, InventoryClickEvent> handleAddMember(Player player, Land land, SubsetArea subsetArea) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;

            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }

            if (!player.hasPermission("homestead.actions.lands.subsetareas.players.add")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(6)
                    .validator(msg -> validateAddMember(player, land, subsetArea, msg))
                    .callback((p, input) -> {
                        final OfflinePlayer targetPlayer = Homestead.getInstance().getOfflinePlayerSync(input);

                        if (targetPlayer == null) return;

                        MemberManager.addMemberToSubsetArea(targetPlayer, subsetArea);

                        LogManager.addLog(land, player, LogManager.PredefinedLog.ADD_PLAYER_SUBSETAREA, targetPlayer.getName(), subsetArea.getName());

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        Homestead.callEvent(new PlayerJoinSubsetAreaEvent(subsetArea, targetPlayer));

                        Homestead.getInstance().runSyncTask(() -> new SubsetAreaMembers(player, land, subsetArea));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new SubsetAreaMembers(player, land, subsetArea)))
                    .build();
        };
    }

    /* Validates the member to add. */
    private static boolean validateAddMember(Player player, Land land, SubsetArea subsetArea, String message) {
        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(message);

        if (target == null) {
            Messages.send(player, "commands.trust.invalid_player_name", message);
            return false;
        }
        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            return false;
        }
        if (land.isOwner(target) || PlayerIdentity.equals(player, target)) {
            Messages.send(player, "commands.trust.cannot_target_self");
            return false;
        }
        if (!MemberManager.isMemberOfLand(land, target)) {
            Messages.send(player, "commands.trust.must_be_trusted_for_subset_area");
            return false;
        }
        if (MemberManager.isMemberOfSubsetArea(subsetArea, target)) {
            Messages.send(player, "commands.trust.already_in_subset_area");
            return false;
        }
        return true;
    }

    /* Handles the member click action. */
    private void handleMemberClick(Player player, Land land, SubsetArea subsetArea, PaginationMenu.ClickContext context) {
        if (context.index() >= members.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null || SubsetAreaManager.findSubsetArea(subsetArea.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final Member member = members.get(context.index());

        if (context.event().isShiftClick() && context.event().isRightClick()) {
            new PlayerInfoMenu(player, member.getPlayer(), () -> new SubsetAreaMembers(player, land, subsetArea));

        } else if (context.event().isShiftClick() && context.event().isLeftClick()) {
            handleRemoveMember(player, land, subsetArea, member, context);

        } else if (context.event().isLeftClick()) {
            new SubsetAreaMemberFlags(player, land, subsetArea, member);
        }
    }

    /* Handles the remove member action. */
    private void handleRemoveMember(Player player, Land land, SubsetArea subsetArea, Member member, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())
                || !MemberManager.isMemberOfSubsetArea(subsetArea, member)) {
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.subsetareas.players.remove")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.MANAGE_SUBSETAREAS)) {
            return;
        }

        MemberManager.removeMemberFromSubsetArea(member.getPlayer(), subsetArea);

        LogManager.addLog(land, player, LogManager.PredefinedLog.REMOVE_PLAYER_SUBSETAREA, member.getPlayerName(), subsetArea.getName());

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        Homestead.callEvent(new PlayerLeftSubsetAreaEvent(subsetArea, player));

        members = MemberManager.getMembersOfSubsetArea(subsetArea);
        context.instance().setItems(getItems(player, land, subsetArea));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land, SubsetArea subsetArea) {
        final List<ItemStack> items = new ArrayList<>();

        for (Member member : members) {
            items.add(MenuButtons.getButton(MENU_KEY, 1, new Placeholder()
                            .add("{land}", land.getName())
                            .add("{subsetarea}", subsetArea.getName())
                            .add("{playername}", member.getPlayerName()),
                    member.getPlayer()));
        }

        return items;
    }
}
