package me.tayebyassine.homestead.gui.input;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Anvil based text input menu. The player types text in the anvil field, the second slot shows the
 * validation state, and the third slot confirms the input.
 */
public final class TextInputMenu implements Listener {
    private final Homestead plugin;
    private final Player player;
    private final Inventory inventory;
    private final BiConsumer<Player, String> callback;
    private final Function<String, String> validator;
    private final BooleanSupplier requirement;
    private final Consumer<Player> onCancel;
    private final Runnable returnMenu;
    private final ItemStack paperItem;
    private final ItemStack validItem;
    private final ItemStack confirmItem;
    private final String menuTitle;
    private String lastText = "";
    private boolean errorShown = false;
    private boolean submitted = false;

    /* Creates a new text input menu. */
    private TextInputMenu(Builder builder) {
        this.plugin = Homestead.getInstance();
        this.player = builder.player;
        this.callback = builder.callback;
        this.validator = builder.validator;
        this.requirement = builder.requirement;
        this.onCancel = builder.onCancel;
        this.returnMenu = builder.returnMenu;

        final MenusFile menus = Resources.get(ResourceType.Menus);
        final String configuredTitle = builder.title != null
                ? builder.title
                : menus.getString("defaults.text-input.title", "Text Input");
        this.menuTitle = configuredTitle;
        this.inventory = Bukkit.createInventory(null, InventoryType.ANVIL, ColorTranslator.translate(configuredTitle));

        final String description = builder.description == null ? "" : builder.description;
        final Placeholder paperPlaceholder = new Placeholder()
                .add("{title}", configuredTitle)
                .add("{description}", description);

        this.paperItem = buildDefault("text-input.paper", paperPlaceholder);
        this.validItem = buildDefault("text-input.valid", new Placeholder());
        this.confirmItem = buildDefault("text-input.confirm", new Placeholder());

        this.inventory.setItem(0, paperItem);
        this.inventory.setItem(1, validItem);
        this.inventory.setItem(2, confirmItem);
    }

    /**
     * Creates a new builder for a text input menu.
     *
     * @param player Target player.
     * @return New builder for a text input menu.
     */
    public static Builder builder(Player player) {
        return new Builder(player);
    }

    /* Builds a default item from the menus defaults section. */
    private static ItemStack buildDefault(String name, Placeholder placeholder) {
        final ButtonData data = MenuButtons.getDefaultButtonData(name);
        return MenuButtons.getButton(data, placeholder);
    }

    /* Builds the error validation item. */
    private ItemStack buildErrorItem(String error) {
        final ButtonData data = MenuButtons.getDefaultButtonData("text-input.error");
        final Placeholder placeholder = new Placeholder()
                .add("{error}", error == null ? "" : error)
                .add("{title}", menuTitle);
        return MenuButtons.getButton(data, placeholder);
    }

    /* Opens the menu for the player. */
    private void open() {
        if (!requirement.getAsBoolean()) {
            return;
        }

        Bukkit.getPluginManager().registerEvents(this, plugin);
        player.openInventory(inventory);
        InventoryManager.register(player, this);
    }

    /* Keeps the confirm item in the result slot. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (event.getView().getPlayer() != player) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        final String text = event.getView().getRenameText() == null ? "" : event.getView().getRenameText();

        if (!text.equals(lastText)) {
            lastText = text;
            if (errorShown) {
                errorShown = false;
                inventory.setItem(1, validItem);
            }
        }

        event.setResult(confirmItem);
        event.getView().setRepairCost(0);
        event.getView().setMaximumRepairCost(Integer.MAX_VALUE);
    }

    /* Handles clicks in the menu. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player clicker) || !clicker.equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        event.setCancelled(true);

        if (event.getRawSlot() != 2) return;

        if (!InventoryManager.recordAndCheckClick(player)) return;
        if (InventoryManager.isOnCooldown(player)) return;
        InventoryManager.updateCooldown(player);

        final String text = event.getView() instanceof AnvilView anvilView && anvilView.getRenameText() != null
                ? anvilView.getRenameText()
                : lastText;
        lastText = text;

        if (!requirement.getAsBoolean() || Database.refusesChanges(player)) {
            submitted = true;
            player.closeInventory();
            return;
        }

        final String error = validator == null ? null : validator.apply(text);

        if (error != null) {
            errorShown = true;
            inventory.setItem(1, buildErrorItem(error));
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        submitted = true;
        player.closeInventory();

        plugin.runPlayerTask(player, () -> {
            if (!player.isOnline()) return;
            callback.accept(player, text);
            if (returnMenu != null) returnMenu.run();
        });
    }

    /* Prevents dragging items into the menu. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!event.getView().getTopInventory().equals(inventory)) return;
        event.setCancelled(true);
    }

    /* Cleans up when the menu closes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player closer) || !closer.equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;
        if (InventoryManager.getMenu(player) != this) return;

        InventoryManager.unregister(player);
        HandlerList.unregisterAll(this);

        if (submitted) return;

        plugin.runPlayerTask(player, () -> {
            if (!player.isOnline()) return;
            if (onCancel != null) onCancel.accept(player);
            if (returnMenu != null) returnMenu.run();
        });
    }

    /* Cleans up when the player quits. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!event.getPlayer().equals(player)) return;
        submitted = true;
        if (InventoryManager.getMenu(player) == this) {
            InventoryManager.unregister(player);
        }
        HandlerList.unregisterAll(this);
    }

    /**
     * Builder for {@link TextInputMenu}.
     */
    public static final class Builder {
        private final Player player;
        private BiConsumer<Player, String> callback;
        private Function<String, String> validator;
        private BooleanSupplier requirement = () -> true;
        private Consumer<Player> onCancel;
        private Runnable returnMenu;
        private String title;
        private String description;

        /* Creates a new builder for Builder. */
        private Builder(Player player) {
            this.player = player;
        }

        /**
         * Sets the menu title.
         *
         * @param title Menu title.
         * @return Updated builder.
         */
        public Builder title(String title) {
            this.title = title;
            return this;
        }

        /**
         * Sets the paper description text.
         *
         * @param description Description text.
         * @return Updated builder.
         */
        public Builder description(String description) {
            this.description = description;
            return this;
        }

        /**
         * Sets the paper description lines.
         *
         * @param description Description lines.
         * @return Updated builder.
         */
        public Builder description(List<String> description) {
            this.description = description == null ? null : String.join("\n", description);
            return this;
        }

        /**
         * Sets the title and description from an input prompt in the language file.
         *
         * @param promptId Identifier of the input prompt.
         * @return Updated builder.
         */
        public Builder prompt(int promptId) {
            return prompt(promptId, new Placeholder());
        }

        /**
         * Sets the title and description from an input prompt with placeholders.
         *
         * @param promptId Identifier of the input prompt.
         * @param placeholder Placeholder values for the prompt.
         * @return Updated builder.
         */
        public Builder prompt(int promptId, Placeholder placeholder) {
            final List<String> lines = Resources.<LanguageFile>get(ResourceType.Language)
                    .getInputPromptTitle(String.valueOf(promptId));

            if (!lines.isEmpty()) {
                this.title = Formatter.applyPlaceholders(lines.getFirst(), placeholder);

                if (lines.size() > 1) {
                    this.description = String.join("\n", lines.subList(1, lines.size()).stream()
                            .map(line -> Formatter.applyPlaceholders(line, placeholder))
                            .toList());
                }
            }
            return this;
        }

        /**
         * Sets the validator. It returns an error message when the input is invalid.
         *
         * @param validator Validator to use.
         * @return Updated builder.
         */
        public Builder validator(Function<String, String> validator) {
            this.validator = validator;
            return this;
        }

        /**
         * Sets the callback invoked with the player's valid input.
         *
         * @param callback Callback to invoke.
         * @return Updated builder.
         */
        public Builder callback(BiConsumer<Player, String> callback) {
            this.callback = callback;
            return this;
        }

        /**
         * Sets a condition that is checked when the menu opens and when the input is confirmed.
         *
         * @param requirement Condition to check.
         * @return Updated builder.
         */
        public Builder requires(BooleanSupplier requirement) {
            this.requirement = requirement;
            return this;
        }

        /**
         * Sets a callback invoked when the player closes the menu without confirming.
         *
         * @param onCancel Callback to run when the action is cancelled.
         * @return Updated builder.
         */
        public Builder onCancel(Consumer<Player> onCancel) {
            this.onCancel = onCancel;
            return this;
        }

        /**
         * Sets a menu to open after the menu closes.
         *
         * @param returnMenu Callback that opens the menu to return to.
         * @return Updated builder.
         */
        public Builder returnMenu(Runnable returnMenu) {
            this.returnMenu = returnMenu;
            return this;
        }

        /**
         * Builds and opens the menu.
         *
         * @return Newly built menu.
         */
        public TextInputMenu build() {
            if (callback == null) {
                throw new IllegalStateException("Callback must be set");
            }

            final TextInputMenu menu = new TextInputMenu(this);
            menu.open();
            return menu;
        }
    }
}
