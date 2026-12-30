package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Level;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.NumberUtility;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.reward.LevelRewards;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated land levels display showing all level tiers and the land's current progress.
 */
public final class LandLevels {
    private static final String MENU_KEY = "land_levels";
    private static final int MAX_LEVEL = 50;

    /* Creates a new LandLevels instance. */
    public LandLevels(Player player, Land land, Runnable backButton) {
        final Level lvl = LevelManager.getLevelByLand(land.getUniqueId());

        final PaginationMenu gui = PaginationMenu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 5)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(buildLevelButtons(land))
                .itemsPerPage(9)
                .fillEmptySlots()
                .goBack((p, e) -> backButton.run())
                .onClick((p, c) -> {
                    if (LandManager.findLand(land.getUniqueId()) == null) {
                        player.closeInventory();
                    }
                })
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "information", new Placeholder()
                        .add("{level}", lvl == null ? 0 : lvl.getLevel())
                        .add("{xp}", NumberUtility.convertToBalance(lvl == null ? 0 : lvl.getExperience()))
                        .add("{reward-chunks}", LevelRewards.getChunksByLevel(land))
                        .add("{reward-members}", LevelRewards.getMembersByLevel(land))
                        .add("{reward-subsetareas}", LevelRewards.getSubsetAreasByLevel(land))
                        .add("{reward-upkeep}", LevelRewards.getUpkeepReductionByLevel(land))), null)
                .onOpen(inv -> buildXpBar(inv, lvl))
                .build();

        gui.open(player);
    }

    /* Builds the XP bar. */
    private void buildXpBar(Inventory inv, Level lvl) {
        final ItemStack empty = MenuButtons.getEmptySlot();
        for (int i = 18; i < 27; i++) inv.setItem(i, empty);

        final int current = lvl == null ? 0 : lvl.getLevel();
        final long xp = lvl == null ? 0 : lvl.getExperience();
        final double percentage = lvl == null ? 0.0 : lvl.getProgressPercentage();
        final long needed = Level.getXpForLevel(current);
        final double pct = needed == 0 ? 0 : (double) xp / needed;

        final int blue = (int) Math.round(9 * pct);
        final int gray = 9 - blue;

        final Placeholder placeholder = new Placeholder()
                .add("{level}", current)
                .add("{next-lvl}", current + 1)
                .add("{xp}", NumberUtility.convertToBalance(xp))
                .add("{next-lvl-xp}", NumberUtility.convertToBalance(needed))
                .add("{next-lvl-percentage}", NumberUtility.truncate(percentage));

        final ItemStack bluePane = MenuButtons.getButton(MENU_KEY, "progress", placeholder);
        final ItemStack grayPane = MenuButtons.getButton(MENU_KEY, "remaining", placeholder);

        for (int i = 0; i < blue; i++) inv.setItem(27 + i, bluePane);
        for (int i = 0; i < gray; i++) inv.setItem(27 + blue + i, grayPane);
    }

    /* Builds the level buttons. */
    private List<ItemStack> buildLevelButtons(Land land) {
        final Level lvl = LevelManager.getLevelByLand(land.getUniqueId());
        final int unlocked = lvl == null ? 0 : lvl.getLevel();
        final long currentXp = lvl == null ? 0 : lvl.getExperience();

        final List<ItemStack> list = new ArrayList<>();

        for (int l = 0; l <= MAX_LEVEL; l++) {
            final Placeholder placeholder = new Placeholder()
                    .add("{level}", l)
                    .add("{xp}", NumberUtility.convertToBalance(Level.getXpForLevel(l)))
                    .add("{current-xp}", NumberUtility.convertToBalance(currentXp))
                    .add("{level-rewards}", getLevelRewardInfo(l));

            list.add(MenuButtons.getButton(MENU_KEY, l <= unlocked ? "level_unlocked" : "level_locked", placeholder));
        }

        return list;
    }

    /* Returns the level reward info. */
    private String getLevelRewardInfo(int lvl) {
        final List<String> rewards = Resources.<MenusFile>get(ResourceType.Menus).getStringList("button-levels." + lvl);

        if (rewards == null || rewards.isEmpty()) return Formatter.getNone();

        return String.join("\n", rewards);
    }
}