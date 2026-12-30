package me.tayebyassine.homestead.gui.helpers;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Provides access to menu button data and constructs {@link ItemStack} instances from the YAML
 * configuration.
 */
public final class MenuButtons {
    /* Creates a new MenuButtons instance. */
    private MenuButtons() {
    }

    /**
     * Retrieves raw button data for a per-menu button.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @return Raw button data for a per-menu button.
     */
    public static ButtonData getButtonData(String menuKey, String buttonId) {
        final MenusFile menus = Resources.get(ResourceType.Menus);
        String name = menus.getMenuButtonName(menuKey, buttonId);
        List<String> lore = menus.getMenuButtonLore(menuKey, buttonId);
        String type = menus.getMenuButtonType(menuKey, buttonId);

        if (name == null) name = "UNDEFINED";
        if (lore == null) lore = new ArrayList<>();
        if (type == null) type = "BARRIER";

        return new ButtonData(name, lore, type);
    }

    /**
     * Retrieves raw button data for a default button (e.g.
     *
     * @param name Name to look up.
     * @return Raw button data for a default button (e.g.
     */
    public static ButtonData getDefaultButtonData(String name) {
        final MenusFile menus = Resources.get(ResourceType.Menus);
        String btnName = menus.getDefaultButtonName(name);
        List<String> lore = menus.getDefaultButtonLore(name);
        String type = menus.getDefaultButtonType(name);

        if (btnName == null) btnName = "UNDEFINED";
        if (lore == null) lore = new ArrayList<>();
        if (type == null) type = "BARRIER";

        return new ButtonData(btnName, lore, type);
    }

    /**
     * Builds an {@link ItemStack} from raw button data.
     *
     * @param data Raw button data.
     * @return Button.
     */
    public static ItemStack getButton(ButtonData data) {
        return MenuItems.resolveItem(data, data.getOriginalType(), new Placeholder(), null);
    }

    /**
     * Builds an {@link ItemStack} from raw button data with placeholder substitution.
     *
     * @param data Raw button data.
     * @param placeholder Placeholder values to apply.
     * @return Button.
     */
    public static ItemStack getButton(ButtonData data, Placeholder placeholder) {
        return MenuItems.resolveItem(data, data.getOriginalType(), placeholder, null);
    }

    /**
     * Builds an {@link ItemStack} from raw button data with placeholder substitution.
     *
     * @param data Raw button data.
     * @param placeholder Placeholder values to apply.
     * @param playerHead Player head item to use.
     * @return Button.
     */
    public static ItemStack getButton(ButtonData data, Placeholder placeholder, OfflinePlayer playerHead) {
        return MenuItems.resolveItem(data, data.getOriginalType(), placeholder, playerHead);
    }

    /**
     * Builds an {@link ItemStack} from a per-menu button.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @return Button.
     */
    public static ItemStack getButton(String menuKey, String buttonId) {
        return getButton(menuKey, buttonId, new Placeholder(), null);
    }

    /**
     * Builds an {@link ItemStack} from a per-menu button with placeholders.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @param placeholder Placeholder values to apply.
     * @return Button.
     */
    public static ItemStack getButton(String menuKey, String buttonId, Placeholder placeholder) {
        return MenuItems.resolveItem(getButtonData(menuKey, buttonId), null, placeholder, null);
    }

    /**
     * Builds an {@link ItemStack} from a per-menu button with placeholders and player head.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @param placeholder Placeholder values to apply.
     * @param playerHead Player head item to use.
     * @return Button.
     */
    public static ItemStack getButton(String menuKey, String buttonId, Placeholder placeholder, OfflinePlayer playerHead) {
        return MenuItems.resolveItem(getButtonData(menuKey, buttonId), null, placeholder, playerHead);
    }

    /**
     * Builds an {@link ItemStack} from a per-menu button with a player head.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @param playerHead Player head item to use.
     * @return Button.
     */
    public static ItemStack getButton(String menuKey, String buttonId, OfflinePlayer playerHead) {
        return getButton(menuKey, buttonId, new Placeholder(), playerHead);
    }

    /**
     * Builds an {@link ItemStack} from a default button (e.g.
     *
     * @param name Name to look up.
     * @return Default button.
     */
    public static ItemStack getDefaultButton(String name) {
        return MenuItems.resolveItem(getDefaultButtonData(name), null, new Placeholder(), null);
    }

    /**
     * Builds a flag toggle button using a per-menu flag button definition.
     *
     * @param menuKey Identifier of the menu.
     * @param buttonId Identifier of the button.
     * @param flag Name of the flag.
     * @param value Value to store.
     * @return Flag button.
     */
    public static ItemStack getFlagButton(String menuKey, String buttonId, String flag, boolean value) {
        final ButtonData data = getButtonData(menuKey, buttonId);

        final Placeholder placeholder = new Placeholder();

        final Object description = Resources.<LanguageFile>get(ResourceType.Language)
                .getRaw("flags-info." + flag + ".description");

        placeholder.add("{flag}", flag);

        if (description instanceof String s) {
            placeholder.add("{flag-description}", s);
        } else if (description instanceof List<?> list) {
            placeholder.add("{flag-description}",
                    list.stream().map(String::valueOf).collect(Collectors.joining("\n")));
        }

        placeholder.add("{state}", Formatter.getFlagState(value));
        placeholder.add("{flag-allowed}", Formatter.getBoolean(!Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flag)));

        final String type = Resources.<LanguageFile>get(ResourceType.Language).getString("flags-info." + flag + ".type");

        return MenuItems.resolveItem(data, type, placeholder, null);
    }

    /**
     * Builds the back button from default.
     *
     * @return Back button.
     */
    public static ItemStack getBackButton() {
        return getDefaultButton("back");
    }

    /**
     * Builds the previous-page button from default.
     *
     * @return Previous page button.
     */
    public static ItemStack getPreviousPageButton() {
        return getDefaultButton("prev-page");
    }

    /**
     * Builds the next-page button from default.
     *
     * @return Next page button.
     */
    public static ItemStack getNextPageButton() {
        return getDefaultButton("next-page");
    }

    /**
     * Builds the empty-slot filler from default.
     *
     * @return Empty slot.
     */
    public static ItemStack getEmptySlot() {
        return getDefaultButton("empty-slot");
    }

    /**
     * Wraps a message to a fixed line width, inserting newlines at word or color-code boundaries to avoid
     * breaking formatting sequences.
     *
     * @param message Message text.
     * @return Message wrapped to a fixed line width.
     */
    public static String wrapMessage(String message) {
        message = ColorTranslator.preserve(message);

        final int wrapLength = 40;
        final StringBuilder sb = new StringBuilder();
        int lineLength = 0;

        for (int i = 0; i < message.length(); i++) {
            final char c = message.charAt(i);

            if (c == '\n') {
                sb.append(c);
                lineLength = 0;
                continue;
            }

            if (lineLength >= wrapLength && (c == ' ' || c == '&' || c == '\u00A7')) {
                sb.append('\n');
                lineLength = 0;
                if (c == ' ') continue;
            }

            sb.append(c);
            lineLength++;

            if (c == '&' || c == '\u00A7') {
                lineLength--;
            }
        }

        return sb.toString();
    }
}
