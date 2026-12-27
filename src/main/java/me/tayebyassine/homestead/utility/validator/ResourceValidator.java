package me.tayebyassine.homestead.utility.validator;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.Set;

/* Checks resource files and repairs them. */
public final class ResourceValidator {
    private final FileConfiguration defaultConfig;
    private final FileConfiguration targetConfig;
    private final File targetFile;
    private final Set<String> filteredSubtrees;

    /* Creates a new ResourceValidator instance. */
    public ResourceValidator(String resourceFileName, File targetFile) {
        defaultConfig = loadResourceConfig(resourceFileName);

        this.targetFile = targetFile;

        targetConfig = YamlConfiguration.loadConfiguration(targetFile);
        this.filteredSubtrees = Collections.emptySet();
    }

    /* Creates a new ResourceValidator instance. */
    public ResourceValidator(String resourceFileName, File targetFile, Set<String> filteredSubtrees) {
        defaultConfig = loadResourceConfig(resourceFileName);

        this.targetFile = targetFile;

        targetConfig = YamlConfiguration.loadConfiguration(targetFile);
        this.filteredSubtrees = filteredSubtrees;
    }

    /* Creates a new ResourceValidator instance. */
    public ResourceValidator(String resourceFileName, String targetFileName, Set<String> filteredSubtrees) {
        defaultConfig = loadResourceConfig(resourceFileName);

        final File targetFile = new File(targetFileName);
        this.targetFile = targetFile;

        targetConfig = YamlConfiguration.loadConfiguration(targetFile);
        this.filteredSubtrees = filteredSubtrees;
    }

    /* Loads the resource config. */
    private FileConfiguration loadResourceConfig(String resourceFileName) {
        final InputStream inputStream = getClass().getClassLoader().getResourceAsStream(resourceFileName);

        if (inputStream == null) {
            throw new RuntimeException("Resource file '" + resourceFileName + "' is missing in plugin resources");
        }

        return YamlConfiguration.loadConfiguration(new InputStreamReader(inputStream));
    }

    /* Checks the resource files and reports problems. */
    public boolean validate() {
        return checkKeys(defaultConfig, targetConfig, "");
    }

    /* Checks the keys in the resource file. */
    private boolean checkKeys(ConfigurationSection defaultSection, ConfigurationSection targetSection, String path) {
        if (defaultSection == null)
            return true;

        if (filteredSubtrees.contains(path)) {
            return true;
        }

        final Set<String> keys = defaultSection.getKeys(false);

        boolean allKeysPresent = true;

        for (String key : keys) {
            final String fullPath = path.isEmpty() ? key : path + "." + key;

            if (filteredSubtrees.contains(fullPath)) {
                continue;
            }

            if (targetSection == null || !targetSection.contains(key)) {
                allKeysPresent = false;
            }

            if (defaultSection.isConfigurationSection(key)) {
                final ConfigurationSection defaultSubSection = defaultSection.getConfigurationSection(key);
                final ConfigurationSection targetSubSection = (targetSection != null)
                        ? targetSection.getConfigurationSection(key)
                        : null;

                if (!checkKeys(defaultSubSection, targetSubSection, fullPath)) {
                    allKeysPresent = false;
                }
            }
        }

        return allKeysPresent;
    }

    /* Fixes the resource files. */
    public void fix() throws IOException {
        fixKeys(defaultConfig, targetConfig, "");

        targetConfig.save(targetFile);
    }

    /* Adds missing keys to the resource file. */
    private void fixKeys(ConfigurationSection defaultSection, ConfigurationSection targetSection, String path) {
        if (defaultSection == null)
            return;

        if (filteredSubtrees.contains(path)) {
            return;
        }

        final Set<String> keys = defaultSection.getKeys(false);
        for (String key : keys) {
            final String fullPath = path.isEmpty() ? key : path + "." + key;

            if (filteredSubtrees.contains(fullPath)) {
                continue;
            }

            if (!targetSection.contains(key)) {
                targetSection.set(key, defaultSection.get(key));
            }

            if (defaultSection.isConfigurationSection(key)) {
                final ConfigurationSection defaultSubSection = defaultSection.getConfigurationSection(key);
                ConfigurationSection targetSubSection = targetSection.getConfigurationSection(key);

                if (targetSubSection == null) {
                    targetSubSection = targetSection.createSection(key);
                }

                fixKeys(defaultSubSection, targetSubSection, fullPath);
            }
        }
    }
}