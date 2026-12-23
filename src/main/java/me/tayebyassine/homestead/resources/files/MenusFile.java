package me.tayebyassine.homestead.resources.files;

import me.tayebyassine.homestead.resources.ResourceFile;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Typed accessor for the menus YAML configuration file.
 */
public final class MenusFile extends ResourceFile {
    /* Creates a new MenusFile instance. */
    public MenusFile(File file) throws FileNotFoundException {
        super(file);
    }

    /* Returns the raw value at the path. */
    @SuppressWarnings("unchecked")
    public <T> T get(String path) {
        return (T) getRaw(path);
    }

    /**
     * Returns the title for the given menu key.
     *
     * @param menuKey the menu key
     * @return the menu title
     */
    public String getMenuTitle(String menuKey) {
        return getString("menus." + menuKey + ".title", menuKey);
    }

    /**
     * Returns the display name for a per-menu button.
     *
     * @param menuKey the menu key
     * @param buttonId the button id
     * @return the menu button name
     */
    public String getMenuButtonName(String menuKey, int buttonId) {
        return getString("menus." + menuKey + ".buttons." + buttonId + ".name", "UNDEFINED");
    }

    /**
     * Returns the lore lines for a per-menu button.
     *
     * @param menuKey the menu key
     * @param buttonId the button id
     * @return the menu button lore
     */
    public List<String> getMenuButtonLore(String menuKey, int buttonId) {
        return getStringList("menus." + menuKey + ".buttons." + buttonId + ".lore");
    }

    /**
     * Returns the material type string for a per-menu button.
     *
     * @param menuKey the menu key
     * @param buttonId the button id
     * @return the menu button type
     */
    public String getMenuButtonType(String menuKey, int buttonId) {
        return getString("menus." + menuKey + ".buttons." + buttonId + ".type", "BARRIER");
    }

    /**
     * Returns the display name for a named default button (e.g.
     *
     * @param name the name
     * @return the default button name
     */
    public String getDefaultButtonName(String name) {
        return getString("defaults." + name + ".name", "UNDEFINED");
    }

    /**
     * Returns the lore lines for a named default button.
     *
     * @param name the name
     * @return the default button lore
     */
    public List<String> getDefaultButtonLore(String name) {
        return getStringList("defaults." + name + ".lore");
    }

    /**
     * Returns the material type string for a named default button.
     *
     * @param name the name
     * @return the default button type
     */
    public String getDefaultButtonType(String name) {
        return getString("defaults." + name + ".type", "BARRIER");
    }

    /**
     * Checks whether a menu section exists for the given key.
     *
     * @param menuKey the menu key
     * @return the result
     */
    public boolean hasMenu(String menuKey) {
        return getConfig().isConfigurationSection("menus." + menuKey);
    }

    /**
     * Returns all menu keys defined in the {@code menus} section.
     *
     * @return the menu keys
     */
    public List<String> getMenuKeys() {
        if (!getConfig().isConfigurationSection("menus")) {
            return Collections.emptyList();
        }

        return new ArrayList<>(
                getConfig().getConfigurationSection("menus").getKeys(false));
    }
}
