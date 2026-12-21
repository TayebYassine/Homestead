package me.tayebyassine.homestead.util.minecraft.platform;

import org.bukkit.entity.Player;
import org.bukkit.event.block.SignChangeEvent;

/**
 * Abstraction layer for API calls that exist on Paper (Adventure) but differ on Spigot.
 */
public interface IPlatformBridge {

    /* Sends the action bar. */
    void sendActionBar(Player player, String text);

    /* Shows the title. */
    void showTitle(Player player, String title, String subtitle,
                   int fadeInTicks, int stayTicks, int fadeOutTicks);

    /* Sends the message. */
    void sendMessage(Player player, String text);

    /* Sets the sign line. */
    void setSignLine(SignChangeEvent event, int index, String text);
}