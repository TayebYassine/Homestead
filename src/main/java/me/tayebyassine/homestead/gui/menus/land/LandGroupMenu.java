package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.ChoiceInputMenu;
import me.tayebyassine.homestead.gui.input.TextInputMenu;
import me.tayebyassine.homestead.gui.menus.member.BannedPlayersMenu;
import me.tayebyassine.homestead.managers.GroupManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Management menu for a single group of a land.
 */
public final class LandGroupMenu {
    private static final String MENU_KEY = "land_group";

    /* Creates the land group menu. */
    public LandGroupMenu(Player player, Land land, Group group) {
        if (!groupExists(land, group)) return;

        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{group}", group.getName())
                .add("{group-priority}", group.getPriority())
                .add("{group-members}", MemberManager.getMembersOfGroup(land, group).size());

        Menu.builder(MENU_KEY, new Placeholder().add("{group}", group.getName()), 9 * 3)
                .requires(() -> canManage(player, land) && groupExists(land, group))
                .button(10, MenuButtons.getButton(MENU_KEY, "rename_group", placeholder), handleRename(player, land, group))
                .button(11, MenuButtons.getButton(MENU_KEY, "player_flags", placeholder), handlePlayerFlags(player, land, group))
                .button(12, MenuButtons.getButton(MENU_KEY, "control_flags", placeholder), handleControlFlags(player, land, group))
                .button(13, MenuButtons.getButton(MENU_KEY, "priority", placeholder), handlePriority(player, land, group))
                .button(14, MenuButtons.getButton(MENU_KEY, "assign_member", placeholder), handleAssign(player, land, group))
                .button(15, MenuButtons.getButton(MENU_KEY, "unassign_member", placeholder), handleUnassign(player, land, group))
                .button(16, MenuButtons.getButton(MENU_KEY, "delete_group", placeholder), handleDelete(player, land, group))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Checks whether the player can manage groups. */
    private static boolean canManage(Player player, Land land) {
        return LandManager.findLand(land.getUniqueId()) != null
                && (PlayerPermissions.isOperator(player) || land.isOwner(player));
    }

    /* Checks whether the group still exists in the land. */
    private static boolean groupExists(Land land, Group group) {
        return LandManager.findLand(land.getUniqueId()) != null
                && group.getLandId() == land.getUniqueId()
                && GroupManager.findGroup(group.getUniqueId()) == group;
    }

    /* Checks the group and closes the menu when it is gone. */
    private static boolean checkGroup(Player player, Land land, Group group) {
        if (groupExists(land, group)) return true;
        player.closeInventory();
        return false;
    }

    /* Handles the rename action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRename(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("group_rename")
                    .defaultValue(group.getName())
                    .validator(input -> validateRename(land, group, input))
                    .requires(() -> canManage(player, land) && groupExists(land, group))
                    .callback((p, input) -> {
                        final String oldName = group.getName();
                        final String newName = GroupManager.renameGroup(group, input);
                        Messages.send(p, MenusFile.class, "menus.land_group.messages.group_renamed", oldName, newName);
                        PlayerSound.play(p, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> new LandGroupMenu(player, land, group))
                    .build();
        };
    }

    /* Handles the player flags action. */
    private static BiConsumer<Player, InventoryClickEvent> handlePlayerFlags(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }
            new GroupPlayerFlagsMenu(player, land, group);
        };
    }

    /* Handles the control flags action. */
    private static BiConsumer<Player, InventoryClickEvent> handleControlFlags(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }
            new GroupControlFlagsMenu(player, land, group);
        };
    }

    /* Handles the priority action. */
    private static BiConsumer<Player, InventoryClickEvent> handlePriority(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group)) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final int direction = event.isLeftClick() ? 1 : event.isRightClick() ? -1 : 0;
            if (direction == 0) return;

            final List<Group> groups = GroupManager.getGroupsOfLand(land);
            int index = -1;

            for (int i = 0; i < groups.size(); i++) {
                if (groups.get(i).getUniqueId() == group.getUniqueId()) {
                    index = i;
                    break;
                }
            }

            if (index < 0) {
                player.closeInventory();
                return;
            }

            final int targetIndex = index + direction;

            if (targetIndex < 0) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.group_already_lowest_rank");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (targetIndex >= groups.size()) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.group_already_highest_rank");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            groups.remove(index);
            groups.add(targetIndex, group);

            for (int i = 0; i < groups.size(); i++) {
                final Group current = groups.get(i);
                if (current.getPriority() != i) {
                    current.setPriority(i);
                }
            }

            Messages.send(player, MenusFile.class, "menus.land_group.messages.group_priority_updated", group.getName());
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);

            new LandGroupMenu(player, land, group);
        };
    }

    /* Handles the assign member action. */
    private static BiConsumer<Player, InventoryClickEvent> handleAssign(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<Member> candidates = new ArrayList<>();
            final List<ItemStack> options = new ArrayList<>();

            for (Member candidate : MemberManager.getMembersOfLand(land)) {
                if (candidate.getGroupId() == group.getUniqueId()) continue;
                final OfflinePlayer candidatePlayer = candidate.getPlayer();
                if (candidatePlayer == null) continue;

                candidates.add(candidate);
                options.add(MenuButtons.getButton(MENU_KEY, "assign_member_choice",
                        new Placeholder().add("{playername}", candidate.getPlayerName()), candidatePlayer));
            }

            if (options.isEmpty()) {
                player.closeInventory();
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_players_available");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            ChoiceInputMenu.builder(player)
                    .input("assign_member")
                    .options(options)
                    .onChoose((p, index) -> {
                        if (index < 0 || index >= candidates.size()) return;
                        if (!canManage(p, land) || !groupExists(land, group)) return;

                        final Member member = candidates.get(index);

                        if (member == null) return;
                        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) return;
                        if (member.getGroupId() == group.getUniqueId()) return;

                        final OfflinePlayer target = member.getPlayer();
                        if (target == null) return;

                        member.setGroupId(group.getUniqueId());

                        Messages.send(p, MenusFile.class, "menus.land_group.messages.player_assigned_to_group", target.getName(), group.getName());
                        PlayerSound.play(p, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> {
                        if (canManage(player, land) && groupExists(land, group)) {
                            new LandGroupMenu(player, land, group);
                        } else if (LandManager.findLand(land.getUniqueId()) != null) {
                            new LandGroupsMenu(player, land);
                        }
                    })
                    .build();
        };
    }

    /* Handles the unassign member action. */
    private static BiConsumer<Player, InventoryClickEvent> handleUnassign(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final Group lowest = GroupManager.getLowestGroup(land);

            if (lowest == null || lowest.getUniqueId() == group.getUniqueId()) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.cannot_unassign_lowest_group");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<Member> members = MemberManager.getMembersOfGroup(land, group);

            if (members.isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.group_has_no_members");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<ItemStack> options = new ArrayList<>();

            for (Member member : members) {
                final Placeholder placeholder = new Placeholder()
                        .add("{playername}", member.getPlayerName())
                        .add("{group}", group.getName());

                options.add(MenuButtons.getButton(MENU_KEY, "group_member", placeholder, member.getPlayer()));
            }

            player.closeInventory();

            ChoiceInputMenu.builder(player)
                    .options(options)
                    .onChoose((p, index) -> {
                        if (index < 0 || index >= members.size()) return;
                        if (!canManage(p, land) || !groupExists(land, group)) return;

                        final Member member = members.get(index);

                        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) return;
                        if (member.getGroupId() != group.getUniqueId()) return;

                        final Group currentLowest = GroupManager.getLowestGroup(land);

                        if (currentLowest == null || currentLowest.getUniqueId() == group.getUniqueId()) return;
                        if (!MemberManager.moveToLowestGroup(member)) return;

                        Messages.send(p, MenusFile.class, "menus.land_group.messages.player_unassigned_to_lowest_group",
                                member.getPlayerName(), group.getName(), currentLowest.getName());
                        PlayerSound.play(p, PlayerSound.PredefinedSound.SUCCESS);
                    })
                    .returnMenu(() -> {
                        if (canManage(player, land) && groupExists(land, group)) {
                            new LandGroupMenu(player, land, group);
                        } else if (LandManager.findLand(land.getUniqueId()) != null) {
                            new LandGroupsMenu(player, land);
                        }
                    })
                    .build();
        };
    }

    /* Handles the delete action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDelete(Player player, Land land, Group group) {
        return (_player, event) -> {
            if (!checkGroup(player, land, group) || !event.isLeftClick()) return;
            if (!canManage(player, land)) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (GroupManager.getGroupCount(land) <= 1) {
                Messages.send(player, MenusFile.class, "menus.land_group.messages.cannot_delete_only_group");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final String groupName = group.getName();

            GroupManager.deleteGroup(group.getUniqueId());

            Messages.send(player, MenusFile.class, "menus.land_group.messages.group_deleted", groupName);
            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            new LandGroupsMenu(player, land);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land) {
        return (_player, event) -> {
            if (event.isLeftClick()) {
                new LandGroupsMenu(player, land);
            }
        };
    }

    /* Validates a group rename and returns an error message when invalid. */
    private static String validateRename(Land land, Group group, String input) {
        if (!GroupManager.isValidGroupName(input)) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.invalid_group_name");
        }
        if (group.getName().equalsIgnoreCase(input)) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.group_name_unchanged");
        }
        if (GroupManager.isNameUsed(land.getUniqueId(), input)) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.group_name_in_use");
        }
        return null;
    }

    /* Validates a member assignment and returns an error message when invalid. */
    private static String validateAssign(Land land, Group group, String input) {
        final OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(input);

        if (target == null) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.invalid_player_name", input);
        }

        final Member member = MemberManager.getMemberOfLand(land, target);

        if (member == null) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.player_not_member");
        }

        if (member.getGroupId() == group.getUniqueId()) {
            return Messages.get(MenusFile.class, "menus.land_group.messages.player_already_in_group");
        }

        return null;
    }
}
