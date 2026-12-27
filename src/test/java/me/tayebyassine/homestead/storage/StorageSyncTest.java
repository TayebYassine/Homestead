package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.Fixture;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.logs.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.FileDescriptor;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** The storages are on the disk before the old file is replaced. */
class StorageSyncTest {

    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;
    private Path file;

    @BeforeEach
    void start() {
        Fixture.reset();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        Mockito.doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        file = folder.resolve("storages.yml");
        StorageManager.init();
        StorageManager.createStorage(1, 9);
    }

    @AfterEach
    void stop() throws Exception {
        final Field config = StorageManager.class.getDeclaredField("storageConfig");
        config.setAccessible(true);
        config.set(null, null);
        final Field all = StorageManager.class.getDeclaredField("STORAGES");
        all.setAccessible(true);
        ((java.util.Map<?, ?>) all.get(null)).clear();
    }

    @Test
    void whatWasWrittenIsSyncedBeforeItIsMoved() throws Exception {
        final String before = Files.readString(file);
        final int[] syncs = {0};
        try (MockedStatic<StorageManager> storages = Mockito.mockStatic(StorageManager.class, Mockito.CALLS_REAL_METHODS)) {
            storages.when(() -> StorageManager.sync(Mockito.any())).thenAnswer(call -> {
                syncs[0]++;
                assertTrue(call.getArgument(0, FileDescriptor.class).valid());
                assertEquals(before, Files.readString(file), "not moved yet");
                assertTrue(Files.readString(folder.resolve("storages.yml.new")).contains("'2'"), "all of it is written");
                return call.callRealMethod();
            });
            StorageManager.createStorage(2, 9);
        }
        assertEquals(1, syncs[0]);
        assertNotEquals(before, Files.readString(file));
        assertFalse(Files.exists(folder.resolve("storages.yml.new")));
    }

    @Test
    void whatCannotBeSyncedIsNotMoved() throws Exception {
        final String before = Files.readString(file);
        try (MockedStatic<StorageManager> storages = Mockito.mockStatic(StorageManager.class, Mockito.CALLS_REAL_METHODS);
             MockedStatic<Logger> log = Mockito.mockStatic(Logger.class)) {
            storages.when(() -> StorageManager.sync(Mockito.any())).thenThrow(new IOException("test"));
            StorageManager.createStorage(2, 9);
            log.verify(() -> Logger.error(Mockito.any(IOException.class)));
        }
        assertEquals(before, Files.readString(file));
    }

    @Test
    void aClosedFileCannotBeSynced() {
        assertThrows(IOException.class, () -> StorageManager.sync(new FileDescriptor()));
    }
}
