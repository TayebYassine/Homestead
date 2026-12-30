package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import me.tayebyassine.homestead.utility.plugin.MapColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Paginated map color picker for lands with dynamic map support.
 */
public final class MapColorMenu {
    private static final String MENU_KEY = "map_color";
    private static final Map<String, Material> COLOR_TO_GLASS_PANE = new HashMap<>();

    static {
        // Direct matches
        COLOR_TO_GLASS_PANE.put("RED", Material.RED_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("GREEN", Material.GREEN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("BLUE", Material.BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("YELLOW", Material.YELLOW_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("CYAN", Material.CYAN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("MAGENTA", Material.MAGENTA_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("WHITE", Material.WHITE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("GRAY", Material.GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_GRAY", Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("ORANGE", Material.ORANGE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("PINK", Material.PINK_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("PURPLE", Material.PURPLE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("BROWN", Material.BROWN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIME", Material.LIME_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_BLUE", Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("DEFAULT", Material.BARRIER);

        // Similar color mappings
        COLOR_TO_GLASS_PANE.put("DARK_GRAY", Material.GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("GOLD", Material.YELLOW_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("SILVER", Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("NAVY", Material.BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("TEAL", Material.CYAN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("MAROON", Material.RED_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("OLIVE", Material.GREEN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("CRIMSON", Material.RED_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("CORAL", Material.PINK_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("SALMON", Material.PINK_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("TURQUOISE", Material.CYAN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("VIOLET", Material.PURPLE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("INDIGO", Material.PURPLE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LAVENDER", Material.MAGENTA_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("PLUM", Material.PURPLE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("TAN", Material.BROWN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("BEIGE", Material.WHITE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("MINT", Material.LIME_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("SKY_BLUE", Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("SLATE_GRAY", Material.GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("DARK_SLATE_GRAY", Material.GRAY_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("CHOCOLATE", Material.BROWN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("PERU", Material.BROWN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("KHAKI", Material.YELLOW_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("THISTLE", Material.MAGENTA_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("NEON_GREEN", Material.LIME_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("ELECTRIC_BLUE", Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("HOT_PINK", Material.PINK_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("BRIGHT_ORANGE", Material.ORANGE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("NEON_YELLOW", Material.YELLOW_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("NEON_PURPLE", Material.PURPLE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("DARK_RED", Material.RED_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("DARK_GREEN", Material.GREEN_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("DARK_BLUE", Material.BLUE_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_GREEN", Material.LIME_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_PINK", Material.PINK_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_YELLOW", Material.YELLOW_STAINED_GLASS_PANE);
        COLOR_TO_GLASS_PANE.put("LIGHT_CYAN", Material.CYAN_STAINED_GLASS_PANE);
    }

    private final List<MapColorEntry> colorEntries;

    /* Creates the map color menu. */
    public MapColorMenu(Player player, Land land) {
        this.colorEntries = getColorEntries();

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new MiscellaneousSettingsMenu(player, land))
                .onClick((_player, context) -> handleMapColorClick(player, land, context))
                .build()
                .open(player);
    }

    /* Handles the map color click action. */
    private void handleMapColorClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= colorEntries.size()) return;

        if (!context.event().isLeftClick()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.update.map_color")) {
            Messages.send(player, MenusFile.class, "menus.map_color.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.map_color.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE);

        final MapColorEntry entry = colorEntries.get(context.index());
        land.setMapColor(entry.colorValue);

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();
        final int currentColor = land.getMapColor();

        for (MapColorEntry entry : colorEntries) {
            items.add(createColorItem(entry, entry.colorValue == currentColor));
        }

        return items;
    }

    /* Creates the color item. */
    private ItemStack createColorItem(MapColorEntry entry, boolean isSelected) {
        final ItemStack item = new ItemStack(entry.glassPaneMaterial);
        final ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(ColorTranslator.translate(entry.hexCode + entry.displayName));

            if (isSelected) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }

            item.setItemMeta(meta);
        }

        return item;
    }

    /* Returns the color entries. */
    private List<MapColorEntry> getColorEntries() {
        final List<MapColorEntry> entries = new ArrayList<>();

        final String[] orderedNames = {
                "DARK_RED", "RED", "CRIMSON", "MAROON",
                "CORAL", "SALMON", "ORANGE", "BRIGHT_ORANGE", "GOLD",
                "YELLOW", "NEON_YELLOW", "LIGHT_YELLOW", "KHAKI",
                "LIME", "NEON_GREEN", "GREEN", "DARK_GREEN", "LIGHT_GREEN", "MINT", "OLIVE",
                "TEAL", "TURQUOISE", "CYAN", "LIGHT_CYAN",
                "SKY_BLUE", "LIGHT_BLUE", "ELECTRIC_BLUE", "BLUE", "DARK_BLUE", "NAVY",
                "INDIGO", "VIOLET", "PURPLE", "NEON_PURPLE", "PLUM", "LAVENDER", "MAGENTA", "THISTLE",
                "HOT_PINK", "PINK", "LIGHT_PINK",
                "BROWN", "CHOCOLATE", "PERU", "TAN",
                "WHITE", "BEIGE",
                "LIGHT_GRAY", "SILVER",
                "GRAY", "SLATE_GRAY", "DARK_GRAY", "DARK_SLATE_GRAY",
                "DEFAULT"
        };

        for (String colorName : orderedNames) {
            final String lookupName = colorName.toLowerCase().replace("_", "-");
            final int colorValue = MapColor.parseFromString(lookupName);
            final Material glassPane = COLOR_TO_GLASS_PANE.getOrDefault(colorName, Material.BARRIER);
            final String displayName = MapColor.fromInt(colorValue);
            final String hexCode = "&#" + String.format("%06X", colorValue & 0x00FFFFFF);
            entries.add(new MapColorEntry(lookupName, colorValue, glassPane, displayName, hexCode));
        }

        return entries;
    }

    /* Menu entry that describes a map color. */
    private record MapColorEntry(String colorName, int colorValue, Material glassPaneMaterial, String displayName,
                                 String hexCode) {
    }
}