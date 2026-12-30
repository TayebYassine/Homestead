package me.tayebyassine.homestead.gui.input;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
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
    private final BiConsumer<Player, String> callback;
    private final Function<String, String> validator;
    private final BooleanSupplier requirement;
    private final Consumer<Player> onCancel;
    private final Runnable returnMenu;
    private final ItemStack paperItem;
    private final ItemStack validItem;
    private final ItemStack confirmItem;
    private final String menuTitle;
    private AnvilView view;
    private AnvilInventory inventory;
    private ItemStack validationItem;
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

        final String description = builder.description == null ? "" : builder.description;
        final String defaultValue = builder.defaultValue == null ? "" : builder.defaultValue;
        final Placeholder paperPlaceholder = new Placeholder()
                .add("{title}", configuredTitle)
                .add("{description}", description)
                .add("{default}", defaultValue);

        final ItemStack paper = buildDefault("text-input.paper", paperPlaceholder);
        if (!defaultValue.isEmpty()) {
            paper.editMeta(meta -> meta.displayName(Component.text(defaultValue)));
        }
        this.paperItem = paper;
        this.validItem = buildDefault("text-input.valid", new Placeholder());
        this.validationItem = this.validItem;
        this.confirmItem = buildDefault("text-input.confirm", new Placeholder());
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

        final InventoryView opened = player.openAnvil(player.getLocation(), true);
        if (!(opened instanceof AnvilView anvilView)) {
            return;
        }

        this.view = anvilView;
        this.inventory = anvilView.getTopInventory();
        this.validationItem = validItem;

        view.setTitle(ColorTranslator.translate(menuTitle));
        inventory.setItem(0, paperItem);
        inventory.setItem(1, validationItem);
        inventory.setResult(confirmItem);
        resetCost();

        Bukkit.getPluginManager().registerEvents(this, plugin);
        InventoryManager.register(player, this);
        player.updateInventory();
    }

    /* Keeps the anvil cost at zero and the repair amount unchanged. */
    private void resetCost() {
        if (view == null) return;
        view.setRepairCost(0);
        view.setRepairItemCountCost(0);
        view.setMaximumRepairCost(Integer.MAX_VALUE);
    }

    /* Clears the anvil slots so the items never go into the player inventory. */
    private void clearSlots() {
        if (inventory == null) return;
        inventory.setItem(0, null);
        inventory.setItem(1, null);
        inventory.setResult(null);
    }

    /* Returns the text typed in the anvil field. */
    private String getRenameText() {
        final String text = view == null ? null : view.getRenameText();
        return text == null ? "" : text;
    }

    /* Keeps the confirm item in the result slot while the player types. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (view == null) return;
        if (!event.getView().getPlayer().equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        event.setResult(confirmItem);
        resetCost();

        plugin.runPlayerTask(player, () -> {
            if (!player.isOnline()) return;
            if (view == null || InventoryManager.getMenu(player) != this) return;
            inventory.setResult(confirmItem);
            resetCost();
            player.updateInventory();
        });
    }

    /* Handles clicks in the menu. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (view == null) return;
        if (!(event.getWhoClicked() instanceof Player clicker) || !clicker.equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        event.setCancelled(true);

        if (event.getRawSlot() != 2) {
            plugin.runPlayerTask(player, () -> {
                if (!player.isOnline() || view == null) return;
                if (InventoryManager.getMenu(player) != this) return;
                inventory.setResult(confirmItem);
                resetCost();
                player.updateInventory();
            });
            return;
        }

        if (!InventoryManager.recordAndCheckClick(player)) return;
        if (InventoryManager.isOnCooldown(player)) return;
        InventoryManager.updateCooldown(player);

        final String text = getRenameText();

        if (!requirement.getAsBoolean() || Database.refusesChanges(player)) {
            submitted = true;
            clearSlots();
            player.closeInventory();
            return;
        }

        final String error = validator == null ? null : validator.apply(text);

        if (error != null) {
            validationItem = buildErrorItem(error);
            inventory.setItem(1, validationItem);
            inventory.setResult(confirmItem);
            resetCost();
            player.updateInventory();
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        submitted = true;
        clearSlots();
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
        if (inventory == null) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;
        event.setCancelled(true);
    }

    /* Cleans up when the menu closes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (view == null) return;
        if (!(event.getPlayer() instanceof Player closer) || !closer.equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        clearSlots();

        if (InventoryManager.getMenu(player) != this) return;
        InventoryManager.unregister(player);
        HandlerList.unregisterAll(this);
        view = null;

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
        clearSlots();
        if (InventoryManager.getMenu(player) == this) {
            InventoryManager.unregister(player);
        }
        HandlerList.unregisterAll(this);
        view = null;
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
        private String defaultValue;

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
         * Sets the title and description from a text input prompt in the menus file.
         *
         * @param inputKey Identifier of the input prompt.
         * @return Updated builder.
         */
        public Builder input(String inputKey) {
            return input(inputKey, new Placeholder());
        }

        /**
         * Sets the title and description from a text input prompt with placeholders.
         *
         * @param inputKey Identifier of the input prompt.
         * @param placeholder Placeholder values for the prompt.
         * @return Updated builder.
         */
        public Builder input(String inputKey, Placeholder placeholder) {
            final MenusFile menus = Resources.get(ResourceType.Menus);
            final String configuredTitle = menus.getTextInputTitle(inputKey);
            final String configuredDescription = menus.getTextInputDescription(inputKey);

            if (!configuredTitle.isEmpty()) {
                this.title = Formatter.applyPlaceholders(configuredTitle, placeholder);
            }
            if (!configuredDescription.isEmpty()) {
                this.description = Formatter.applyPlaceholders(configuredDescription, placeholder);
            }
            return this;
        }

        /**
         * Sets the default value shown in the input field.
         *
         * @param defaultValue Default input value.
         * @return Updated builder.
         */
        public Builder defaultValue(String defaultValue) {
            this.defaultValue = defaultValue;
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
