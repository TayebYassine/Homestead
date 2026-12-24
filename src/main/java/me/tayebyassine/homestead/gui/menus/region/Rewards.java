package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;

/**
 * Land rewards/bank information menu.
 */
public final class Rewards {
    private static final String MENU_KEY = "rewards";

    /* Creates a new Rewards instance. */
    public Rewards(Player player, Land region, Runnable backButton) {
        Menu.builder(MENU_KEY, new Placeholder().add("{region}", region.getName()), 9 * 3)
                .item(12, MenuButtons.getButton(MENU_KEY, 0, new Placeholder()
                        .add("{region}", region.getName())
                        .add("{members}", MemberManager.getMembersOfRegion(region).size())
                        .add("{chunks}", me.tayebyassine.homestead.util.minecraft.rewards.Rewards.getChunksByEachMember(region))
                        .add("{subareas}", me.tayebyassine.homestead.util.minecraft.rewards.Rewards.getSubAreasByEachMember(region))))
                .item(14, MenuButtons.getButton(MENU_KEY, 1, new Placeholder()
                        .add("{region}", region.getName())
                        .add("{members}", MemberManager.getMembersOfRegion(region).size())
                        .add("{player-playtime}", Formatter.getPlayerPlaytime(player))
                        .add("{chunks}", me.tayebyassine.homestead.util.minecraft.rewards.Rewards.getChunksByPlayTime(player))
                        .add("{subareas}", me.tayebyassine.homestead.util.minecraft.rewards.Rewards.getSubAreasByPlayTime(player))))
                .button(18, MenuButtons.getBackButton(), handleBack(player, region, backButton))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land region, Runnable backButton) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            backButton.run();
        };
    }
}