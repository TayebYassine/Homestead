package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Typed accessor for {@code limits.yml}.
 */
public final class LimitsFile extends ResourceFile {

    /* Creates a new LimitsFile instance. */
    public LimitsFile(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Returns the limit resolution method used by the plugin.
     *
     * @return Limit resolution method used by the plugin.
     */
    public String getLimitsMethod() {
        return getString("limits.method", "static");
    }

    /**
     * A player-specific limit override, or {@code null} if the player has no override for this limit.
     *
     * @param playerName Name of the player.
     * @param limitKey Identifier of the limit.
     * @return Player limit.
     */
    public Object getPlayerLimit(String playerName, String limitKey) {
        return getRaw("player-limits." + playerName + "." + limitKey);
    }

    /**
     * A static limit value for op or non-op players.
     *
     * @param isOp {@code true} if the player is an operator.
     * @param limitKey Identifier of the limit.
     * @return Static limit.
     */
    public Object getStaticLimit(boolean isOp, String limitKey) {
        final String opKey = isOp ? "op" : "non-op";
        return getRaw("limits.static." + opKey + "." + limitKey);
    }

    /**
     * A group-based limit value.
     *
     * @param group Target group.
     * @param limitKey Identifier of the limit.
     * @return Group limit.
     */
    public Object getGroupLimit(String group, String limitKey) {
        return getRaw("limits.groups." + group + "." + limitKey);
    }

    /**
     * Returns the ordered list of permission-group priority keys.
     *
     * @return Ordered list of permission-group priority keys.
     */
    public List<String> getPermissionsPriority() {
        return getStringList("limits.permissions-priority");
    }

    /**
     * Returns the set of permission group keys defined in the config.
     *
     * @return Set of permission group keys defined in the config.
     */
    public Set<String> getPermissionGroupKeys() {
        if (getConfig().isConfigurationSection("limits.permissions")) {
            return Objects.requireNonNull(getConfig().getConfigurationSection("limits.permissions"))
                    .getKeys(false);
        }
        return Set.of();
    }

    /**
     * A permission-based limit value for a specific group.
     *
     * @param group Target group.
     * @param limitKey Identifier of the limit.
     * @return Permission limit.
     */
    public Object getPermissionLimit(String group, String limitKey) {
        return getRaw("limits.permissions." + group + "." + limitKey);
    }
}
