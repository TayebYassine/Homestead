package me.tayebyassine.homestead.database.models;

/**
 * The way a land claims its territory. A chunk land claims whole chunks, an area land claims
 * rectangles of X and Z coordinates.
 */
public enum LandType {
    /**
     * Claims whole chunks.
     */
    CHUNK(1),

    /**
     * Claims rectangles of X and Z coordinates.
     */
    AREA(1 << 1);

    private final int value;

    /* Creates a new LandType instance. */
    LandType(int value) {
        this.value = value;
    }

    /**
     * Returns the land type for a numeric value. Unknown values fall back to {@link #CHUNK}.
     *
     * @param value Value to store.
     * @return Land type for a numeric value. Unknown values fall back to {@link #CHUNK}.
     */
    public static LandType fromValue(int value) {
        return value == AREA.value ? AREA : CHUNK;
    }

    /**
     * Returns the numeric value of this land type.
     *
     * @return Numeric value of this land type.
     */
    public int getValue() {
        return value;
    }
}
