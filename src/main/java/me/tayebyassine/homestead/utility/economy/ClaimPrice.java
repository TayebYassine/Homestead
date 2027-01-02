package me.tayebyassine.homestead.utility.economy;

import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;

/* Helpers for chunk and area claim prices. */
public final class ClaimPrice {

    private ClaimPrice() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the cost to claim a number of chunks for the land.
     *
     * @param land Land that receives the chunks.
     * @param count Number of chunks to claim.
     * @return Total cost.
     */
    public static double getChunkClaimPrice(Land land, int count) {
        if (count <= 0) {
            return 0.0;
        }

        final LandsFile file = Resources.<LandsFile>get(ResourceType.Lands);
        final double price = Math.max(0.0, file.getChunkPrice());

        if (price <= 0.0) {
            return 0.0;
        }

        final double multiplier = normalizeMultiplier(file.getChunkPriceMultiplier());
        final int existing = ChunkManager.getChunkCount(land);

        double total = 0.0;

        for (int i = 0; i < count; i++) {
            total += price * Math.pow(multiplier, existing + i);
        }

        return total;
    }

    /**
     * Returns the refund for one unclaimed chunk of the land.
     * Call this after the chunk is unclaimed.
     *
     * @param land Land that lost the chunk.
     * @return Refund amount.
     */
    public static double getChunkUnclaimRefund(Land land) {
        final LandsFile file = Resources.<LandsFile>get(ResourceType.Lands);
        final double price = Math.max(0.0, file.getChunkPrice());

        if (price <= 0.0) {
            return 0.0;
        }

        final double multiplier = normalizeMultiplier(file.getChunkPriceMultiplier());
        final int remaining = ChunkManager.getChunkCount(land);

        return price * Math.pow(multiplier, remaining);
    }

    /**
     * Returns the cost to claim an area that covers a number of chunks.
     *
     * @param coveredChunks Number of chunks the area touches.
     * @return Total cost.
     */
    public static double getAreaClaimPrice(long coveredChunks) {
        if (coveredChunks <= 0) {
            return 0.0;
        }

        final LandsFile file = Resources.<LandsFile>get(ResourceType.Lands);
        final double price = Math.max(0.0, file.getAreaPrice());

        if (price <= 0.0) {
            return 0.0;
        }

        double pricePerChunk = price;

        if (coveredChunks > file.getAreaPriceMultiplierThreshold()) {
            final double multiplyBy = file.getAreaPriceMultiplier();

            if (Double.isFinite(multiplyBy) && multiplyBy > 0.0) {
                pricePerChunk *= multiplyBy;
            }
        }

        return pricePerChunk * coveredChunks;
    }

    /**
     * Returns the refund for an unclaimed area.
     *
     * @param coveredChunks Number of chunks the area touched.
     * @return Refund amount.
     */
    public static double getAreaUnclaimRefund(long coveredChunks) {
        return getAreaClaimPrice(coveredChunks);
    }

    /* Returns the multiplier, or 1.0 when the value is invalid. */
    private static double normalizeMultiplier(double multiplier) {
        if (!Double.isFinite(multiplier) || multiplier <= 0.0) {
            return 1.0;
        }

        return multiplier;
    }
}
