package me.tayebyassine.homestead.util.minecraft.economy;

import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.rewards.LevelRewards;

/* Helpers for region upkeep. */
public final class UpkeepUtility {
    /* Creates a new UpkeepUtility instance. */
    private UpkeepUtility() {
    }

    /* Returns the new upkeep at. */
    public static long getNewUpkeepAt() {
        if (Resources.<RegionsFile>get(ResourceType.Regions).isUpkeepEnabled()) {
            return System.currentTimeMillis() + (Resources.<RegionsFile>get(ResourceType.Regions).getUpkeepTimer() * 1000L);
        }

        return 0;
    }

    /* Returns the amount to pay. */
    public static double getAmountToPay(Land region) {
        double amountPerChunk = Resources.<RegionsFile>get(ResourceType.Regions).getUpkeepPerChunk();

        double price = amountPerChunk * ChunkManager.getChunksOfRegion(region).size();
        int reduction = LevelRewards.getUpkeepReductionByLevel(region);

        return price - (price * (reduction / 100.0));
    }

    /* Returns the chunks to remove. */
    public static int getChunksToRemove(Land region) {
        if (region.getBank() >= getAmountToPay(region)) {
            return 0;
        }

        double amountPerChunk = Resources.<RegionsFile>get(ResourceType.Regions).getUpkeepPerChunk();
        double amountToPay = 0.0;
        int chunksToRemove = 1;

        for (int i = 0; i < ChunkManager.getChunksOfRegion(region).size(); i++) {
            if (amountToPay > region.getBank()) {
                chunksToRemove++;
            } else {
                amountToPay += amountPerChunk;
            }
        }

        return chunksToRemove;
    }
}
