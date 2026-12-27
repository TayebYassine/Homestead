package me.tayebyassine.homestead.utility.item;

import dev.lone.itemsadder.api.CustomStack;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/* Helpers for items. */
public final class ItemUtility {
    private ItemUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Builds the lore. */
    @Nullable
    private static List<String> buildLore(List<String> lore) {
        if (lore == null) return null;
        final List<String> result = new ArrayList<>();
        for (String entry : lore) {
            for (String line : entry.split("\\n")) {
                if (!line.contains("&")) line = "&f" + line;
                result.add(ColorTranslator.translate(line));
            }
        }
        return result;
    }

    /* Applies the item meta. */
    private static void applyMeta(ItemStack item, String displayName, List<String> lore) {
        final ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.setDisplayName(ColorTranslator.translate(displayName));
        final List<String> built = buildLore(lore);
        if (built != null) meta.setLore(built);
        item.setItemMeta(meta);
    }

    /* Applies the placeholders. */
    @Nullable
    private static List<String> applyPlaceholders(List<String> lore, Placeholder placeholder) {
        if (lore == null) return null;
        final List<String> copy = new ArrayList<>(lore);
        copy.replaceAll(line -> Formatter.applyPlaceholders(line, placeholder));
        return copy;
    }

    /* Applies metadata to the item. */
    public static ItemStack applyMetadata(ItemStack item, String displayName, List<String> lore) {
        applyMeta(item, displayName, lore);
        return item;
    }

    /* Applies metadata to the item. */
    public static ItemStack applyMetadata(ItemStack item, String displayName, List<String> lore,
                                          Placeholder placeholder) {
        return applyMetadata(
                item,
                Formatter.applyPlaceholders(displayName, placeholder),
                applyPlaceholders(lore, placeholder)
        );
    }

    /* Returns the item. */
    public static ItemStack getItem(ButtonData data) {
        return getItem(data.getName(), data.getLore(), data.getType());
    }

    /* Returns the item. */
    public static ItemStack getItem(ButtonData data, Placeholder placeholder) {
        return getItem(data.getName(), data.getLore(), data.getType(), placeholder);
    }

    /* Returns the item. */
    public static ItemStack getItem(String displayName, List<String> lore, Material material) {
        if (material == null) material = Material.BARRIER;
        final ItemStack item = new ItemStack(material);
        applyMeta(item, displayName, lore);
        return item;
    }

    /* Returns the item. */
    public static ItemStack getItem(String displayName, List<String> lore, CustomStack stack) {
        final ItemStack item = stack.getItemStack().clone();
        applyMeta(item, displayName, lore);
        return item;
    }

    /* Returns the item. */
    public static ItemStack getItem(String displayName, List<String> lore, Material material,
                                    Placeholder placeholder) {
        return getItem(
                Formatter.applyPlaceholders(displayName, placeholder),
                applyPlaceholders(lore, placeholder),
                material
        );
    }

    /* Returns the player head. */
    public static ItemStack getPlayerHead(OfflinePlayer player) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(player);
            meta.setDisplayName(player.getName() + "'s Head");
            head.setItemMeta(meta);
        }
        return head;
    }

    /* Returns the player head. */
    public static ItemStack getPlayerHead(String displayName, List<String> lore, String texture) {
        final ItemStack item;

        if (Homestead.isPaper() || Homestead.isFolia()) {
            item = getCustomHeadTexture(texture);
        } else {
            item = getCustomHeadTextureLegacy(texture);
        }

        if (item.getType() != Material.PLAYER_HEAD) {
            throw new IllegalStateException("Failed to create a valid Player Head!");
        }
        applyMeta(item, displayName, lore);
        return item;
    }

    /* Returns the player head. */
    public static ItemStack getPlayerHead(String displayName, List<String> lore, String texture,
                                          Placeholder placeholder) {
        return getPlayerHead(
                Formatter.applyPlaceholders(displayName, placeholder),
                applyPlaceholders(lore, placeholder),
                texture
        );
    }

    /* Returns the player head. */
    public static ItemStack getPlayerHead(String displayName, List<String> lore, UUID playerId) {
        final ItemStack item = getPlayerHeadById(playerId);
        if (item.getType() != Material.PLAYER_HEAD) {
            throw new IllegalStateException("Failed to create a valid Player Head!");
        }
        applyMeta(item, displayName, lore);
        return item;
    }

    /* Returns the player head. */
    public static ItemStack getPlayerHead(String displayName, List<String> lore, UUID playerId,
                                          Placeholder placeholder) {
        return getPlayerHead(
                Formatter.applyPlaceholders(displayName, placeholder),
                applyPlaceholders(lore, placeholder),
                playerId
        );
    }

    /* Returns the custom head texture. */
    private static ItemStack getCustomHeadTexture(String texture) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setPlayerProfile(getProfile("https://textures.minecraft.net/texture/" + texture));
            head.setItemMeta(meta);
        }
        return head;
    }

    /* Returns the custom head texture legacy. */
    private static ItemStack getCustomHeadTextureLegacy(String texture) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwnerProfile(getProfileLegacy("https://textures.minecraft.net/texture/" + texture));
            head.setItemMeta(meta);
        }
        return head;
    }

    /* Creates a player profile with the texture URL. */
    private static com.destroystokyo.paper.profile.PlayerProfile getProfile(String url) {
        final com.destroystokyo.paper.profile.PlayerProfile profile =
                Bukkit.createProfile(UUID.randomUUID());

        final PlayerTextures textures = profile.getTextures();
        try {
            textures.setSkin(URI.create(url).toURL(), PlayerTextures.SkinModel.CLASSIC);
        } catch (MalformedURLException e) {
            throw new RuntimeException("Invalid texture URL: " + url, e);
        }
        profile.setTextures(textures);
        return profile;
    }

    /* Creates a legacy player profile with the texture URL. */
    private static PlayerProfile getProfileLegacy(String url) {
        final PlayerProfile profile = Bukkit.createPlayerProfile(UUID.randomUUID());
        final PlayerTextures textures = profile.getTextures();
        try {
            textures.setSkin(URI.create(url).toURL());
        } catch (IllegalArgumentException | MalformedURLException e) {
            throw new RuntimeException("Invalid texture URL: " + url, e);
        }
        profile.setTextures(textures);
        return profile;
    }

    /* Returns the player head by ID. */
    private static ItemStack getPlayerHeadById(UUID playerId) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) head.getItemMeta();
        final OfflinePlayer player = Homestead.getInstance().getOfflinePlayerSync(playerId);
        if (player != null && meta != null) {
            meta.setOwningPlayer(player);
            head.setItemMeta(meta);
        }
        return head;
    }
}