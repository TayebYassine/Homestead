package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Pays players, and remembers what could not be paid: the economy refused it, or nobody knows the player at the moment.
 * It is kept in {@code owed.yml} and tried again by a timer.
 */
public final class OwedMoney {
    private static final Object LOCK = new Object();

    private static YamlConfiguration owed;

    private OwedMoney() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Pay a player now, or later if that is not possible.
     *
     * @param playerId Player, or {@code null} for nobody.
     * @param amount Amount to pay.
     */
    public static void pay(UUID playerId, double amount) {
        if (playerId == null || !(amount > 0) || !Double.isFinite(amount)) {
            return;
        }

        if (!tryToPay(playerId, amount)) {
            Logger.warning("A payment of " + amount + " was not possible, it is kept in owed.yml and tried again.");
            add(playerId, amount);
        }
    }

    /**
     * Try to pay everything that is owed.
     */
    public static void payAll() {
        if (!Homestead.VAULT.isEconomyReady()) {
            return;
        }

        for (String key : keys()) {
            final double amount;

            synchronized (LOCK) {
                amount = owed.getDouble(key);
                owed.set(key, null);

                // It would be paid again after the next start.
                if (!save()) {
                    owed.set(key, amount);
                    return;
                }
            }

            if (amount > 0 && !tryToPay(UUID.fromString(key), amount)) {
                add(UUID.fromString(key), amount);
            }
        }
    }

    /**
     * @return What a player is owed.
     * @param playerId UUID of the player.
     */
    public static double get(UUID playerId) {
        synchronized (LOCK) {
            load();
            return owed.getDouble(playerId.toString());
        }
    }

    /* Returns the player IDs with owed money. */
    private static String[] keys() {
        synchronized (LOCK) {
            load();
            return owed.getKeys(false).toArray(String[]::new);
        }
    }

    /* Tries to pay the owed money. */
    private static boolean tryToPay(UUID playerId, double amount) {
        final OfflinePlayer player = Homestead.getInstance().getOfflinePlayerSync(playerId);

        return player != null && PlayerBank.deposit(player, amount);
    }

    /* Adds owed money for the player. */
    private static void add(UUID playerId, double amount) {
        synchronized (LOCK) {
            load();
            owed.set(playerId.toString(), owed.getDouble(playerId.toString()) + amount);
            save();
        }
    }

    /* Returns the file used for storage. */
    private static File file() {
        return new File(Homestead.getInstance().getDataFolder(), "owed.yml");
    }

    /* Loads the owed money file. */
    private static void load() {
        if (owed != null) {
            return;
        }

        YamlConfiguration loaded = new YamlConfiguration();

        try {
            if (file().exists()) loaded.load(file());
        } catch (IOException | InvalidConfigurationException e) {
            final File aside = new File(file().getPath() + ".unreadable-" + System.currentTimeMillis());
            Logger.error("owed.yml could not be read, it is kept as " + aside.getName() + ".");
            Logger.error(e);
            if (!file().renameTo(aside)) {
                throw new IllegalStateException("owed.yml could not be moved.");
            }
            loaded = new YamlConfiguration();
        }

        owed = loaded;
    }

    /* Saves the owed money file. */
    private static boolean save() {
        final File newFile = new File(file().getPath() + ".new");

        try {
            owed.save(newFile);
            Files.move(newFile.toPath(), file().toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            Logger.error(e);
            return false;
        }
    }
}
