package me.tayebyassine.homestead.resources;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.*;
import org.jetbrains.annotations.Nullable;

/* Reads values from a YAML resource file. */
public class ResourceFile {

    private final FileConfiguration config;

    /* Creates a new ResourceFile instance. */
    public ResourceFile(File file) throws FileNotFoundException {
        if (!file.exists()) {
            throw new FileNotFoundException("Resource file not found: " + file.getAbsolutePath());
        }
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    /* Returns the boolean value. */
    public boolean getBoolean(String path, boolean defaultValue) {
        if (config == null) return defaultValue;
        return config.getBoolean(path, defaultValue);
    }

    /* Returns the boolean value. */
    public boolean getBoolean(String path) {
        return getBoolean(path, false);
    }

    /* Returns the int value. */
    public int getInt(String path, int defaultValue) {
        if (config == null) return defaultValue;
        return config.getInt(path, defaultValue);
    }

    /* Returns the int value. */
    public int getInt(String path) {
        return getInt(path, 0);
    }

    /* Returns the float value. */
    public float getFloat(String path, float defaultValue) {
        if (config == null) return defaultValue;
        return (float) config.getDouble(path, defaultValue);
    }

    /* Returns the float value. */
    public float getFloat(String path) {
        return getFloat(path, 0.0F);
    }

    /* Returns the long value. */
    public long getLong(String path, long defaultValue) {
        if (config == null) return defaultValue;
        return config.getLong(path, defaultValue);
    }

    /* Returns the long value. */
    public long getLong(String path) {
        return getLong(path, 0L);
    }

    /* Returns the double value. */
    public double getDouble(String path, double defaultValue) {
        if (config == null) return defaultValue;
        return config.getDouble(path, defaultValue);
    }

    /* Returns the double value. */
    public double getDouble(String path) {
        return getDouble(path, 0.0);
    }

    /* Returns the string value. */
    public String getString(String path, String defaultValue) {
        if (config == null) return defaultValue;
        return config.getString(path, defaultValue);
    }

    /* Returns the string value. */
    public String getString(String path) {
        return getString(path, "");
    }

    /* Returns the list of strings at the path. */
    public List<String> getStringList(String path) {
        if (config == null) return Collections.emptyList();
        if (!config.isList(path)) return Collections.emptyList();

        final List<?> raw = config.getList(path);
        if (raw == null) return Collections.emptyList();

        final List<String> result = new ArrayList<>();
        for (Object obj : raw) {
            if (obj instanceof String) result.add((String) obj);
        }
        return result;
    }

    /* Returns the list of integers at the path. */
    public List<Integer> getIntegerList(String path) {
        if (config == null) return Collections.emptyList();
        if (!config.isList(path)) return Collections.emptyList();

        final List<?> raw = config.getList(path);
        if (raw == null) return Collections.emptyList();

        final List<Integer> result = new ArrayList<>();
        for (Object obj : raw) {
            if (obj instanceof Integer) result.add((Integer) obj);
        }
        return result;
    }

    /**
     * Returns every direct child key of the given configuration section, or an empty list if the path is
     * not a section.
     *
     * @param path File path.
     * @return Every direct child key of the given configuration section, or an empty list if the path is not a section.
     */
    public List<String> getKeysUnderPath(String path) {
        if (!config.isConfigurationSection(path)) return Collections.emptyList();
        final Set<String> keys = Objects.requireNonNull(config.getConfigurationSection(path)).getKeys(false);
        return new ArrayList<>(keys);
    }

    /* Returns the raw value at the path. */
    @Nullable
    public Object getRaw(String path) {
        if (config == null) return null;
        return config.get(path);
    }

    /* Returns the file config. */
    public FileConfiguration getConfig() {
        return config;
    }
}