package me.tayebyassine.homestead.commands;

import me.tayebyassine.homestead.Homestead;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Base class for every sub-command registered on a {@link CommandBuilder}. Sub-commands are looked up
 * by name or alias (case-insensitive).
 */
public abstract class SubCommandBuilder {

    public final Homestead plugin = Homestead.getInstance();

    private final String name;
    private final String[] aliases;

    private List<String> usages = new ArrayList<>();
    private List<String> permissions = new ArrayList<>();
    private Set<CommandSenderType> allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER);

    /**
     * Creates a sub-command without aliases.
     */
    public SubCommandBuilder(String name) {
        this(name, new String[0]);
    }

    /**
     * Creates a sub-command with the given aliases.
     */
    public SubCommandBuilder(String name, String... aliases) {
        this.name = name.toLowerCase();
        this.aliases = aliases;
    }

    /**
     * Executes this sub-command.
     */
    public abstract boolean onExecution(CommandSender sender, String[] args);

    /**
     * Provides tab-completion suggestions for this sub-command.
     */
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        return new ArrayList<>();
    }

    /**
     * Replaces the permission list with a single permission.
     */
    public SubCommandBuilder setPermission(String permission) {
        this.permissions = Collections.singletonList(permission);
        return this;
    }

    /**
     * Replaces the permission list.
     */
    public SubCommandBuilder setPermission(List<String> permissions) {
        this.permissions = new ArrayList<>(permissions);
        return this;
    }

    /**
     * Convenience helper that builds the standard {@code land} permission set:
     * {@code homestead.commands.land} and {@code homestead.commands.land.<name>}, followed by any
     * extra permissions.
     */
    protected SubCommandBuilder setLandPermission(String... extraPermissions) {
        return setPermission(buildPermissionSet("homestead.commands.land", extraPermissions));
    }

    /**
     * Convenience helper that builds the standard admin permission set:
     * {@code homestead.commands.homesteadadmin} and {@code homestead.commands.homesteadadmin.<name>},
     * followed by any extra permissions.
     */
    protected SubCommandBuilder setAdminPermission(String... extraPermissions) {
        return setPermission(buildPermissionSet("homestead.commands.homesteadadmin", extraPermissions));
    }

    /* Builds the permission set. */
    private List<String> buildPermissionSet(String base, String... extraPermissions) {
        final List<String> permissions = new ArrayList<>(List.of(base, base + "." + name));
        permissions.addAll(Arrays.asList(extraPermissions));
        return permissions;
    }

    /**
     * Sets the allowed executor types for this sub-command.
     */
    public SubCommandBuilder setAllowedCommandSenders(CommandSenderType... types) {
        this.allowedCommandSenders = EnumSet.copyOf(Arrays.asList(types));
        return this;
    }

    /**
     * Restricts this sub-command to players only.
     */
    public SubCommandBuilder setPlayerOnly() {
        this.allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER);
        return this;
    }

    /**
     * Restricts this sub-command to the console only.
     */
    public SubCommandBuilder setConsoleOnly() {
        this.allowedCommandSenders = EnumSet.of(CommandSenderType.CONSOLE);
        return this;
    }

    /**
     * Checks whether the sender holds every required permission.
     */
    public boolean hasPermission(CommandSender sender) {
        if (permissions.isEmpty()) {
            return true;
        }
        return permissions.stream().allMatch(sender::hasPermission);
    }

    /**
     * Checks whether this sub-command matches the given input (name or alias).
     */
    public boolean matches(String input) {
        if (name.equalsIgnoreCase(input)) {
            return true;
        }

        for (String alias : aliases) {
            if (alias.equalsIgnoreCase(input)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Returns the sub-command name.
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the sub-command aliases.
     */
    public String[] getAliases() {
        return aliases;
    }

    /**
     * Returns the sub-command usages string list.
     */
    public List<String> getUsages() {
        return usages;
    }

    /**
     * Returns the sub-command usage by index.
     */
    public String getUsage(int index) {
        return usages.get(index);
    }

    /**
     * Sets the usages string list shown to the player.
     */
    public SubCommandBuilder setUsages(List<String> usages) {
        this.usages = usages;
        return this;
    }

    /**
     * Returns an unmodifiable view of the required permissions.
     */
    public List<String> getPermissions() {
        return Collections.unmodifiableList(permissions);
    }

    /**
     * Returns {@code true} if this sub-command is restricted to players only.
     */
    public boolean isPlayerOnly() {
        return allowedCommandSenders.equals(EnumSet.of(CommandSenderType.PLAYER));
    }

    /**
     * Sets whether this sub-command is restricted to players.
     */
    public SubCommandBuilder setPlayerOnly(boolean playerOnly) {
        if (playerOnly) {
            this.allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER);
        } else {
            this.allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);
        }
        return this;
    }

    /**
     * Returns {@code true} if this sub-command is restricted to the console only.
     */
    public boolean isConsoleOnly() {
        return allowedCommandSenders.equals(EnumSet.of(CommandSenderType.CONSOLE));
    }

    /**
     * Checks if the given sender is allowed to execute this sub-command.
     */
    public boolean isAllowedCommandSender(CommandSender sender) {
        if (sender instanceof Player) {
            return allowedCommandSenders.contains(CommandSenderType.PLAYER);
        }
        return allowedCommandSenders.contains(CommandSenderType.CONSOLE);
    }

    /**
     * Returns a human-readable description of allowed executors.
     */
    public String getAllowedCommandSenderDescription() {
        if (allowedCommandSenders.contains(CommandSenderType.PLAYER) && allowedCommandSenders.contains(CommandSenderType.CONSOLE)) {
            return "players and console";
        } else if (allowedCommandSenders.contains(CommandSenderType.PLAYER)) {
            return "players";
        } else if (allowedCommandSenders.contains(CommandSenderType.CONSOLE)) {
            return "console";
        }
        return "no one";
    }

    /**
     * Returns an unmodifiable view of the allowed executor types.
     */
    public Set<CommandSenderType> getallowedCommandSenders() {
        return Collections.unmodifiableSet(allowedCommandSenders);
    }

    /**
     * Casts the sender to a {@link Player} when possible.
     */
    protected Player asPlayer(CommandSender sender) {
        return sender instanceof Player ? (Player) sender : null;
    }
}

