package com.atlas.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SaveManagerTest {

    @Test
    void pathForSanitizesUnsafeCharacters(@TempDir Path tmp) {
        SaveManager manager = new SaveManager(tmp);

        Path path = manager.pathFor("my save:*?/name");

        assertEquals("my_save_name" + SaveManager.SAVE_EXTENSION, path.getFileName().toString());
    }

    @Test
    void pathForRejectsBlankName(@TempDir Path tmp) {
        SaveManager manager = new SaveManager(tmp);

        assertThrows(IllegalArgumentException.class, () -> manager.pathFor("   "));
    }

    @Test
    void quickSaveWritesToKnownSlot(@TempDir Path tmp) throws Exception {
        SaveManager manager = new SaveManager(tmp);
        SaveData save = minimalSave();

        Path out = manager.quickSave(save);

        assertTrue(Files.exists(out));
        assertTrue(out.getFileName().toString().startsWith(SaveManager.QUICK_SAVE_NAME));
    }

    @Test
    void listSavesSkipsMalformedEntries(@TempDir Path tmp) throws Exception {
        SaveManager manager = new SaveManager(tmp);
        manager.save(minimalSave(), "good");

        Path bad = tmp.resolve("bad" + SaveManager.SAVE_EXTENSION);
        Files.writeString(bad, "{not valid json");

        List<SaveManager.SaveInfo> saves = manager.listSaves();

        assertEquals(1, saves.size());
        assertEquals("good", saves.get(0).name());
    }

    @Test
    void deleteRemovesExistingFile(@TempDir Path tmp) throws Exception {
        SaveManager manager = new SaveManager(tmp);
        Path file = manager.save(minimalSave(), "to-delete");

        manager.delete(file);

        assertFalse(Files.exists(file));
    }

    @Test
    void saveInfoDisplayTimestampIsFormatted() {
        SaveManager.SaveInfo info = new SaveManager.SaveInfo(
                Path.of("x"),
                "demo",
                Instant.ofEpochMilli(0),
                100,
                2,
                3);

        String display = info.displayTimestamp();

        assertTrue(display.contains("1970"));
        assertTrue(display.contains(":"));
    }

    @Test
    void timestampedNameHasExpectedPrefix() {
        String name = SaveManager.timestampedName();

        assertTrue(name.startsWith("save-"));
        assertTrue(name.length() > "save-".length());
    }

    private static SaveData minimalSave() {
        String[][] tiles = new String[][] { { "EMPTY" } };
        int[][] trees = new int[][] { { 0 } };

        return new SaveData(
                SaveData.CURRENT_VERSION,
                1L,
                new SaveData.MapData(1, 1, tiles, trees),
                new SaveData.EconomyData(100L, false, List.of()),
                new SaveData.ClockData("PAUSED", 0L),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                1,
                1);
    }
}
