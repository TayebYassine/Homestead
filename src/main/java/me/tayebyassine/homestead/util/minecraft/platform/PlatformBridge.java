package me.tayebyassine.homestead.util.minecraft.platform;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/* Common interface for text platforms. */
public final class PlatformBridge {

    private static final IPlatformBridge INSTANCE;
    private static final boolean ADVENTURE_CLASS_PRESENT;

    static {
        ADVENTURE_CLASS_PRESENT = hasAdventureSupport();
        INSTANCE = ADVENTURE_CLASS_PRESENT
                ? new AdventurePlatformBridge()
                : new LegacyPlatformBridge();
    }

    /* Creates a new PlatformBridge instance. */
    private PlatformBridge() {
    }

    /* Checks whether Adventure is available. */
    private static boolean hasAdventureSupport() {
        try {
            Player.class.getMethod("sendMessage", Component.class);
            return true;
        } catch (NoSuchMethodException | NoClassDefFoundError e) {
            return false;
        }
    }

    /* Returns the active platform bridge. */
    public static IPlatformBridge get() {
        return INSTANCE;
    }

    /* Checks whether the Adventure classes are present. */
    public static boolean isAdventureClassPresent() {
        return ADVENTURE_CLASS_PRESENT;
    }
}