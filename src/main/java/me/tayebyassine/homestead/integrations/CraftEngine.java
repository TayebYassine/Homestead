package me.tayebyassine.homestead.integrations;

import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.items.ItemUtility;
import me.tayebyassine.homestead.util.minecraft.plugins.IntegrationUtility;
import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.bukkit.item.BukkitItemDefinition;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/* Integration with CraftEngine. */
public class CraftEngine {

    /* Returns the CraftEngine item. */
    public static ItemStack getCEItem(String itemId, String displayname, List<String> lore, Placeholder placeholder) {
        if (isAvailable()) {
            BukkitItemDefinition definition = CraftEngineItems.byId(itemId);

            ItemStack item = definition != null ? definition.buildBukkitItem().clone() : new ItemStack(Material.BARRIER);

            return ItemUtility.applyMetadata(item, displayname, lore, placeholder);
        }
        return ItemUtility.applyMetadata(new ItemStack(Material.BARRIER), displayname, lore, placeholder);
    }

    /* Checks whether it is available. */
    public static boolean isAvailable() {
        try {
            Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineItems");

            return IntegrationUtility.isEnabled(IntegrationUtility.Integration.CRAFTENGINE);
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
