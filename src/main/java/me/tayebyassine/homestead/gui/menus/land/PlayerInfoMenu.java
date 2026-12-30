package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Read-only player information display.
 */
public final class PlayerInfoMenu {
    private static final String MENU_KEY = "player_info";

    /* Creates the player info menu. */
    public PlayerInfoMenu(Player player, OfflinePlayer target, Runnable backButton) {
        final Placeholder placeholder = new Placeholder()
                .add("{lands-count}", LandManager.getLandsOwnedByPlayer(target).size()
                        + LandManager.getLandsHasPlayerAsMember(target).size())
                .add("{playername}", target.getName())
                .add("{player-status}", Formatter.getPlayerStatus(target))
                .add("{player-balance}", Formatter.getBalance(PlayerBank.get(target)))
                .add("{player-ping}", target.isOnline() ? ((Player) target).getPing() : 0)
                .add("{player-joinedat}", Formatter.getDate(target.getFirstPlayed()))
                .add("{player-owned-lands}", Formatter.getPlayerOwnedLands(target))
                .add("{player-trusted-lands}", Formatter.getPlayerTrustedLands(target));

        Menu.builder(MENU_KEY, 9 * 3)
                .item(11, MenuButtons.getButton(MENU_KEY, "player", placeholder, target))
                .item(13, MenuButtons.getButton(MENU_KEY, "owned_lands", placeholder))
                .item(15, MenuButtons.getButton(MENU_KEY, "member_lands", placeholder))
                .button(18, MenuButtons.getBackButton(), (_player, event) -> {
                    if (!event.isLeftClick()) return;
                    backButton.run();
                })
                .build()
                .fillEmptySlots()
                .open(player);
    }
}
