package me.tayebyassine.homestead.resources;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.resources.files.*;
import me.tayebyassine.homestead.utility.validator.ResourceValidator;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/* Loads and caches plugin resources. */
public final class Resources {

    private static final String RESOURCE_CONFIG = "config.yml";
    private static final String RESOURCE_LANG_DIR = "languages/";
    private static final String RESOURCE_MENUS_DIR = "menus/";
    private static final Set<String> RESOURCE_LANGUAGE_CODES = Set.of("en-US", "es-ES", "hu-HU");
    private static final String RESOURCE_FLAGS = "flags.yml";
    private static final String RESOURCE_LEVELS = "levels.yml";
    private static final String RESOURCE_LIMITS = "limits.yml";
    private static final String RESOURCE_LANDS = "lands.yml";

    private static final Map<ResourceType, ResourceFile> REGISTRY = new EnumMap<>(ResourceType.class);

    /* Creates a new Resources instance. */
    private Resources() {
    }

    /* Returns the value. */
    @SuppressWarnings("unchecked")
    public static <T extends ResourceFile> T get(ResourceType type) {
        final ResourceFile file = REGISTRY.get(type);
        if (file == null) {
            throw new IllegalStateException(
                    "Resource '" + type + "' has not been loaded yet. " +
                            "Ensure Resources.load(plugin) completed before accessing resources.");
        }
        return (T) file;
    }

    /* Loads all resource files. */
    public static void load(Homestead plugin) throws IOException {
        Logger.info("Loading resources...");

        final File configFile = new File(plugin.getDataFolder(), RESOURCE_CONFIG);

        if (!configFile.exists()) {
            throw new FileNotFoundException("config.yml is missing. Cannot start without it.");
        }

        validateAndFix(plugin, RESOURCE_CONFIG, configFile, Collections.emptySet());

        REGISTRY.put(ResourceType.Config, new ConfigFile(configFile));

        final ConfigFile config = get(ResourceType.Config);

        final File langDir = new File(plugin.getDataFolder(), RESOURCE_LANG_DIR);
        ensureDirectoryWithDefault(plugin, langDir, RESOURCE_LANGUAGE_CODES);

        final String langSetting = config.getLanguageSetting();
        final File langFile = resolveLocaleFile(langDir, langSetting, "en-US.yml");

        validateAndFixDirectory(plugin, langDir, RESOURCE_LANGUAGE_CODES, Collections.emptySet());

        REGISTRY.put(ResourceType.Language, new LanguageFile(langFile));

        final File menusDir = new File(plugin.getDataFolder(), RESOURCE_MENUS_DIR);
        ensureDirectoryWithDefault(plugin, menusDir, RESOURCE_LANGUAGE_CODES);

        final String menusSetting = config.getMenusSetting();
        final File menusFile = resolveLocaleFile(menusDir, menusSetting, "en-US.yml");

        validateAndFixDirectory(plugin, menusDir, RESOURCE_LANGUAGE_CODES, Collections.emptySet());

        REGISTRY.put(ResourceType.Menus, new MenusFile(menusFile));

        loadStandaloneResource(plugin, RESOURCE_FLAGS, ResourceType.Flags, FlagsFile::new, Collections.emptySet());
        loadStandaloneResource(plugin, RESOURCE_LEVELS, ResourceType.Levels, LevelsFile::new, Collections.emptySet());
        loadStandaloneResource(plugin, RESOURCE_LIMITS, ResourceType.Limits, LimitsFile::new, Collections.emptySet());
        loadStandaloneResource(plugin, RESOURCE_LANDS, ResourceType.Lands, LandsFile::new, Collections.emptySet());

        Logger.info("Loaded all resources!");
    }

    /* Loads the standalone resource. */
    private static void loadStandaloneResource(
            Homestead plugin,
            String resourceName,
            ResourceType type,
            ResourceFileFactory factory,
            Set<String> filteredSubtrees) throws IOException {

        final File file = new File(plugin.getDataFolder(), resourceName);
        ensureFile(plugin, file, resourceName);
        validateAndFix(plugin, resourceName, file, filteredSubtrees);

        REGISTRY.put(type, factory.create(file));
    }

    /* Resolves the locale file. */
    private static File resolveLocaleFile(File dir, String setting, String fallbackName) {
        final String name = setting.endsWith(".yml") ? setting : setting + ".yml";
        File file = new File(dir, name);
        if (!file.exists()) {
            Logger.warning("Locale file '" + name + "' not found, falling back to " + fallbackName);
            file = new File(dir, fallbackName);
        }
        return file;
    }

    /* Creates the folder and copies the default files. */
    private static void ensureDirectoryWithDefault(Homestead plugin, File dir, Set<String> langCodes) throws IOException {
        if (dir.isDirectory()) return;

        if (!dir.mkdirs()) throw new IOException("mkdirs() returned false for " + dir);

        for (String langCode : langCodes) {
            final String resourcePath = dir.getName() + "/" + langCode + ".yml";
            final File file = new File(dir, langCode + ".yml");
            final InputStream stream = plugin.getResource(resourcePath);

            if (stream != null) {
                FileUtils.copyInputStreamToFile(stream, file);
            }
        }
    }

    /* Creates the file when it is missing. */
    private static void ensureFile(Homestead plugin, File file, String resourceName) throws IOException {
        if (file.exists()) return;

        final InputStream stream = plugin.getResource(resourceName);
        if (stream == null) {
            Logger.info("Bundled resource '" + resourceName + "' not found in JAR.");
            return;
        }
        FileUtils.copyInputStreamToFile(stream, file);
    }

    /* Checks the resource files and fixes them. */
    private static void validateAndFix(
            Homestead plugin,
            String referenceResource,
            File targetFile,
            Set<String> filteredSubtrees) throws IOException {

        final ResourceValidator validator = new ResourceValidator(referenceResource, targetFile, filteredSubtrees);

        if (!validator.validate()) {
            Logger.warning("'" + targetFile.getName() + "' has missing keys, auto-fixing from defaults...");
            validator.fix();
            Logger.info("'" + targetFile.getName() + "' has been repaired.");
        }
    }

    /* Checks the folder and fixes its files. */
    private static void validateAndFixDirectory(
            Homestead plugin,
            File dir,
            Set<String> langCodes,
            Set<String> filteredSubtrees) throws IOException {

        if (!dir.isDirectory()) return;

        for (String langCode : langCodes) {
            final String resourcePath = dir.getName() + "/" + langCode + ".yml";
            final File targetFile = new File(dir, langCode + ".yml");

            if (!targetFile.exists()) {
                ensureFile(plugin, targetFile, resourcePath);
            }

            final ResourceValidator validator = new ResourceValidator(resourcePath, targetFile, filteredSubtrees);

            if (!validator.validate()) {
                Logger.warning("'" + targetFile.getName() + "' has missing keys, auto-fixing from defaults...");
                validator.fix();
                Logger.info("'" + targetFile.getName() + "' has been repaired.");
            }
        }
    }

    /* Creates a resource file from disk. */
    @FunctionalInterface
    private interface ResourceFileFactory {
        /* Creates a resource file. */
        ResourceFile create(File file) throws FileNotFoundException;
    }
}