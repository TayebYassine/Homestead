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
     * @param name the name
     * @param lore the lore
     * @param type the type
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
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the lore lines.
     *
     * @return the lore
     */
    public List<String> getLore() {
        return lore;
    }

    /**
     * Returns the raw type string as defined in the YAML.
     *
     * @return the original type
     */
    public String getOriginalType() {
        return originalType;
    }

    /**
     * Overrides the original type string and re-resolves the {@link Material}.
     *
     * @param type the type
     */
    public void setOriginalType(String type) {
        this.originalType = type;
        this.type = Material.getMaterial(type);
    }

    /**
     * Returns the resolved {@link Material}, or {@link Material#BARRIER} if unresolvable.
     *
     * @return the type
     */
    public Material getType() {
        return type != null ? type : Material.BARRIER;
    }
}
