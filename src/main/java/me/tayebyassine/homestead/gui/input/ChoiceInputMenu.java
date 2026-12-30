package me.tayebyassine.homestead.gui.input;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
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
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Hopper based choice input menu. The first slot moves to the previous option, the fifth slot moves
 * to the next option, and clicking the center slot selects the shown option.
 */
public final class ChoiceInputMenu implements Listener {
    private final Homestead plugin;
    private final Player player;
    private final Inventory inventory;
    private final List<ItemStack> options;
    private final BiConsumer<Player, Integer> onChoose;
    private final Consumer<Player> onCancel;
    private final Runnable returnMenu;
    private final ItemStack previousItem;
    private final ItemStack nextItem;
    private int cursor = 0;
    private boolean submitted = false;

    /* Creates a new choice input menu. */
    private ChoiceInputMenu(Builder builder) {
        this.plugin = Homestead.getInstance();
        this.player = builder.player;
        this.options = new ArrayList<>(builder.options);
        this.onChoose = builder.onChoose;
        this.onCancel = builder.onCancel;
        this.returnMenu = builder.returnMenu;
        this.previousItem = MenuButtons.getDefaultButton("choice-input.previous");
        this.nextItem = MenuButtons.getDefaultButton("choice-input.next");

        final MenusFile menus = Resources.get(ResourceType.Menus);
        final String configuredTitle = builder.title != null
                ? builder.title
                : menus.getString("defaults.choice-input.title", "Choose an Option");

        this.inventory = Bukkit.createInventory(null, InventoryType.HOPPER, ColorTranslator.translate(configuredTitle));
        this.inventory.setItem(0, previousItem);
        this.inventory.setItem(4, nextItem);

        final ItemStack filler = MenuButtons.getEmptySlot();
        this.inventory.setItem(1, filler);
        this.inventory.setItem(3, filler);

        showCurrentOption();
    }

    /**
     * Creates a new builder for a choice input menu.
     *
     * @param player Target player.
     * @return New builder for a choice input menu.
     */
    public static Builder builder(Player player) {
        return new Builder(player);
    }

    /* Shows the current option in the center slot. */
    private void showCurrentOption() {
        inventory.setItem(2, options.get(cursor).clone());
    }

    /* Opens the menu for the player. */
    private void open() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        player.openInventory(inventory);
        InventoryManager.register(player, this);
    }

    /* Handles clicks in the menu. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player clicker) || !clicker.equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;
        if (InventoryManager.getMenu(player) != this) return;

        event.setCancelled(true);

        if (!InventoryManager.recordAndCheckClick(player)) return;
        if (InventoryManager.isOnCooldown(player)) return;
        InventoryManager.updateCooldown(player);

        final int slot = event.getRawSlot();

        if (slot == 0) {
            cursor = (cursor - 1 + options.size()) % options.size();
            showCurrentOption();
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
            return;
        }

        if (slot == 4) {
            cursor = (cursor + 1) % options.size();
            showCurrentOption();
            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
            return;
        }

        if (slot != 2) return;

        final int chosen = cursor;
        submitted = true;
        player.closeInventory();

        plugin.runPlayerTask(player, () -> {
            if (!player.isOnline()) return;
            if (onChoose != null) onChoose.accept(player, chosen);
            if (returnMenu != null) returnMenu.run();
        });
    }

    /* Prevents dragging items into the menu. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player clicker) || !clicker.equals(player)) return;
        if (!event.getView().getTopInventory().equals(inventory)) return;

        event.setCancelled(true);
    }

    /* Cleans up when the menu closes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player closer) || !closer.equals(player)) return;
        if (!event.getInventory().equals(inventory)) return;

        if (InventoryManager.getMenu(player) != this) {
            HandlerList.unregisterAll(this);
            return;
        }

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
     * Builder for {@link ChoiceInputMenu}.
     */
    public static final class Builder {
        private final Player player;
        private List<ItemStack> options = new ArrayList<>();
        private BiConsumer<Player, Integer> onChoose;
        private Consumer<Player> onCancel;
        private Runnable returnMenu;
        private String title;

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
         * Sets the menu title from a text input prompt in the menus file.
         *
         * @param inputKey Identifier of the input prompt.
         * @return Updated builder.
         */
        public Builder input(String inputKey) {
            return input(inputKey, new Placeholder());
        }

        /**
         * Sets the menu title from a text input prompt with placeholders.
         *
         * @param inputKey Identifier of the input prompt.
         * @param placeholder Placeholder values for the prompt.
         * @return Updated builder.
         */
        public Builder input(String inputKey, Placeholder placeholder) {
            final MenusFile menus = Resources.get(ResourceType.Menus);
            final String configuredTitle = menus.getTextInputTitle(inputKey);

            if (!configuredTitle.isEmpty()) {
                this.title = Formatter.applyPlaceholders(configuredTitle, placeholder);
            }
            return this;
        }

        /**
         * Sets the options shown in the center slot.
         *
         * @param options Option items.
         * @return Updated builder.
         */
        public Builder options(List<ItemStack> options) {
            this.options = options == null ? new ArrayList<>() : new ArrayList<>(options);
            return this;
        }

        /**
         * Sets the callback invoked with the chosen option index.
         *
         * @param onChoose Callback to invoke.
         * @return Updated builder.
         */
        public Builder onChoose(BiConsumer<Player, Integer> onChoose) {
            this.onChoose = onChoose;
            return this;
        }

        /**
         * Sets a callback invoked when the player closes the menu without choosing.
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
        public ChoiceInputMenu build() {
            if (options.isEmpty()) {
                throw new IllegalStateException("At least one option must be set");
            }

            final ChoiceInputMenu menu = new ChoiceInputMenu(this);
            menu.open();
            return menu;
        }
    }
}
