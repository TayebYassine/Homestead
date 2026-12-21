package me.tayebyassine.homestead.util.minecraft.weather;

import java.util.List;

/* Weather override options. */
public final class RegionWeather {
    public final static int SERVER = 0;
    public final static int CLEAR = 1;
    public final static int RAIN = 2;

    /* Creates a new RegionWeather instance. */
    private RegionWeather() {
    }

    /* Returns all entries. */
    public static List<String> getAll() {
        return List.of("Server", "Clear", "Rain");
    }

    /* Returns the next option. */
    public static int next(int current) {
        return switch (current) {
            case SERVER -> CLEAR;
            case CLEAR -> RAIN;
            case RAIN -> SERVER;
            default -> SERVER;
        };
    }

    /* Converts a stored value to a weather option. */
    public static String from(int weather) {
        return switch (weather) {
            case SERVER -> "Server";
            case CLEAR -> "Clear";
            case RAIN -> "Rain";
            default -> "Server";
        };
    }

    /* Parses the input. */
    public static int parse(String weather) {
        return switch (weather) {
            case "Server" -> SERVER;
            case "Clear" -> CLEAR;
            case "Rain" -> RAIN;
            default -> -1;
        };
    }
}
