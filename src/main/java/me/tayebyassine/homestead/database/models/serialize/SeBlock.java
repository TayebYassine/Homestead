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
     * @param block the block
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeBlock(@NotNull Block block) {
        this(checkParam(block, "block").getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a serializable block position from a world and coordinates.
     *
     * @param world the world
     * @param x the x
     * @param y the y
     * @param z the z
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeBlock(@NotNull World world, int x, int y, int z) {
        this(checkParam(world, "world").getUID(), x, y, z);
    }

    /**
     * Creates a serializable block position from a world UUID and coordinates.
     *
     * @param worldId the world id
     * @param x the x
     * @param y the y
     * @param z the z
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeBlock(@NotNull UUID worldId, int x, int y, int z) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Deserialize a block position from its comma-separated string form.
     *
     * @param serialized the serialized
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SeBlock deserialize(@NotNull String serialized) {
        if (serialized == null) {
            throw new IllegalArgumentException("Parameter 'serialized' must not be null.");
        }

        String[] split = serialized.split(",");

        try {
            UUID worldId = UUID.fromString(split[0]);

            if (Bukkit.getWorld(worldId) == null) return null;

            int x = Integer.parseInt(split[1]);
            int y = Integer.parseInt(split[2]);
            int z = Integer.parseInt(split[3]);

            return new SeBlock(worldId, x, y, z);
        } catch (Exception e) {
            throw new IllegalArgumentException("Serialized string cannot be parsed, invalid format");
        }
    }

    /**
     * Returns the world UUID.
     *
     * @return the world id
     */
    public UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     *
     * @param worldId the world id
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setWorldId(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        this.worldId = worldId;
    }

    /**
     * Returns the Bukkit world.
     *
     * @return the world
     */
    public World getWorld() {
        return Bukkit.getWorld(worldId);
    }

    /**
     * Sets the world from a Bukkit world reference.
     *
     * @param world the world
     * @throws IllegalArgumentException if a parameter is null
     */
    public void setWorld(@NotNull World world) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        this.worldId = world.getUID();
    }

    /**
     * Returns the x coordinate.
     *
     * @return the x
     */
    public int getX() {
        return x;
    }

    /**
     * Sets the x coordinate.
     *
     * @param x the x
     */
    public void setX(int x) {
        this.x = x;
    }

    /**
     * Returns the y coordinate.
     *
     * @return the y
     */
    public int getY() {
        return y;
    }

    /**
     * Sets the y coordinate.
     *
     * @param y the y
     */
    public void setY(int y) {
        this.y = y;
    }

    /**
     * Returns the z coordinate.
     *
     * @return the z
     */
    public int getZ() {
        return z;
    }

    /**
     * Sets the z coordinate.
     *
     * @param z the z
     */
    public void setZ(int z) {
        this.z = z;
    }

    /**
     * Serialise the block position to a comma-separated string.
     *
     * @return the result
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
     * @return the result
     */
    public Block toBukkit() {
        World world = getWorld();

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
