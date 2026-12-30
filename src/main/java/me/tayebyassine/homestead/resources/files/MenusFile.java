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
     * @param menuKey Identifier of the menu.
     * @return Title for the given menu key.
     */
    public String getMenuTitle(String menuKey) {
        return getString("menus." + menuKey + ".title", menuKey);
    }

    /**
     * Returns the display name for a per-menu button.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @return Display name for a per-menu button.
     */
    public String getMenuButtonName(String menuKey, String buttonId) {
        return getString("menus." + menuKey + ".buttons." + buttonId + ".name", "UNDEFINED");
    }

    /**
     * Returns the lore lines for a per-menu button.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @return Lore lines for a per-menu button.
     */
    public List<String> getMenuButtonLore(String menuKey, String buttonId) {
        return getStringList("menus." + menuKey + ".buttons." + buttonId + ".lore");
    }

    /**
     * Returns the material type string for a per-menu button.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @return Material type string for a per-menu button.
     */
    public String getMenuButtonType(String menuKey, String buttonId) {
        return getString("menus." + menuKey + ".buttons." + buttonId + ".type", "BARRIER");
    }

    /**
     * Returns the title for a text input prompt.
     *
     * @param inputKey Identifier of the input prompt.
     * @return Title for the text input prompt.
     */
    public String getTextInputTitle(String inputKey) {
        return getString("text-input." + inputKey + ".title", "");
    }

    /**
     * Returns the description for a text input prompt.
     *
     * @param inputKey Identifier of the input prompt.
     * @return Description for the text input prompt.
     */
    public String getTextInputDescription(String inputKey) {
        return getString("text-input." + inputKey + ".description", "");
    }

    /**
     * Returns the display name for a named default button (e.g.
     *
     * @param name Name to look up.
     * @return Display name for a named default button (e.g.
     */
    public String getDefaultButtonName(String name) {
        return getString("defaults." + name + ".name", "UNDEFINED");
    }

    /**
     * Returns the lore lines for a named default button.
     *
     * @param name Name to look up.
     * @return Lore lines for a named default button.
     */
    public List<String> getDefaultButtonLore(String name) {
        return getStringList("defaults." + name + ".lore");
    }

    /**
     * Returns the material type string for a named default button.
     *
     * @param name Name to look up.
     * @return Material type string for a named default button.
     */
    public String getDefaultButtonType(String name) {
        return getString("defaults." + name + ".type", "BARRIER");
    }

    /**
     * Checks whether a menu section exists for the given key.
     *
     * @param menuKey Identifier of the menu.
     * @return Whether a menu section exists for the given key.
     */
    public boolean hasMenu(String menuKey) {
        return getConfig().isConfigurationSection("menus." + menuKey);
    }

    /**
     * Returns all menu keys defined in the {@code menus} section.
     *
     * @return All menu keys defined in the {@code menus} section.
     */
    public List<String> getMenuKeys() {
        if (!getConfig().isConfigurationSection("menus")) {
            return Collections.emptyList();
        }

        return new ArrayList<>(
                getConfig().getConfigurationSection("menus").getKeys(false));
    }
}
