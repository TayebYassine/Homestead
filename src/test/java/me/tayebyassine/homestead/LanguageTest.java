package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.managers.LogManager;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Every sentence the code asks for is in the language files. There is no other language to fall back to. */
class LanguageTest {

    private static YamlConfiguration language(String name) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/languages/" + name + ".yml"));
    }

    private static Set<String> asked() throws Exception {
        final Set<String> keys = new TreeSet<>();
        final Pattern key = Pattern.compile("\"((?:commands|common|signs|input|formatters|logs|flags-info|command-descriptions)(?:\\.[\\w-]+)+)\"(?!\\s*\\+)");
        final Pattern chat = Pattern.compile("sendMessage\\(player, \"(chat\\.\\d+)\"\\)");
        final Pattern prompt = Pattern.compile("[pP]rompt\\w*\\((\\d+)");
        int prompts = 0;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                final String source = Files.readString(file);
                key.matcher(source).results().map(match -> match.group(1)).forEach(keys::add);
                chat.matcher(source).results().map(match -> "commands." + match.group(1)).forEach(keys::add);
                for (MatchResult match : prompt.matcher(source).results().toList()) {
                    prompts++;
                    for (String kind : new String[]{"title", "actionbar", "chat"}) keys.add("input." + match.group(1) + "." + kind);
                }
            }
        }
        assertTrue(prompts > 5, "prompts: " + prompts);
        keys.remove("logs.txt");
        for (LogManager.PredefinedLog log : LogManager.PredefinedLog.values()) keys.add("logs." + log.id);
        for (List<String> flags : List.of(PlayerFlag.getFlags(), WorldFlag.getFlags(), ControlFlag.getFlags())) {
            for (String flag : flags) keys.addAll(List.of("flags-info." + flag + ".type", "flags-info." + flag + ".description"));
        }
        return keys;
    }

    @Test
    void everySentenceTheCodeAsksForExists() throws Exception {
        final Set<String> keys = asked();
        assertTrue(keys.size() > 440, "keys: " + keys.size());
        assertTrue(keys.contains("commands.unclaim.adjacent_rule"));
        for (String name : new String[]{"en-US", "es-ES", "hu-HU"}) {
            final YamlConfiguration language = language(name);
            assertEquals(List.of(), keys.stream().filter(key -> !language.isSet(key)).toList(), name);
        }
    }

    @Test
    void theLanguagesHoldTheSameSentences() {
        final Set<String> english = language("en-US").getKeys(true);
        for (String name : new String[]{"es-ES", "hu-HU"}) assertEquals(english, language(name).getKeys(true), name);
    }
}
