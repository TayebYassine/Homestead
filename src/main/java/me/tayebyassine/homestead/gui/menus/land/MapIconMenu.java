package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import me.tayebyassine.homestead.utility.plugin.MapIcon;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Paginated map icon picker for lands with dynamic map support.
 */
public final class MapIconMenu {
    private static final String MENU_KEY = "map_icon";

    private final List<String> icons;

    /* Creates the map icon menu. */
    public MapIconMenu(Player player, Land land) {
        this.icons = MapIcon.getAllIcons();

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 4)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new MiscellaneousSettingsMenu(player, land))
                .onClick((_player, context) -> handleMapIconClick(player, land, context))
                .build()
                .open(player);
    }

    /* Handles the map icon click action. */
    private void handleMapIconClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= icons.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled()) {
            player.closeInventory();
            return;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.map_icon.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_DYNAMIC_MAP_SETTINGS_CHANGE);

        final String icon = icons.get(context.index());
        land.setMapIcon(icon);

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, land));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();
        final String currentIcon = land.getMapIcon();

        for (String icon : icons) {
            items.add(createIconItem(icon, icon.equals(currentIcon)));
        }

        return items;
    }

    /* Creates the icon item. */
    private ItemStack createIconItem(String icon, boolean isSelected) {
        final ItemStack item = new ItemStack(Material.SUNFLOWER);
        final ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(ColorTranslator.translate("&e" + icon));

            if (isSelected) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }

            item.setItemMeta(meta);
        }

        return item;
    }
}