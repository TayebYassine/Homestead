package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Land rewards/bank information menu.
 */
public final class Rewards {
    private static final String MENU_KEY = "rewards";

    /* Creates a new Rewards instance. */
    public Rewards(Player player, Land land, Runnable backButton) {
        Menu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 3)
                .item(12, MenuButtons.getButton(MENU_KEY, "rewards_by_member", new Placeholder()
                        .add("{land}", land.getName())
                        .add("{members}", MemberManager.getMembersOfLand(land).size())
                        .add("{claims}", me.tayebyassine.homestead.utility.reward.Rewards.getClaimsByEachMember(land))
                        .add("{chunks}", me.tayebyassine.homestead.utility.reward.Rewards.getClaimsByEachMember(land))
                        .add("{subsetareas}", me.tayebyassine.homestead.utility.reward.Rewards.getSubsetAreasByEachMember(land))))
                .item(14, MenuButtons.getButton(MENU_KEY, "rewards_by_playtime", new Placeholder()
                        .add("{land}", land.getName())
                        .add("{members}", MemberManager.getMembersOfLand(land).size())
                        .add("{player-playtime}", Formatter.getPlayerPlaytime(player))
                        .add("{claims}", me.tayebyassine.homestead.utility.reward.Rewards.getClaimsByPlayTime(player))
                        .add("{chunks}", me.tayebyassine.homestead.utility.reward.Rewards.getClaimsByPlayTime(player))
                        .add("{subsetareas}", me.tayebyassine.homestead.utility.reward.Rewards.getSubsetAreasByPlayTime(player))))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land, backButton))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land, Runnable backButton) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            backButton.run();
        };
    }
}