package me.tayebyassine.homestead.commands;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.operator.HomesteadAdminCommand;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.command.AutoCompleteFilter;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Base class for top-level Bukkit commands that delegate to registered sub-commands.
 */
public abstract class CommandBuilder implements CommandExecutor, TabCompleter {

    public final Homestead plugin = Homestead.getInstance();

    private final String name;
    private final String[] aliases;
    private final Map<String, SubCommandBuilder> subCommands = new HashMap<>();

    private List<String> usages = new ArrayList<>();
    private List<String> permissions = new ArrayList<>();
    private Set<CommandSenderType> allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER, CommandSenderType.CONSOLE);

    /**
     * Creates a command with no aliases.
     */
    public CommandBuilder(String name) {
        this(name, new String[0]);
    }

    /**
     * Creates a command with the given name and aliases.
     */
    public CommandBuilder(String name, String... aliases) {
        this.name = name;
        this.aliases = aliases;
    }

    /**
     * Registers a sub-command and all of its aliases.
     */
    protected void registerSubCommand(SubCommandBuilder subCommand) {
        subCommands.put(subCommand.getName().toLowerCase(), subCommand);

        for (String alias : subCommand.getAliases()) {
            subCommands.put(alias.toLowerCase(), subCommand);
        }
    }

    /**
     * Resolves a sub-command by name or alias, or returns {@code null} if none match.
     */
    protected SubCommandBuilder getSubCommand(String name) {
        return subCommands.get(name.toLowerCase());
    }

    /**
     * Returns a de-duplicated view of all registered sub-commands.
     */
    protected Collection<SubCommandBuilder> getAllSubCommands() {
        return new HashSet<>(subCommands.values());
    }

    /**
     * Returns the sorted names of all registered sub-commands.
     */
    protected List<String> getSubCommandNames() {
        return getAllSubCommands().stream()
                .map(SubCommandBuilder::getName)
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Replaces the permission list with a single permission.
     */
    public CommandBuilder setPermission(String permission) {
        this.permissions = Collections.singletonList(permission);
        return this;
    }

    /**
     * Replaces the permission list.
     */
    public CommandBuilder setPermission(List<String> permissions) {
        this.permissions = new ArrayList<>(permissions);
        return this;
    }

    /**
     * Sets the allowed executor types for this command.
     */
    public CommandBuilder setAllowedCommandSenders(CommandSenderType... types) {
        this.allowedCommandSenders = EnumSet.copyOf(Arrays.asList(types));
        return this;
    }

    /**
     * Restricts this command to players only.
     */
    public CommandBuilder setPlayerOnly() {
        this.allowedCommandSenders = EnumSet.of(CommandSenderType.PLAYER);
        return this;
    }

    /**
     * Restricts this command to the console only.
     */
    public CommandBuilder setConsoleOnly() {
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
     * Executes the command when no (matching) sub-command is provided.
     */
    public abstract boolean onDefaultExecution(CommandSender sender, String[] args);

    /**
     * Provides tab-completion suggestions for the default execution of this command.
     */
    public List<String> onDefaultTabComplete(CommandSender sender, String[] args) {
        return getAllSubCommands().stream()
                .filter(sub -> sub.hasPermission(sender))
                .filter(sub -> sub.isAllowedCommandSender(sender))
                .map(SubCommandBuilder::getName)
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * Checks if the given sender is allowed to execute this command.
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

    /* Handles the command. */
    @Override
    public final boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!hasPermission(sender)) {
            Messages.send(sender, "common.no_permission");
            return true;
        }

        if (!isAllowedCommandSender(sender)) {
            sender.sendMessage("This command can only be used by " + getAllowedCommandSenderDescription() + ".");
            return true;
        }

        // Anything changed before the import, or while exports fail, could be lost. Operators need their commands to fix it.
        if (!(this instanceof HomesteadAdminCommand) && Database.refusesChanges(sender)) {
            return true;
        }

        if (args.length == 0) {
            return onDefaultExecution(sender, args);
        }

        final SubCommandBuilder subCommand = getSubCommand(args[0]);

        if (subCommand == null) {
            return onDefaultExecution(sender, args);
        }

        if (!subCommand.isAllowedCommandSender(sender)) {
            sender.sendMessage("This command can only be used by " + subCommand.getAllowedCommandSenderDescription() + ".");
            return true;
        }

        if (!subCommand.hasPermission(sender)) {
            Messages.send(sender, "common.no_permission");
            return true;
        }

        final String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        return subCommand.onExecution(sender, subArgs);
    }

    /* Returns tab completion options. */
    @Override
    public final List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!hasPermission(sender)) {
            return new ArrayList<>();
        }

        if (args.length == 1) {
            final List<String> suggestions = onDefaultTabComplete(sender, args);
            return AutoCompleteFilter.filter(suggestions, args);
        }

        final SubCommandBuilder subCommand = getSubCommand(args[0]);

        if (subCommand == null || !subCommand.hasPermission(sender)) {
            return new ArrayList<>();
        }

        final String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        final List<String> suggestions = subCommand.onTabComplete(sender, subArgs);
        return AutoCompleteFilter.filter(suggestions, subArgs);
    }

    /**
     * Returns the command name.
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the command aliases.
     */
    public String[] getAliases() {
        return aliases;
    }

    /**
     * Returns the command usages string list.
     */
    public List<String> getUsages() {
        return usages;
    }

    /**
     * Sets the usages string list shown to the player.
     */
    public CommandBuilder setUsages(List<String> usages) {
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
     * Returns {@code true} if this command is restricted to players only.
     */
    public boolean isPlayerOnly() {
        return allowedCommandSenders.equals(EnumSet.of(CommandSenderType.PLAYER));
    }

    /**
     * Returns {@code true} if this command is restricted to the console only.
     */
    public boolean isConsoleOnly() {
        return allowedCommandSenders.equals(EnumSet.of(CommandSenderType.CONSOLE));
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

