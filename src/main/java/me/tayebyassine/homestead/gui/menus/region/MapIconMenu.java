package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.plugins.MapIcon;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated map icon picker for regions with dynamic map support.
 */
public final class MapIconMenu {
    private static final String MENU_KEY = "map_icon";

    private final List<String> icons;

    /* Creates the map icon menu. */
    public MapIconMenu(Player player, Land region) {
        this.icons = MapIcon.getAllIcons();

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{region}", region.getName()), 9 * 4)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, region))
                .fillEmptySlots()
                .goBack((_player, event) -> new MiscellaneousSettingsMenu(player, region))
                .onClick((_player, context) -> handleMapIconClick(player, region, context))
                .build()
                .open(player);
    }

    /* Handles the map icon click action. */
    private void handleMapIconClick(Player player, Land region, PaginationMenu.ClickContext context) {
        if (context.index() >= icons.size()) return;

        if (RegionManager.findRegion(region.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled()) {
            player.closeInventory();
            return;
        }

        if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.REGION_DYNAMIC_MAP_SETTINGS_CHANGE)) {
            Cooldown.sendCooldownMessage(player);
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.REGION_DYNAMIC_MAP_SETTINGS_CHANGE);

        String icon = icons.get(context.index());
        region.setMapIcon(icon);

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region));
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land region) {
        List<ItemStack> items = new ArrayList<>();
        String currentIcon = region.getMapIcon();

        for (String icon : icons) {
            items.add(createIconItem(icon, icon.equals(currentIcon)));
        }

        return items;
    }

    /* Creates the icon item. */
    private ItemStack createIconItem(String icon, boolean isSelected) {
        ItemStack item = new ItemStack(Material.SUNFLOWER);
        ItemMeta meta = item.getItemMeta();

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