package me.tayebyassine.homestead.util.minecraft.platform;

import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.bukkit.event.block.SignChangeEvent;

import java.time.Duration;

/* Platform bridge for Adventure text. */
final class AdventurePlatformBridge implements IPlatformBridge {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    /* Converts a text component to a plain string. */
    private static Component deserialize(String text) {
        return MM.deserialize(ColorTranslator.legacyToMiniMessage(text));
    }

    /* Sends the action bar. */
    @Override
    public void sendActionBar(Player player, String text) {
        player.sendActionBar(deserialize(text));
    }

    /* Shows the title. */
    @Override
    public void showTitle(Player player, String title, String subtitle,
                          int fadeInTicks, int stayTicks, int fadeOutTicks) {
        player.showTitle(Title.title(
                deserialize(title),
                deserialize(subtitle),
                Title.Times.times(
                        Duration.ofMillis(fadeInTicks * 50L),
                        Duration.ofMillis(stayTicks * 50L),
                        Duration.ofMillis(fadeOutTicks * 50L)
                )
        ));
    }

    /* Sends the message. */
    @Override
    public void sendMessage(Player player, String text) {
        player.sendMessage(deserialize(text));
    }

    /* Sets the sign line. */
    @Override
    public void setSignLine(SignChangeEvent event, int index, String text) {
        event.line(index, deserialize(text));
    }
}