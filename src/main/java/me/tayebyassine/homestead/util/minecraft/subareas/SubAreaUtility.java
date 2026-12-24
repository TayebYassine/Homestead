package me.tayebyassine.homestead.util.minecraft.subareas;

import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import org.bukkit.block.Block;

/* Helpers for sub areas. */
public final class SubAreaUtility {
    /* Creates a new SubAreaUtility instance. */
    private SubAreaUtility() {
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
        int width = getMaxX(firstPoint, secondPoint) - getMinX(firstPoint, secondPoint) + 1;
        int height = getMaxY(firstPoint, secondPoint) - getMinY(firstPoint, secondPoint) + 1;
        int depth = getMaxZ(firstPoint, secondPoint) - getMinZ(firstPoint, secondPoint) + 1;

        return width * height * depth;
    }

    /* Returns the volume. */
    public static int getVolume(SeBlock firstPoint, SeBlock secondPoint) {
        int width = getMaxX(firstPoint, secondPoint) - getMinX(firstPoint, secondPoint) + 1;
        int height = getMaxY(firstPoint, secondPoint) - getMinY(firstPoint, secondPoint) + 1;
        int depth = getMaxZ(firstPoint, secondPoint) - getMinZ(firstPoint, secondPoint) + 1;

        return width * height * depth;
    }

    /* Returns the block location. */
    public static int[] getBlockLocation(Block block) {
        return new int[]{block.getX(), block.getY(), block.getZ()};
    }

    /* Checks whether the sub area overlaps another sub area. */
    public static boolean isIntersectingOtherSubArea(long landId, SeBlock firstPoint, SeBlock secondPoint) {
        return getIntersectedSubArea(landId, firstPoint, secondPoint) != null;
    }

    /* Returns the intersected sub area. */
    public static SubsetArea getIntersectedSubArea(long landId, SeBlock firstPoint, SeBlock secondPoint) {
        Land region = RegionManager.findRegion(landId);

        if (region == null) {
            return null;
        }

        int minX1 = Math.min(firstPoint.getX(), secondPoint.getX());
        int minY1 = Math.min(firstPoint.getY(), secondPoint.getY());
        int minZ1 = Math.min(firstPoint.getZ(), secondPoint.getZ());
        int maxX1 = Math.max(firstPoint.getX(), secondPoint.getX());
        int maxY1 = Math.max(firstPoint.getY(), secondPoint.getY());
        int maxZ1 = Math.max(firstPoint.getZ(), secondPoint.getZ());

        for (SubsetArea subArea : SubAreaManager.getSubAreasOfRegion(landId)) {
            int minX2 = subArea.getMinX();
            int minY2 = subArea.getMinY();
            int minZ2 = subArea.getMinZ();
            int maxX2 = subArea.getMaxX();
            int maxY2 = subArea.getMaxY();
            int maxZ2 = subArea.getMaxZ();

            if ((minX1 <= maxX2 && maxX1 >= minX2) &&
                    (minY1 <= maxY2 && maxY1 >= minY2) &&
                    (minZ1 <= maxZ2 && maxZ1 >= minZ2)) {
                return subArea;
            }
        }

        return null;
    }
}
