package me.tayebyassine.homestead.integrations;

import dev.lone.itemsadder.api.CustomStack;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.item.ItemUtility;
import me.tayebyassine.homestead.utility.plugin.IntegrationUtility;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/* Integration with ItemsAdder. */
public class ItemsAdder {

    /* Returns the ItemsAdder item. */
    public static ItemStack getIAItem(String itemId, String displayname, List<String> lore, Placeholder placeholder) {
        if (isAvailable()) {
            final CustomStack stack = CustomStack.getInstance(itemId.toLowerCase());

            final ItemStack item = stack != null ? stack.getItemStack().clone() : new ItemStack(Material.BARRIER);

            return ItemUtility.applyMetadata(item, displayname, lore, placeholder);
        }
        return ItemUtility.applyMetadata(new ItemStack(Material.BARRIER), displayname, lore, placeholder);
    }

    /* Checks whether it is available. */
    public static boolean isAvailable() {
        try {
            Class.forName("dev.lone.itemsadder.api.CustomStack");

            return IntegrationUtility.isEnabled(IntegrationUtility.Integration.ITEMSADDER);
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
