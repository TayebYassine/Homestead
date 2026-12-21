package me.tayebyassine.homestead.models.serialize;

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
     */
    public SeLocation(Location location) {
        this(location.getWorld(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /**
     * Creates a serializable location from a world and coordinates.
     */
    public SeLocation(World world, double x, double y, double z, float yaw, float pitch) {
        this(world.getUID(), x, y, z, yaw, pitch);
    }

    /**
     * Creates a serializable location from a world UUID and coordinates.
     */
    public SeLocation(UUID worldId, double x, double y, double z, float yaw, float pitch) {
        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /**
     * Deserialize a location from its comma-separated string form.
     */
    public static SeLocation deserialize(@NotNull String serialized) {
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
     */
    public UUID getWorldId() {
        return worldId;
    }

    /**
     * Sets the world UUID.
     */
    public void setWorldId(UUID worldId) {
        this.worldId = worldId;
    }

    /**
     * Returns the Bukkit world.
     */
    public World getWorld() {
        return Bukkit.getWorld(this.worldId);
    }

    /**
     * Sets the world from a Bukkit world reference.
     */
    public void setWorld(World world) {
        this.worldId = world.getUID();
    }

    /**
     * Returns the x coordinate.
     */
    public double getX() {
        return x;
    }

    /**
     * Sets the x coordinate.
     */
    public void setX(double x) {
        this.x = x;
    }

    /**
     * Returns the y coordinate.
     */
    public double getY() {
        return y;
    }

    /**
     * Sets the y coordinate.
     */
    public void setY(double y) {
        this.y = y;
    }

    /**
     * Returns the z coordinate.
     */
    public double getZ() {
        return z;
    }

    /**
     * Sets the z coordinate.
     */
    public void setZ(double z) {
        this.z = z;
    }

    /**
     * Returns the yaw rotation.
     */
    public float getYaw() {
        return yaw;
    }

    /**
     * Sets the yaw rotation.
     */
    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    /**
     * Returns the pitch rotation.
     */
    public float getPitch() {
        return pitch;
    }

    /**
     * Sets the pitch rotation.
     */
    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    /**
     * Serialise the location to a comma-separated string.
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
