package me.tayebyassine.homestead.database.models.serialize;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Serializable representation of a location with full precision.
 */
public final class SeLocation {

    private UUID worldId;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    /**
     * Creates a serializable location from a Bukkit location.
     *
     * @param location Target location.
     */
    public SeLocation(@NotNull Location location) {
        this(location.getWorld(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /**
     * Creates a serializable location from a world and coordinates.
     *
     * @param world Target world.
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     * @param yaw Yaw angle in degrees.
     * @param pitch Pitch angle in degrees.
     */
    public SeLocation(@NotNull World world, double x, double y, double z, float yaw, float pitch) {
        this(world.getUID(), x, y, z, yaw, pitch);
    }

    /**
     * Creates a serializable location from a world UUID and coordinates.
     *
     * @param worldId UUID of the world.
     * @param x X coordinate.
     * @param y Y coordinate.
     * @param z Z coordinate.
     * @param yaw Yaw angle in degrees.
     * @param pitch Pitch angle in degrees.
     */
    public SeLocation(@NotNull UUID worldId, double x, double y, double z, float yaw, float pitch) {
        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /**
     * Deserialize a location from its comma-separated string form.
     *
     * @param serialized Serialized text.
     * @return Location if the world exist, otherwise <code>null</code>.
     * @throws IllegalArgumentException If the format is invalid.
     */
    public static SeLocation deserialize(@NotNull String serialized) {
        final SeLocation location = parse(serialized);

        return location.getWorld() == null ? null : location;
    }

    /**
     * Read a location, also one of a world that is not loaded.
     *
     * @param serialized Serialized string.
     * @return Location.
     * @throws IllegalArgumentException If the format is invalid.
     */
    public static SeLocation parse(@NotNull String serialized) {
        final String[] split = serialized.split(",");

        try {
            final UUID worldId = UUID.fromString(split[0]);

            final double x = Double.parseDouble(split[1]);
            final double y = Double.parseDouble(split[2]);
            final double z = Double.parseDouble(split[3]);

            final float yaw = Float.parseFloat(split[4]);
            final float pitch = Float.parseFloat(split[5]);

            return new SeLocation(worldId, x, y, z, yaw, pitch);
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
        return Bukkit.getWorld(this.worldId);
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
    public double getX() {
        return x;
    }

    /**
     * Sets the x coordinate.
     *
     * @param x X coordinate.
     */
    public void setX(double x) {
        this.x = x;
    }

    /**
     * Returns the y coordinate.
     *
     * @return Y coordinate.
     */
    public double getY() {
        return y;
    }

    /**
     * Sets the y coordinate.
     *
     * @param y Y coordinate.
     */
    public void setY(double y) {
        this.y = y;
    }

    /**
     * Returns the z coordinate.
     *
     * @return Z coordinate.
     */
    public double getZ() {
        return z;
    }

    /**
     * Sets the z coordinate.
     *
     * @param z Z coordinate.
     */
    public void setZ(double z) {
        this.z = z;
    }

    /**
     * Returns the yaw rotation.
     *
     * @return Yaw rotation.
     */
    public float getYaw() {
        return yaw;
    }

    /**
     * Sets the yaw rotation.
     *
     * @param yaw Yaw angle in degrees.
     */
    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    /**
     * Returns the pitch rotation.
     *
     * @return Pitch rotation.
     */
    public float getPitch() {
        return pitch;
    }

    /**
     * Sets the pitch rotation.
     *
     * @param pitch Pitch angle in degrees.
     */
    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    /**
     * Serialize the location to a comma-separated string.
     *
     * @return Serialized Location to a comma-separated string.
     */
    public String serialize() {
        return String.format("%s,%s,%s,%s,%s,%s",
                worldId.toString(),
                x,
                y,
                z,
                yaw,
                pitch
        );
    }

    /**
     * Convert this serializable location to a Bukkit location.
     *
     * @return Bukkit location.
     */
    public Location toBukkit() {
        final World world = getWorld();

        if (world == null) {
            return null;
        }

        return new Location(world, x, y, z, yaw, pitch);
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
        if (!(obj instanceof SeLocation other)) return false;
        return this.x == other.x && this.y == other.y && this.z == other.z &&
                this.worldId.equals(other.worldId);
    }

    /* Returns the hash code of this object. */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(worldId, x, y, z, yaw, pitch);
    }
}
