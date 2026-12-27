package me.tayebyassine.homestead.utility.economy;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.reward.LevelRewards;

/* Helpers for land upkeep. */
public final class UpkeepUtility {
    private UpkeepUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the new upkeep at. */
    public static long getNewUpkeepAt() {
        if (Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled()) {
            return System.currentTimeMillis() + (Resources.<LandsFile>get(ResourceType.Lands).getUpkeepTimer() * 1000L);
        }

        return 0;
    }

    /* Returns the amount to pay. */
    public static double getAmountToPay(Land land) {
        final double amountPerChunk = Resources.<LandsFile>get(ResourceType.Lands).getUpkeepPerChunk();

        final double price = amountPerChunk * ChunkManager.getChunksOfLand(land).size();
        final int reduction = LevelRewards.getUpkeepReductionByLevel(land);

        return price - (price * (reduction / 100.0));
    }

    /* Returns the chunks to remove. */
    public static int getChunksToRemove(Land land) {
        if (land.getBank() >= getAmountToPay(land)) {
            return 0;
        }

        final double amountPerChunk = Resources.<LandsFile>get(ResourceType.Lands).getUpkeepPerChunk();
        double amountToPay = 0.0;
        int chunksToRemove = 1;

        for (int i = 0; i < ChunkManager.getChunksOfLand(land).size(); i++) {
            if (amountToPay > land.getBank()) {
                chunksToRemove++;
            } else {
                amountToPay += amountPerChunk;
            }
        }

        return chunksToRemove;
    }
}
