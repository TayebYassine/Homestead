package me.tayebyassine.homestead.utility.player;

import org.bukkit.Sound;
import org.bukkit.entity.Player;

/* Plays plugin sounds. */
public final class PlayerSound {
    private PlayerSound() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Plays the sound. */
    public static void play(Player player, PredefinedSound sound) {
        player.playSound(player.getLocation(), sound.getSound(), sound.getVolume(), sound.getPitch());
    }

    /* Plays the sound for the player. */
    public static void play(Player player, Sound sound) {
        player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
    }

    /* Common plugin sound effects. */
    public enum PredefinedSound {
        SUCCESS(Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f),
        DENIED(Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f),
        CLICK(Sound.BLOCK_LEVER_CLICK, 1.0f, 1.0f),
        TELEPORT(Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);

        private final Sound sound;
        private final float volume;
        private final float pitch;

        /* Creates a new PredefinedSound instance. */
        PredefinedSound(Sound sound, float volume, float pitch) {
            this.sound = sound;
            this.volume = volume;
            this.pitch = pitch;
        }

        /* Returns the sound. */
        public Sound getSound() {
            return sound;
        }

        /* Returns the volume. */
        public float getVolume() {
            return volume;
        }

        /* Returns the pitch. */
        public float getPitch() {
            return pitch;
        }
    }
}
