package me.tayebyassine.homestead.utility.subsetarea;

import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

/* Helpers for subset areas. */
public final class SubsetAreaUtility {
    private SubsetAreaUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the min X. */
    public static int getMinX(Block firstPoint, Block secondPoint) {
        return Math.min(firstPoint.getX(), secondPoint.getX());
    }

    /* Returns the min X. */
    public static int getMinX(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.min(firstPoint.getX(), secondPoint.getX());
    }

    /* Returns the max X. */
    public static int getMaxX(Block firstPoint, Block secondPoint) {
        return Math.max(firstPoint.getX(), secondPoint.getX());
    }

    /* Returns the max X. */
    public static int getMaxX(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.max(firstPoint.getX(), secondPoint.getX());
    }

    /* Returns the min Y. */
    public static int getMinY(Block firstPoint, Block secondPoint) {
        return Math.min(firstPoint.getY(), secondPoint.getY());
    }

    /* Returns the min Y. */
    public static int getMinY(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.min(firstPoint.getY(), secondPoint.getY());
    }

    /* Returns the max Y. */
    public static int getMaxY(Block firstPoint, Block secondPoint) {
        return Math.max(firstPoint.getY(), secondPoint.getY());
    }

    /* Returns the max Y. */
    public static int getMaxY(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.max(firstPoint.getY(), secondPoint.getY());
    }

    /* Returns the min Z. */
    public static int getMinZ(Block firstPoint, Block secondPoint) {
        return Math.min(firstPoint.getZ(), secondPoint.getZ());
    }

    /* Returns the min Z. */
    public static int getMinZ(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.min(firstPoint.getZ(), secondPoint.getZ());
    }

    /* Returns the max Z. */
    public static int getMaxZ(Block firstPoint, Block secondPoint) {
        return Math.max(firstPoint.getZ(), secondPoint.getZ());
    }

    /* Returns the max Z. */
    public static int getMaxZ(SeBlock firstPoint, SeBlock secondPoint) {
        return Math.max(firstPoint.getZ(), secondPoint.getZ());
    }

    /* Returns the volume. */
    public static int getVolume(Block firstPoint, Block secondPoint) {
        final int width = getMaxX(firstPoint, secondPoint) - getMinX(firstPoint, secondPoint) + 1;
        final int height = getMaxY(firstPoint, secondPoint) - getMinY(firstPoint, secondPoint) + 1;
        final int depth = getMaxZ(firstPoint, secondPoint) - getMinZ(firstPoint, secondPoint) + 1;

        return width * height * depth;
    }

    /* Returns the volume. */
    public static int getVolume(SeBlock firstPoint, SeBlock secondPoint) {
        final int width = getMaxX(firstPoint, secondPoint) - getMinX(firstPoint, secondPoint) + 1;
        final int height = getMaxY(firstPoint, secondPoint) - getMinY(firstPoint, secondPoint) + 1;
        final int depth = getMaxZ(firstPoint, secondPoint) - getMinZ(firstPoint, secondPoint) + 1;

        return width * height * depth;
    }

    /* Returns the block location. */
    public static int[] getBlockLocation(Block block) {
        return new int[]{block.getX(), block.getY(), block.getZ()};
    }

    /* Checks whether the subset area overlaps another subset area. */
    public static boolean isIntersectingOtherSubsetArea(long landId, SeBlock firstPoint, SeBlock secondPoint) {
        return getIntersectedSubsetArea(landId, firstPoint, secondPoint) != null;
    }

    /* Returns the intersected subset area. */
    @Nullable
    public static SubsetArea getIntersectedSubsetArea(long landId, SeBlock firstPoint, SeBlock secondPoint) {
        final Land land = LandManager.findLand(landId);

        if (land == null) {
            return null;
        }

        final int minX1 = Math.min(firstPoint.getX(), secondPoint.getX());
        final int minY1 = Math.min(firstPoint.getY(), secondPoint.getY());
        final int minZ1 = Math.min(firstPoint.getZ(), secondPoint.getZ());
        final int maxX1 = Math.max(firstPoint.getX(), secondPoint.getX());
        final int maxY1 = Math.max(firstPoint.getY(), secondPoint.getY());
        final int maxZ1 = Math.max(firstPoint.getZ(), secondPoint.getZ());

        for (SubsetArea subsetArea : SubsetAreaManager.getSubsetAreasOfLand(landId)) {
            final int minX2 = subsetArea.getMinX();
            final int minY2 = subsetArea.getMinY();
            final int minZ2 = subsetArea.getMinZ();
            final int maxX2 = subsetArea.getMaxX();
            final int maxY2 = subsetArea.getMaxY();
            final int maxZ2 = subsetArea.getMaxZ();

            if ((minX1 <= maxX2 && maxX1 >= minX2) &&
                    (minY1 <= maxY2 && maxY1 >= minY2) &&
                    (minZ1 <= maxZ2 && maxZ1 >= minZ2)) {
                return subsetArea;
            }
        }

        return null;
    }
}
