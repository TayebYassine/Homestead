package me.tayebyassine.homestead.gui.helpers;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;

/**
 * Resolves menu titles from the YAML configuration.
 */
public final class MenuTitles {
    /* Creates a new MenuTitles instance. */
    private MenuTitles() {
    }

    /**
     * Resolves a menu title by its configuration key.
     *
     * @param menuKey Identifier of the menu.
     * @return Title.
     */
    public static String getTitle(String menuKey) {
        return Resources.<MenusFile>get(ResourceType.Menus).getMenuTitle(menuKey);
    }

    /* Returns the title. */
    public static String getTitle(String menuKey, Placeholder placeholder) {
        return Formatter.applyPlaceholders(getTitle(menuKey), placeholder);
    }
}
