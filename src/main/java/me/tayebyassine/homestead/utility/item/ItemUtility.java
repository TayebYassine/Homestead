package me.tayebyassine.homestead.utility.item;

import dev.lone.itemsadder.api.CustomStack;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.Homestead.MinecraftVersion;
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

    /* Legacy color codes, used to detect color codes while wrapping lore. */
    private static final String STANDARD_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRr";

    /* Color codes that reset the active colors, used while wrapping lore. */
    private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfRr";

    /* Builds the lore. */
    @Nullable
    private static List<String> buildLore(List<String> lore) {
        if (lore == null) return null;
        final List<String> result = new ArrayList<>();

        // Minecraft 26.4 wraps long lore lines on its own, so older servers need the built-in wrapper.
        final boolean wordWrap = MinecraftVersion.isOlderThan(MinecraftVersion.V26_4);

        for (String entry : lore) {
            for (String line : entry.split("\\n")) {
                final List<String> lines = wordWrap ? wrapLine(line, 32) : List.of(line);

                for (String wrapped : lines) {
                    if (!wrapped.contains("&")) wrapped = "&f" + wrapped;
                    result.add(ColorTranslator.translate(wrapped));
                }
            }
        }
        return result;
    }

    /*
     * Wraps one lore line at word boundaries for servers older than Minecraft 26.4.
     * Color codes do not count toward the line width and carry over to the next line.
     */
    private static List<String> wrapLine(String line, int width) {
        final List<String> lines = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        final StringBuilder activeCodes = new StringBuilder();
        int visible = 0;
        int i = 0;

        while (i < line.length()) {
            final String code = readCode(line, i);

            if (code != null) {
                current.append(code);
                trackCodes(activeCodes, code);
                i += code.length();
                continue;
            }

            final char c = line.charAt(i);

            if (c == ' ' && visible > 0 && visible + 1 + wordLength(line, i + 1) > width) {
                lines.add(current.toString());
                current.setLength(0);
                current.append(activeCodes);
                visible = 0;
                i++;
                continue;
            }

            current.append(c);
            visible++;
            i++;
        }

        lines.add(current.toString());
        return lines;
    }

    /* Returns the length of the next word without color codes. */
    private static int wordLength(String line, int start) {
        int length = 0;
        int i = start;

        while (i < line.length()) {
            final String code = readCode(line, i);

            if (code != null) {
                i += code.length();
                continue;
            }

            if (line.charAt(i) == ' ') break;

            length++;
            i++;
        }

        return length;
    }

    /* Reads one legacy color code at the given index, or returns null when there is none. */
    @Nullable
    private static String readCode(String line, int index) {
        final char c = line.charAt(index);

        if (c != '&' && c != '\u00A7') return null;
        if (index + 1 >= line.length()) return null;

        final char selector = line.charAt(index + 1);

        if (selector == '#') {
            if (index + 8 <= line.length() && isHex(line, index + 2, 6)) {
                return line.substring(index, index + 8);
            }
            if (index + 5 <= line.length() && isHex(line, index + 2, 3)) {
                return line.substring(index, index + 5);
            }
            return null;
        }

        if (STANDARD_CODES.indexOf(selector) >= 0) {
            return line.substring(index, index + 2);
        }

        return null;
    }

    /* Checks whether the given range contains only hex digits. */
    private static boolean isHex(String line, int start, int length) {
        for (int i = start; i < start + length; i++) {
            if (Character.digit(line.charAt(i), 16) < 0) return false;
        }
        return true;
    }

    /* Records the active color codes so they carry over to wrapped lines. */
    private static void trackCodes(StringBuilder activeCodes, String code) {
        final char selector = code.charAt(1);

        if (selector == '#' || COLOR_CODES.indexOf(selector) >= 0) {
            activeCodes.setLength(0);
        }

        activeCodes.append(code);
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