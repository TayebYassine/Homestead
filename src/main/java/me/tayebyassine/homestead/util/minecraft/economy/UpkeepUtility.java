package me.tayebyassine.homestead.util.minecraft.economy;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.util.minecraft.rewards.LevelRewards;

/* Helpers for land upkeep. */
public final class UpkeepUtility {
    /* Creates a new UpkeepUtility instance. */
    private UpkeepUtility() {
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
        double amountPerChunk = Resources.<LandsFile>get(ResourceType.Lands).getUpkeepPerChunk();

        double price = amountPerChunk * ChunkManager.getChunksOfLand(land).size();
        int reduction = LevelRewards.getUpkeepReductionByLevel(land);

        return price - (price * (reduction / 100.0));
    }

    /* Returns the chunks to remove. */
    public static int getChunksToRemove(Land land) {
        if (land.getBank() >= getAmountToPay(land)) {
            return 0;
        }

        double amountPerChunk = Resources.<LandsFile>get(ResourceType.Lands).getUpkeepPerChunk();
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
