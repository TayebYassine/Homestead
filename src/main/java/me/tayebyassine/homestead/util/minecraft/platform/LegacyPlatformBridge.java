package me.tayebyassine.homestead.util.minecraft.platform;

import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.block.SignChangeEvent;

/* Platform bridge for legacy text. */
final class LegacyPlatformBridge implements IPlatformBridge {

    /* Converts a text component to a legacy string. */
    private static String toLegacy(String text) {
        return ColorTranslator.translate(text);
    }

    /* Sends the action bar. */
    @Override
    public void sendActionBar(Player player, String text) {
        player.spigot().sendMessage(
                ChatMessageType.ACTION_BAR,
                new TextComponent(toLegacy(text))
        );
    }

    /* Shows the title. */
    @Override
    public void showTitle(Player player, String title, String subtitle,
                          int fadeInTicks, int stayTicks, int fadeOutTicks) {
        player.sendTitle(toLegacy(title), toLegacy(subtitle), fadeInTicks, stayTicks, fadeOutTicks);
    }

    /* Sends the message. */
    @Override
    public void sendMessage(Player player, String text) {
        player.sendMessage(toLegacy(text));
    }

    /* Sets the sign line. */
    @Override
    public void setSignLine(SignChangeEvent event, int index, String text) {
        event.setLine(index, toLegacy(text));
    }
}