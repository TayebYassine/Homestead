package me.tayebyassine.homestead.gui.helpers;

import me.tayebyassine.homestead.integrations.CraftEngine;
import me.tayebyassine.homestead.integrations.ItemsAdder;
import me.tayebyassine.homestead.integrations.NexoMC;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.item.ItemUtility;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;

/**
 * Resolves {@link ButtonData} into concrete {@link ItemStack} instances.
 */
public final class MenuItems {
    private MenuItems() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Resolves a {@link ButtonData} into an {@link ItemStack}.
     *
     * @param data Raw button data.
     * @param typeOverride Type that overrides the detected value.
     * @param placeholder Placeholder values to apply.
     * @param player Target player.
     * @return {@link ButtonData} into an {@link ItemStack}.
     */
    public static ItemStack resolveItem(ButtonData data, String typeOverride,
                                        Placeholder placeholder, OfflinePlayer player) {
        String type = typeOverride != null ? typeOverride : data.getOriginalType();
        if (type == null) type = "BARRIER";

        if (type.startsWith("PLAYERHEAD-")) {
            final String texture = type.split("-", 2)[1];
            if (texture.equalsIgnoreCase("this")) {
                return player != null
                        ? ItemUtility.getPlayerHead(data.getName(), data.getLore(), player.getUniqueId(), placeholder)
                        : ItemUtility.getItem(data.getName(), data.getLore(), Material.BARRIER, placeholder);
            }
            return ItemUtility.getPlayerHead(data.getName(), data.getLore(), texture, placeholder);
        }

        if (type.startsWith("IA-")) {
            final String itemId = type.split("-", 2)[1];
            return ItemsAdder.getIAItem(itemId, data.getName(), data.getLore(), placeholder);
        }

        if (type.startsWith("NEXOMC-") || type.startsWith("NEXO-")) {
            final String itemId = type.split("-", 2)[1];
            return NexoMC.getNexoItem(itemId, data.getName(), data.getLore(), placeholder);
        }

        if (type.startsWith("CE-")) {
            final String itemId = type.split("-", 2)[1];
            return CraftEngine.getCEItem(itemId, data.getName(), data.getLore(), placeholder);
        }

        final Material material = Material.getMaterial(type);
        return ItemUtility.getItem(data.getName(), data.getLore(),
                material != null ? material : Material.BARRIER, placeholder);
    }
}
