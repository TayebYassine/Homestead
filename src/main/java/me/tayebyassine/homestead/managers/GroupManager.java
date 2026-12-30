package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages {@link Group} entries.
 */
public final class GroupManager {
    private GroupManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a new group for a land.
     *
     * @param land Target land.
     * @param name Name to use.
     * @param priority Priority value.
     * @return New group for a land.
     */
    public static Group createGroup(@NotNull Land land, @NotNull String name, int priority) {
        return createGroup(land.getUniqueId(), name, priority);
    }

    /**
     * Creates a new group for a land.
     *
     * @param landId ID of the land.
     * @param name Name to use.
     * @param priority Priority value.
     * @return New group for a land.
     */
    public static Group createGroup(long landId, @NotNull String name, int priority) {
        final Group group = new Group(landId, name, priority);
        Homestead.GROUP_CACHE.putOrUpdate(group);
        return group;
    }

    /**
     * Creates a new group for a land with flags.
     *
     * @param landId ID of the land.
     * @param name Name to use.
     * @param priority Priority value.
     * @param playerFlags Player flag bitmask.
     * @param controlFlags Control flag bitmask.
     * @return New group for a land with flags.
     */
    public static Group createGroup(long landId, @NotNull String name, int priority, long playerFlags, long controlFlags) {
        final Group group = new Group(landId, name, priority, playerFlags, controlFlags);
        Homestead.GROUP_CACHE.putOrUpdate(group);
        return group;
    }

    /**
     * Creates the default groups of a new land. A group with more allowed flags gets a higher priority.
     *
     * @param land Target land.
     * @param defaults Default group definitions.
     */
    public static void createDefaultGroups(@NotNull Land land, @NotNull List<LandsFile.DefaultGroup> defaults) {
        final List<LandsFile.DefaultGroup> groups = new ArrayList<>();

        for (LandsFile.DefaultGroup group : defaults) {
            if (!isValidGroupName(group.name())) {
                continue;
            }

            if (isNameUsed(land.getUniqueId(), group.name())) {
                continue;
            }

            final boolean duplicate = groups.stream().anyMatch(g -> g.name().equalsIgnoreCase(group.name()));

            if (!duplicate) {
                groups.add(group);
            }
        }

        groups.sort(Comparator.comparingInt(GroupManager::getFlagCount).reversed());

        for (int i = 0; i < groups.size(); i++) {
            final LandsFile.DefaultGroup group = groups.get(i);
            final int priority = groups.size() - 1 - i;

            createGroup(land.getUniqueId(), group.name(), priority, group.playerFlags(), group.controlFlags());
        }
    }

    /* Counts the allowed flags of a default group. */
    private static int getFlagCount(LandsFile.DefaultGroup group) {
        return Long.bitCount(group.playerFlags()) + Long.bitCount(group.controlFlags());
    }

    /**
     * Returns an immutable view of every loaded group.
     *
     * @return Immutable view of every loaded group.
     */
    public static List<Group> getAll() {
        return Homestead.GROUP_CACHE.getAll();
    }

    /**
     * Returns the number of groups in the server.
     *
     * @return Number of groups in the server.
     */
    public static int getGroupCount() {
        return getAll().size();
    }

    /**
     * Returns the number of groups of a land.
     *
     * @param land Target land.
     * @return Number of groups of a land.
     */
    public static int getGroupCount(@NotNull Land land) {
        return getGroupCount(land.getUniqueId());
    }

    /**
     * Returns the number of groups of a land.
     *
     * @param landId ID of the land.
     * @return Number of groups of a land.
     */
    public static int getGroupCount(long landId) {
        return getGroupsOfLand(landId).size();
    }

    /**
     * Retrieves the group with the exact ID, or {@code null} if none exists.
     *
     * @param id ID of the group.
     * @return Group with the exact ID, or {@code null} if none exists.
     */
    @Nullable
    public static Group findGroup(long id) {
        return Homestead.GROUP_CACHE.get(id);
    }

    /**
     * Retrieves the group with the exact name (case-insensitive) within a land, or {@code null} if none
     * exists.
     *
     * @param land Target land.
     * @param name Name to look up.
     * @return Group with the exact name (case-insensitive) within a land, or {@code null} if none exists.
     */
    @Nullable
    public static Group findGroup(@NotNull Land land, @NotNull String name) {
        return findGroup(land.getUniqueId(), name);
    }

    /**
     * Retrieves the group with the exact name (case-insensitive) within a land, or {@code null} if none
     * exists.
     *
     * @param landId ID of the land.
     * @param name Name to look up.
     * @return Group with the exact name (case-insensitive) within a land, or {@code null} if none exists.
     */
    @Nullable
    public static Group findGroup(long landId, @NotNull String name) {
        for (Group group : getAll()) {
            if (group.getLandId() == landId && group.getName().equalsIgnoreCase(name)) {
                return group;
            }
        }
        return null;
    }

    /**
     * Returns the groups of a land, ordered from the lowest rank to the highest.
     *
     * @param land Target land.
     * @return Groups of a land, ordered from the lowest rank to the highest.
     */
    public static List<Group> getGroupsOfLand(@NotNull Land land) {
        return getGroupsOfLand(land.getUniqueId());
    }

    /**
     * Returns the groups of a land, ordered from the lowest rank to the highest.
     *
     * @param landId ID of the land.
     * @return Groups of a land, ordered from the lowest rank to the highest.
     */
    public static List<Group> getGroupsOfLand(long landId) {
        final List<Group> groups = new ArrayList<>();
        for (Group group : getAll()) {
            if (group.getLandId() == landId) {
                groups.add(group);
            }
        }
        Collections.sort(groups);
        return groups;
    }

    /**
     * Returns the group with the lowest rank of a land, or {@code null} if the land has none.
     *
     * @param land Target land.
     * @return Group with the lowest rank of a land, or {@code null} if the land has none.
     */
    @Nullable
    public static Group getLowestGroup(@NotNull Land land) {
        return getLowestGroup(land.getUniqueId());
    }

    /**
     * Returns the group with the lowest rank of a land, or {@code null} if the land has none.
     *
     * @param landId ID of the land.
     * @return Group with the lowest rank of a land, or {@code null} if the land has none.
     */
    @Nullable
    public static Group getLowestGroup(long landId) {
        final List<Group> groups = getGroupsOfLand(landId);
        return groups.isEmpty() ? null : groups.getFirst();
    }

    /**
     * Returns the group with the highest rank of a land, or {@code null} if the land has none.
     *
     * @param land Target land.
     * @return Group with the highest rank of a land, or {@code null} if the land has none.
     */
    @Nullable
    public static Group getHighestGroup(@NotNull Land land) {
        return getHighestGroup(land.getUniqueId());
    }

    /**
     * Returns the group with the highest rank of a land, or {@code null} if the land has none.
     *
     * @param landId ID of the land.
     * @return Group with the highest rank of a land, or {@code null} if the land has none.
     */
    @Nullable
    public static Group getHighestGroup(long landId) {
        final List<Group> groups = getGroupsOfLand(landId);
        return groups.isEmpty() ? null : groups.getLast();
    }

    /**
     * Returns the group names of a land.
     *
     * @param land Target land.
     * @return Group names of a land.
     */
    public static List<String> getGroupNames(@NotNull Land land) {
        return getGroupNames(land.getUniqueId());
    }

    /**
     * Returns the group names of a land.
     *
     * @param landId ID of the land.
     * @return Group names of a land.
     */
    public static List<String> getGroupNames(long landId) {
        return getGroupsOfLand(landId).stream()
                .map(Group::getName)
                .collect(Collectors.toList());
    }

    /**
     * Checks whether any group in a land already carries the supplied name, ignoring case.
     *
     * @param landId ID of the land.
     * @param name Name to use.
     * @return Whether any group in a land already carries the supplied name, ignoring case.
     */
    public static boolean isNameUsed(long landId, @NotNull String name) {
        return findGroup(landId, name) != null;
    }

    /* Checks whether the group name is valid. */
    public static boolean isValidGroupName(String name) {
        if (name.length() < 2 || name.length() > 16) {
            return false;
        }

        final String regex = "^[a-zA-Z0-9-_]+$";

        return name.matches(regex);
    }

    /**
     * Safely renames a group, ensuring uniqueness within the land.
     *
     * @param group Target group.
     * @param newName New name.
     * @return Whether the rename succeeded.
     */
    public static String renameGroup(@NotNull Group group, @NotNull String newName) {
        String actualName = newName;
        int counter = 1;

        while (isNameUsed(group.getLandId(), actualName) && !actualName.equalsIgnoreCase(group.getName())) {
            actualName = newName + counter;
            counter++;
        }

        group.setName(actualName);
        return actualName;
    }

    /**
     * Permanently deletes the specified group.
     *
     * @param id ID of the group.
     */
    public static void deleteGroup(long id) {
        final Group group = Homestead.GROUP_CACHE.remove(id);

        if (group == null) return;

        final Land land = group.getLand();

        if (land == null) return;

        final Group lowest = getLowestGroup(land);
        final long replacement = lowest == null ? -1L : lowest.getUniqueId();

        for (Member member : MemberManager.getMembersOfLand(land)) {
            if (member.getGroupId() == id) {
                member.setGroupId(replacement);
            }
        }

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(land)) {
            subsetArea.removeGroup(id);
        }
    }

    /**
     * Deletes all groups belonging to a land.
     *
     * @param land Land to remove.
     * @return Number of deleted All groups belongings.
     */
    public static int deleteGroupsOfLand(@NotNull Land land) {
        return deleteGroupsOfLand(land.getUniqueId());
    }

    /**
     * Deletes all groups belonging to a land.
     *
     * @param landId ID of the land.
     * @return Number of deleted All groups belongings.
     */
    public static int deleteGroupsOfLand(long landId) {
        final List<Long> toRemove = getGroupsOfLand(landId).stream()
                .map(Group::getUniqueId)
                .toList();

        for (Long id : toRemove) {
            deleteGroup(id);
        }

        return toRemove.size();
    }

    /**
     * Removes all groups whose land no longer exists.
     *
     * @return Number of removed All groups whose land no longer exists.
     */
    public static int cleanupInvalidGroups() {
        final List<Long> toRemove = new ArrayList<>();

        for (Group group : Homestead.GROUP_CACHE.getAll()) {
            if (group.getLand() == null) {
                toRemove.add(group.getUniqueId());
            }
        }

        for (Long id : toRemove) {
            deleteGroup(id);
        }
        return toRemove.size();
    }
}
