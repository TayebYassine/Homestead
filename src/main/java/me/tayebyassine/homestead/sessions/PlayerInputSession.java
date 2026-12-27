package me.tayebyassine.homestead.sessions;

import com.google.common.base.Function;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A session that waits for a player to type text input in chat. Sessions are created via the
 * {@link Builder} and automatically register as a Bukkit {@link Listener} to intercept the next chat
 * message.
 */
public final class PlayerInputSession implements Listener {

    public static final Map<UUID, PlayerInputSession> SESSIONS = new ConcurrentHashMap<>();

    private final Homestead plugin;
    private final Player player;
    private final BiConsumer<Player, String> callback;
    private final Function<String, Boolean> validator;
    private final BooleanSupplier requirement;
    private final Consumer<Player> onCancel;
    private final int promptId;
    private final Placeholder promptPlaceholder;
    private final TaskHandle repeatTask;
    private final TaskHandle timeoutTask;
    private final String inputType;
    private boolean titleSent = false;

    /* Creates a new PlayerInputSession instance. */
    private PlayerInputSession(Builder builder) {
        this.plugin = builder.plugin;
        this.player = builder.player;
        this.callback = builder.callback;
        this.validator = builder.validator;
        this.requirement = builder.requirement;
        this.onCancel = builder.onCancel;
        this.promptId = builder.promptId;
        this.promptPlaceholder = builder.promptPlaceholder;
        this.inputType = getInputType();

        final PlayerInputSession old = SESSIONS.put(player.getUniqueId(), this);
        if (old != null) old.internalDestroy();

        Bukkit.getPluginManager().registerEvents(this, plugin);

        switch (inputType) {
            case "title": {
                final List<String> titleData = Resources.<LanguageFile>get(ResourceType.Language)
                        .getInputPromptTitle(String.valueOf(promptId));

                if (titleData.size() == 2) {
                    final String t1 = titleData.getFirst();
                    final String t2 = titleData.get(1);
                    final int stayTicks = builder.timeoutSeconds * 20;
                    PlatformBridge.get().showTitle(player, Formatter.applyPlaceholders(t1, promptPlaceholder), Formatter.applyPlaceholders(t2, promptPlaceholder), 10, stayTicks, 20);
                    this.titleSent = true;
                }
                break;
            }
            case "chat": {
                final String text = Resources.<LanguageFile>get(ResourceType.Language)
                        .getInputPromptChat(String.valueOf(promptId));
                PlatformBridge.get().sendMessage(player, Formatter.applyPlaceholders(text, promptPlaceholder));
                break;
            }
        }

        this.repeatTask = plugin.runAsyncTimerTask(() -> {
            if (inputType.equals("actionbar")) {
                final String text = Resources.<LanguageFile>get(ResourceType.Language)
                        .getInputPromptActionbar(String.valueOf(promptId));
                PlatformBridge.get().sendActionBar(player, Formatter.applyPlaceholders(text, promptPlaceholder));
            }
        }, 1);

        this.timeoutTask = plugin.runAsyncTaskLater(this::internalDestroy, builder.timeoutSeconds);
    }

    /**
     * Checks whether the given player is currently waiting for input.
     *
     * @param player Player to check.
     * @return Whether the given player is currently waiting for input.
     */
    public static boolean isWaitingForInput(Player player) {
        return SESSIONS.containsKey(player.getUniqueId());
    }

    /**
     * Creates a new builder for a player input session.
     *
     * @param plugin Plugin that submits the metrics.
     * @param player Target player.
     * @return New builder for a player input session.
     */
    public static Builder builder(Homestead plugin, Player player) {
        return new Builder(plugin, player);
    }

    /* Cleans up the input session. */
    private void internalDestroy() {
        SESSIONS.remove(player.getUniqueId(), this);
        HandlerList.unregisterAll(this);
        if (repeatTask != null) repeatTask.cancel();
        if (timeoutTask != null) timeoutTask.cancel();

        if (titleSent) {
            PlatformBridge.get().showTitle(player, "", "", 0, 0, 0);
        }
    }

    /* Returns the input type. */
    private String getInputType() {
        return Resources.<ConfigFile>get(ResourceType.Config).getPlayerInputType();
    }

    /* Handles chat input for the session. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        if (!e.getPlayer().equals(player)) return;
        e.setCancelled(true);

        final String msg = e.getMessage();
        if (msg.equalsIgnoreCase("cancel")) {
            plugin.runSyncTask(() -> {
                if (onCancel != null) onCancel.accept(player);
                internalDestroy();
            });
            return;
        }

        if (validator != null && validator.apply(msg)) {
            plugin.runSyncTask(() -> {
                if (!Database.refusesChanges(player) && requirement.getAsBoolean()) {
                    callback.accept(player, msg);
                }
                internalDestroy();
            });
        }
    }

    /* Handles the command. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (e.getPlayer().equals(player) && SESSIONS.containsKey(player.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /* Ends the session when the player quits. */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (e.getPlayer().equals(player)) {
            internalDestroy();
        }
    }

    /**
     * A builder for constructing {@link PlayerInputSession} instances with a fluent API.
     */
    public static final class Builder {

        private final Homestead plugin;
        private final Player player;
        private BiConsumer<Player, String> callback;
        private Function<String, Boolean> validator;
        private BooleanSupplier requirement = () -> true;
        private Consumer<Player> onCancel;
        private int promptId;
        private Placeholder promptPlaceholder;
        private int timeoutSeconds = 60;

        /* Creates a new builder for Builder. */
        private Builder(Homestead plugin, Player player) {
            this.plugin = plugin;
            this.player = player;
        }

        /**
         * Sets the callback invoked with the player's input.
         *
         * @param callback Callback to invoke.
         * @return Updated builder.
         */
        public Builder callback(BiConsumer<Player, String> callback) {
            this.callback = callback;
            return this;
        }

        /**
         * Sets a validator that filters acceptable input.
         *
         * @param validator Validator to use.
         * @return Updated builder.
         */
        public Builder validator(Function<String, Boolean> validator) {
            this.validator = validator;
            return this;
        }

        /**
         * Sets a condition that is checked again when the player answers.
         *
         * @param requirement Condition to check.
         * @return Updated builder.
         */
        public Builder requires(BooleanSupplier requirement) {
            this.requirement = requirement;
            return this;
        }

        /**
         * Sets a callback invoked when the player types "cancel".
         *
         * @param onCancel Callback to run when the action is cancelled.
         * @return Updated builder.
         */
        public Builder onCancel(Consumer<Player> onCancel) {
            this.onCancel = onCancel;
            return this;
        }

        /**
         * Sets the prompt ID used to look up the display message.
         *
         * @param promptId Identifier of the input prompt.
         * @return Updated builder.
         */
        public Builder prompt(int promptId) {
            this.promptId = promptId;
            return this;
        }

        /**
         * Sets the prompt ID and placeholder values for the display message.
         *
         * @param promptId Identifier of the input prompt.
         * @param promptPlaceholder Placeholder values for the prompt.
         * @return Updated builder.
         */
        public Builder prompt(int promptId, Placeholder promptPlaceholder) {
            this.promptId = promptId;
            this.promptPlaceholder = promptPlaceholder;
            return this;
        }

        /**
         * Sets the timeout in seconds before the session is automatically destroyed.
         *
         * @param seconds Number of seconds.
         * @return Updated builder.
         */
        public Builder timeout(int seconds) {
            this.timeoutSeconds = seconds;
            return this;
        }

        /**
         * Builds the session.
         *
         * @return Newly built session.
         */
        public PlayerInputSession build() {
            if (callback == null) {
                throw new IllegalStateException("Callback must be set");
            }

            return new PlayerInputSession(this);
        }
    }
}
