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
     * @param location the location
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeLocation(@NotNull Location location) {
        this(checkParam(location, "location").getWorld(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /* Checks that a value is not null and returns it. */
    private static <T> T checkParam(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be null.");
        }
        return value;
    }

    /**
     * Creates a serializable location from a world and coordinates.
     *
     * @param world the world
     * @param x the x
     * @param y the y
     * @param z the z
     * @param yaw the yaw
     * @param pitch the pitch
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeLocation(@NotNull World world, double x, double y, double z, float yaw, float pitch) {
        this(checkParam(world, "world").getUID(), x, y, z, yaw, pitch);
    }

    /**
     * Creates a serializable location from a world UUID and coordinates.
     *
     * @param worldId the world id
     * @param x the x
     * @param y the y
     * @param z the z
     * @param yaw the yaw
     * @param pitch the pitch
     * @throws IllegalArgumentException if a parameter is null
     */
    public SeLocation(@NotNull UUID worldId, double x, double y, double z, float yaw, float pitch) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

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
     * @param serialized the serialized
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static SeLocation deserialize(@NotNull String serialized) {
        if (serialized == null) {
            throw new IllegalArgumentException("Parameter 'serialized' must not be null.");
        }

        SeLocation location = parse(serialized);

        return location.getWorld() == null ? null : location;
    }

    /**
     * Read a location, also one of a world that is not loaded.
     *
     * @param serialized the serialized string
     * @return the location
     * @throws IllegalArgumentException if the format is invalid
     */
    public static SeLocation parse(@NotNull String serialized) {
        if (serialized == null) {
            throw new IllegalArgumentException("Parameter 'serialized' must not be null.");
        }

        String[] split = serialized.split(",");

        try {
            UUID worldId = UUID.fromString(split[0]);

            double x = Double.parseDouble(split[1]);
            double y = Double.parseDouble(split[2]);
            double z = Double.parseDouble(split[3]);

            float yaw = Float.parseFloat(split[4]);
            float pitch = Float.parseFloat(split[5]);

            return new SeLocation(worldId, x, y, z, yaw, pitch);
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
        return Bukkit.getWorld(this.worldId);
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
    public double getX() {
        return x;
    }

    /**
     * Sets the x coordinate.
     *
     * @param x the x
     */
    public void setX(double x) {
        this.x = x;
    }

    /**
     * Returns the y coordinate.
     *
     * @return the y
     */
    public double getY() {
        return y;
    }

    /**
     * Sets the y coordinate.
     *
     * @param y the y
     */
    public void setY(double y) {
        this.y = y;
    }

    /**
     * Returns the z coordinate.
     *
     * @return the z
     */
    public double getZ() {
        return z;
    }

    /**
     * Sets the z coordinate.
     *
     * @param z the z
     */
    public void setZ(double z) {
        this.z = z;
    }

    /**
     * Returns the yaw rotation.
     *
     * @return the yaw
     */
    public float getYaw() {
        return yaw;
    }

    /**
     * Sets the yaw rotation.
     *
     * @param yaw the yaw
     */
    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    /**
     * Returns the pitch rotation.
     *
     * @return the pitch
     */
    public float getPitch() {
        return pitch;
    }

    /**
     * Sets the pitch rotation.
     *
     * @param pitch the pitch
     */
    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    /**
     * Serialise the location to a comma-separated string.
     *
     * @return the result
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
     * @return the result
     */
    public Location toBukkit() {
        World world = getWorld();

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
