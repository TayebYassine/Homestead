package me.tayebyassine.homestead.integrations;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.item.ItemUtility;
import me.tayebyassine.homestead.utility.plugin.IntegrationUtility;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/* Integration with Nexo. */
public final class NexoMC {
    /* Returns the nexo item. */
    public static ItemStack getNexoItem(String itemId) {
        if (isAvailable()) {
            final ItemBuilder builder = NexoItems.itemFromId(itemId);

            return (builder != null) ? builder.build() : new ItemStack(Material.BARRIER);
        }

        return new ItemStack(Material.BARRIER);
    }

    /* Returns the nexo item. */
    public static ItemStack getNexoItem(String itemId, String displayname, List<String> lore) {
        if (isAvailable()) {
            final ItemBuilder builder = NexoItems.itemFromId(itemId);

            final ItemStack item = (builder != null) ? builder.build() : new ItemStack(Material.BARRIER);

            return ItemUtility.applyMetadata(item, displayname, lore);
        }

        return new ItemStack(Material.BARRIER);
    }

    /* Returns the nexo item. */
    public static ItemStack getNexoItem(String itemId, String displayname, List<String> lore, Placeholder placeholder) {
        if (isAvailable()) {
            final ItemBuilder builder = NexoItems.itemFromId(itemId);

            final ItemStack item = (builder != null) ? builder.build() : new ItemStack(Material.BARRIER);

            return ItemUtility.applyMetadata(item, displayname, lore, placeholder);
        }

        return ItemUtility.applyMetadata(new ItemStack(Material.BARRIER), displayname, lore, placeholder);
    }

    /* Checks whether it is available. */
    public static boolean isAvailable() {
        try {
            Class.forName("com.nexomc.nexo.items.ItemBuilder");

            return IntegrationUtility.isEnabled(IntegrationUtility.Integration.NEXO);
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
