package me.tayebyassine.homestead.util.minecraft.economy;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;

/* Helpers for land taxes. */
public final class TaxesUtility {
    /* Creates a new TaxesUtility instance. */
    private TaxesUtility() {
    }

    /* Returns the new taxes at. */
    public static long getNewTaxesAt() {
        if (Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
            return System.currentTimeMillis() + (Resources.<LandsFile>get(ResourceType.Lands).getTaxTimer() * 1000L);
        }

        return 0;
    }
}
