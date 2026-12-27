package me.tayebyassine.homestead.database.models.serialize;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Serializable representation of a block position.
 */
public final class SeBlock {
    private UUID worldId;
    private int x;
    private int y;
    private int z;

    /**
     * Creates a serializable block position from a Bukkit block.
     *
     * @param block Target block.
     */
    public SeBlock(@NotNull Block block) {
        this(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    /**
     * Creates a serializable block position from a world and coordinates.
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     */
    public SeBlock(@NotNull World world, int x, int y, int z) {
        this(world.getUID(), x, y, z);
    }

    /**
     * Creates a serializable block position from a world UUID and coordinates.
     *
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     */
    public SeBlock(@NotNull UUID worldId, int x, int y, int z) {
        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Deserialize a block position from its comma-separated string form.
     *
     * @param serialized Serialized text.
     * @return Block position from its comma-separated string form.
     * @throws IllegalArgumentException If the format is invalid.
     */
    public static SeBlock deserialize(@NotNull String serialized) {
        final String[] split = serialized.split(",");

        try {
            final UUID worldId = UUID.fromString(split[0]);

            if (Bukkit.getWorld(worldId) == null) return null;

            final int x = Integer.parseInt(split[1]);
            final int y = Integer.parseInt(split[2]);
            final int z = Integer.parseInt(split[3]);

            return new SeBlock(worldId, x, y, z);
        } catch (Exception e) {
            throw new IllegalArgumentException("Serialized string cannot be parsed, invalid format");
        }
    }

    /**
     * Returns the world UUID.
     *
     * @return World UUID.
     */
    public UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     *
     * @param worldId UUID of the world.
     */
    public void setWorldId(@NotNull UUID worldId) {
        this.worldId = worldId;
    }

    /**
     * Returns the Bukkit world.
     *
     * @return Bukkit world.
     */
    public World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Sets the world from a Bukkit world reference.
     *
     * @param world Target world.
     */
    public void setWorld(@NotNull World world) {
        this.worldId = world.getUID();
    }

    /**
     * Returns the x coordinate.
     *
     * @return X coordinate.
     */
    public int getX() {
        return x;
    }

    /**
     * Sets the x coordinate.
     *
     * @param x X coordinate.
     */
    public void setX(int x) {
        this.x = x;
    }

    /**
     * Returns the y coordinate.
     *
     * @return Y coordinate.
     */
    public int getY() {
        return y;
    }

    /**
     * Sets the y coordinate.
     *
     * @param y Y coordinate.
     */
    public void setY(int y) {
        this.y = y;
    }

    /**
     * Returns the z coordinate.
     *
     * @return Z coordinate.
     */
    public int getZ() {
        return z;
    }

    /**
     * Sets the z coordinate.
     *
     * @param z Z coordinate.
     */
    public void setZ(int z) {
        this.z = z;
    }

    /**
     * Serialize the block position to a comma-separated string.
     *
     * @return Serialized Block position to a comma-separated string.
     */
    public String serialize() {
        return String.format("%s,%s,%s,%s",
                worldId.toString(),
                x,
                y,
                z
        );
    }

    /**
     * Convert this position to a Bukkit block.
     *
     * @return Bukkit block.
     */
    public Block toBukkit() {
        final World world = getWorld();

        if (world == null) {
            return null;
        }

        return world.getBlockAt(x, y, z);
    }

    /* Returns a text form of this object. */
    @Override
    public String toString() {
        return serialize();
    }

    /* Checks whether this object equals another one. */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof SeBlock other)) return false;
        return this.x == other.x && this.y == other.y && this.z == other.z &&
                this.worldId.equals(other.worldId);
    }

    /* Returns the hash code of this object. */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(worldId, x, y, z);
    }
}
