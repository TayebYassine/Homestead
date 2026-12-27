package me.tayebyassine.homestead.utility.chat;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

/* Sends localized messages. */
public final class Messages {
    private Messages() {
        throw new AssertionError("Uninstantiable class");
    }

    // Player
    public static void send(Player player, String path) {
        sendFormattedPath(player, path);
    }

    /* Sends the message. */
    public static void send(Player player, String path, Placeholder placeholder) {
        sendFormattedPath(player, path, placeholder);
    }

    /* Sends the message. */
    public static void send(Player player, String path, Object... args) {
        sendFormattedPath(player, path, args);
    }

    /* Sends the message text. */
    public static void sendString(Player player, String message) {
        sendFormatted(player, message);
    }

    /* Sends the message text. */
    public static void sendString(Player player, String message, Placeholder placeholder) {
        sendFormatted(player, message, placeholder);
    }

    /* Sends the message text. */
    public static void sendString(Player player, String message, Object... args) {
        sendFormatted(player, message, args);
    }

    // Console
    public static void send(CommandSender sender, String path) {
        sendFormattedPath(sender, path);
    }


    /* Sends the message. */
    public static void send(CommandSender sender, String path, Placeholder placeholder) {
        sendFormattedPath(sender, path, placeholder);
    }

    /* Sends the message. */
    public static void send(CommandSender sender, String path, Object... args) {
        sendFormattedPath(sender, path, args);
    }

    /* Sends the message text. */
    public static void sendString(CommandSender sender, String message) {
        sendFormatted(sender, message);
    }

    /* Sends the message text. */
    public static void sendString(CommandSender sender, String message, Placeholder placeholder) {
        sendFormatted(sender, message, placeholder);
    }

    /* Sends the message text. */
    public static void sendString(CommandSender sender, String message, Object... args) {
        sendFormatted(sender, message, args);
    }

    /**
     * Returns a formatted message without sending it.
     *
     * @param path Message path.
     * @param args Message arguments.
     * @return Formatted message.
     */
    public static String get(String path, Object... args) {
        Object obj = Resources.<LanguageFile>get(ResourceType.Language).getRaw(path);

        if (obj == null) obj = "NULL";

        String message = "INCOMPATIBLE-TYPE";

        if (obj instanceof String str) {
            message = str;
        } else if (obj instanceof List<?> list) {
            message = list.stream().map(String::valueOf).collect(Collectors.joining("\n"));
        }

        final Placeholder placeholder = new Placeholder();

        for (int i = 0; i < args.length; i++) {
            placeholder.add("{" + i + "}", args[i]);
        }

        placeholder.add("{__prefix__}", Resources.<LanguageFile>get(ResourceType.Language).getPrefix());

        return Formatter.applyPlaceholders(message, placeholder).trim();
    }

    // Utility
    private static void sendFormattedPath(Object receiver, String path, Placeholder placeholder) {
        Object obj = Resources.<LanguageFile>get(ResourceType.Language).getRaw(path);

        if (obj == null) obj = "NULL";

        String message = "INCOMPATIBLE-TYPE";

        if (obj instanceof String str) {
            message = str;
        } else if (obj instanceof List<?> list) {
            message = list.stream().map(String::valueOf).collect(Collectors.joining("\n"));
        }

        sendFormatted(receiver, message, placeholder);
    }

    /* Sends the formatted message at the path. */
    private static void sendFormattedPath(Object receiver, String path, Object... args) {
        Object obj = Resources.<LanguageFile>get(ResourceType.Language).getRaw(path);

        if (obj == null) obj = "NULL";

        String message = "INCOMPATIBLE-TYPE";

        if (obj instanceof String str) {
            message = str;
        } else if (obj instanceof List<?> list) {
            message = list.stream().map(String::valueOf).collect(Collectors.joining("\n"));
        }

        sendFormatted(receiver, message, args);
    }

    /* Sends the formatted message. */
    private static void sendFormatted(Object receiver, String message, Placeholder placeholder) {

        if (placeholder == null) {
            placeholder = new Placeholder();
        }

        if (receiver instanceof Player) {
            placeholder.add("{__prefix__}", Resources.<LanguageFile>get(ResourceType.Language).getPrefix());
        } else {
            message = message.replace("{__prefix__}", "[Homestead]").trim();
        }

        message = Formatter.applyPlaceholders(message, placeholder).trim();

        if (receiver instanceof Player player) {
            PlatformBridge.get().sendMessage(player, message);
        } else if (receiver instanceof CommandSender sender) {
            sender.sendMessage(ColorTranslator.stripForConsole(message));
        }
    }

    /* Sends the formatted message. */
    private static void sendFormatted(Object receiver, String message, Object... args) {
        final Placeholder placeholder = new Placeholder();

        for (int i = 0; i < args.length; i++) {
            placeholder.add("{" + i + "}", args[i]);
        }

        if (receiver instanceof Player) {
            placeholder.add("{__prefix__}", Resources.<LanguageFile>get(ResourceType.Language).getPrefix());
        } else {
            message = message.replace("{__prefix__}", "[Homestead]").trim();
        }

        message = Formatter.applyPlaceholders(message, placeholder).trim();

        if (receiver instanceof Player player) {
            PlatformBridge.get().sendMessage(player, message);
        } else if (receiver instanceof CommandSender sender) {
            sender.sendMessage(ColorTranslator.stripForConsole(message));
        }
    }
}