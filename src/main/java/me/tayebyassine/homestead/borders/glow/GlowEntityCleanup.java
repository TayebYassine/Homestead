package me.tayebyassine.homestead.borders.glow;

import me.tayebyassine.homestead.Homestead;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.Arrays;
import java.util.Collection;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/**
 * Lifecycle helper for the glowing border display entities spawned by {@link ClaimGlowSpawner} and
 * {@link SelectedAreaGlowSpawner}.
 */
public final class GlowEntityCleanup {

    private static final String ENTITY_TAG = "homestead_border_glow";
    private static final String VIEWER_TAG = "homestead_border_viewer";
    private static final String TEAM_PREFIX = "homestead_glow_";

    private static NamespacedKey cachedKey;
    private static NamespacedKey cachedViewerKey;

    private GlowEntityCleanup() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the marker tag key, resolved once on first use so repeated sweeps do not rebuild it for
     * every entity.
     *
     * @return Marker tag key, resolved once on first use so repeated sweeps do not rebuild it for every entity.
     */
    private static NamespacedKey key() {
        if (cachedKey == null) {
            cachedKey = new NamespacedKey(Homestead.getInstance(), ENTITY_TAG);
        }

        return cachedKey;
    }

    /**
     * Returns the viewer tag key, resolved once on first use.
     *
     * @return Viewer tag key, resolved once on first use.
     */
    private static NamespacedKey viewerKey() {
        if (cachedViewerKey == null) {
            cachedViewerKey = new NamespacedKey(Homestead.getInstance(), VIEWER_TAG);
        }

        return cachedViewerKey;
    }

    /**
     * Checks whether an entity is one of the plugin's glowing border markers.
     *
     * @param entity Target entity.
     * @return Whether an entity is one of the plugin's glowing border markers.
     */
    public static boolean isGlowEntity(Entity entity) {
        if (entity == null || Homestead.getInstance() == null) return false;

        return entity.getPersistentDataContainer().has(key(), PersistentDataType.BYTE);
    }

    /**
     * Records which player a marker was spawned for.
     *
     * @param entity Target entity.
     * @param viewerId UUID of the viewer.
     */
    public static void tagViewer(Entity entity, UUID viewerId) {
        if (entity == null || viewerId == null || Homestead.getInstance() == null) return;

        entity.getPersistentDataContainer().set(viewerKey(), PersistentDataType.STRING, viewerId.toString());
    }

    /**
     * Reads the viewer UUID recorded on a marker.
     *
     * @param entity Target entity.
     * @return Viewer UUID recorded on a marker.
     */
    @Nullable
    public static UUID viewerOf(Entity entity) {
        if (entity == null || Homestead.getInstance() == null) return null;

        final String value = entity.getPersistentDataContainer().get(viewerKey(), PersistentDataType.STRING);
        if (value == null) return null;

        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Hides a marker from every online player except its viewer.
     *
     * @param entity Target entity.
     * @param viewerId UUID of the viewer.
     */
    public static void hideFromEveryoneBut(Entity entity, UUID viewerId) {
        if (entity == null || viewerId == null || Homestead.getInstance() == null) return;

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getUniqueId().equals(viewerId)) continue;

            try {
                online.hideEntity(Homestead.getInstance(), entity);
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * Removes every tagged border glow entity from the given collection.
     *
     * @param entities Entities to process.
     * @return Number of removed border glow entities.
     */
    public static int removeTagged(Collection<? extends Entity> entities) {
        return removeMatching(entities, entity -> true);
    }

    /**
     * Removes every tagged border glow entity from the given array.
     *
     * @param entities Entities to process.
     * @return Number of removed border glow entities.
     */
    public static int removeTagged(Entity[] entities) {
        if (entities == null || entities.length == 0) return 0;

        return removeTagged(Arrays.asList(entities));
    }

    /**
     * Sweeps every currently loaded world and removes all leftover border glow entities, regardless of
     * which player they belong to.
     *
     * @return Number of removed items.
     */
    public static int sweepLoadedWorlds() {
        int removed = 0;

        for (World world : Bukkit.getWorlds()) {
            removed += removeTagged(world.getEntities());
        }

        return removed;
    }

    /**
     * Sweeps every currently loaded world and removes only the border glow entities belonging to the given
     * player.
     *
     * @param viewerId UUID of the viewer.
     * @return Number of removed items.
     */
    public static int removeOwnedBy(UUID viewerId) {
        if (viewerId == null || Homestead.getInstance() == null) return 0;

        int removed = 0;

        for (World world : Bukkit.getWorlds()) {
            removed += removeMatching(world.getEntities(), entity -> viewerId.equals(viewerOf(entity)));
        }

        return removed;
    }

    /**
     * Removes tagged entities that satisfy the given predicate.
     *
     * @param entities Entities to process.
     * @param predicate Condition to test.
     * @return Number of removed border glow entities.
     */
    private static int removeMatching(Collection<? extends Entity> entities, Predicate<Entity> predicate) {
        if (entities == null || entities.isEmpty()) return 0;

        int removed = 0;

        for (Entity entity : entities) {
            try {
                if (!isGlowEntity(entity) || !predicate.test(entity)) continue;

                forgetTeamEntry(entity);
                entity.remove();
                removed++;
            } catch (Exception ignored) {
            }
        }

        return removed;
    }

    /**
     * Drops the entity's unique ID from every glow team on the main scoreboard.
     *
     * @param entity Target entity.
     */
    private static void forgetTeamEntry(Entity entity) {
        try {
            final Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            final String entry = entity.getUniqueId().toString();

            for (Team team : scoreboard.getTeams()) {
                if (team.getName().startsWith(TEAM_PREFIX) && team.hasEntry(entry)) {
                    team.removeEntry(entry);
                }
            }
        } catch (Exception ignored) {
        }
    }
}
