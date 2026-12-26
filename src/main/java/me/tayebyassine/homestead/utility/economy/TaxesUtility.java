package me.tayebyassine.homestead.utility.economy;

import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;

/* Helpers for land taxes. */
public final class TaxesUtility {
    private TaxesUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Returns the new taxes at. */
    public static long getNewTaxesAt() {
        if (Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
            return System.currentTimeMillis() + (Resources.<LandsFile>get(ResourceType.Lands).getTaxTimer() * 1000L);
        }

        return 0;
    }
}
