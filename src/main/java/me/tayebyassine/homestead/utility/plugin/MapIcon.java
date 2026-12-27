package me.tayebyassine.homestead.utility.plugin;

import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/* Loads and caches map icons. */
public final class MapIcon {
    private static final Map<String, BufferedImage> ICONS = new ConcurrentHashMap<>();
    private static volatile BufferedImage DEFAULT_ICON;

    /* Returns all icons. */
    public static List<String> getAllIcons() {
        return Resources.<ConfigFile>get(ResourceType.Config).getDynamicMapsIconKeys();
    }

    /* Checks whether the icon is valid. */
    public static boolean isValidIcon(String icon) {
        return getAllIcons().contains(icon);
    }

    /* Returns the buffered image for the icon. */
    public static BufferedImage getIconBufferedImage(String icon) {
        if (icon == null) {
            return DEFAULT_ICON;
        }

        return ICONS.getOrDefault(icon, DEFAULT_ICON);
    }

    /* Downloads all map icons. */
    public static void downloadAllIcons() {
        final List<String> allIcons = getAllIcons();
        final int totalIcons = allIcons.size();
        int downloaded = 0;

        Logger.info("Downloading icons... 0% (0 / " + totalIcons + " icons)");

        DEFAULT_ICON = downloadIcon(Resources.<ConfigFile>get(ResourceType.Config).getDynamicMapsIconsDefault());

        for (String icon : getAllIcons()) {
            if (ICONS.containsKey(icon)) {
                continue;
            }

            final String url = Resources.<ConfigFile>get(ResourceType.Config).getDynamicMapsIconValue(icon);

            if (url != null) {
                final BufferedImage bufferedImage = downloadIcon(url);

                if (bufferedImage != null) {
                    ICONS.putIfAbsent(icon, bufferedImage);
                }

                downloaded++;
                Logger.info("Downloading icons... " + (int) ((downloaded / (float) totalIcons) * 100) + "% (" + downloaded + " / " + totalIcons + " icons)");
            }
        }
    }

    /* Downloads the icon. */
    public static BufferedImage downloadIcon(String imageUrl) {
        try {
            final URL url = new URI(imageUrl).toURL();
            final HttpURLConnection connection = (HttpURLConnection) url.openConnection();

            connection.setRequestProperty("User-Agent", "Mozilla/5.0");

            return ImageIO.read(connection.getInputStream());
        } catch (Exception e) {
            Logger.warning("Unable to download an icon, URL: " + imageUrl);
            return null;
        }
    }
}
