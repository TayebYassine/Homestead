package me.tayebyassine.homestead.gui.helpers;

import org.bukkit.Material;

import java.util.List;

/**
 * Holds the raw data for a single menu button: display name, lore lines, and item type.
 */
public final class ButtonData {
    private final String name;
    private final List<String> lore;
    private Material type;
    private String originalType;

    /**
     * Creates a new button data instance.
     *
     * @param name Name of the new instance.
     * @param lore Lore lines.
     * @param type Button type.
     */
    public ButtonData(String name, List<String> lore, String type) {
        this.name = name;
        this.lore = lore;
        this.originalType = type;
        this.type = Material.getMaterial(type);
    }

    /**
     * Returns the display name.
     *
     * @return Display name.
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the lore lines.
     *
     * @return Lore lines.
     */
    public List<String> getLore() {
        return lore;
    }

    /**
     * Returns the raw type string as defined in the YAML.
     *
     * @return Raw type string as defined in the YAML.
     */
    public String getOriginalType() {
        return originalType;
    }

    /**
     * Overrides the original type string and re-resolves the {@link Material}.
     *
     * @param type Button type.
     */
    public void setOriginalType(String type) {
        this.originalType = type;
        this.type = Material.getMaterial(type);
    }

    /**
     * Returns the resolved {@link Material}, or {@link Material#BARRIER} if unresolvable.
     *
     * @return Resolved {@link Material}, or {@link Material#BARRIER} if unresolvable.
     */
    public Material getType() {
        return type != null ? type : Material.BARRIER;
    }
}
