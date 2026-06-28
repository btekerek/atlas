package com.atlas.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Handles serialization and deserialization of game state to disk.
 *
 * <p>Writes JSON files under a configurable directory (default:
 * {@code ~/.atlas/saves/}). Each save is a single file with the
 * {@code .atlas.json} extension.
 *
 * <p>Writes are atomic: the file is first written to a sibling temp
 * file and then moved into place with {@link StandardCopyOption#ATOMIC_MOVE}.
 * A crash during serialization therefore leaves the previous save intact
 * rather than truncated.
 *
 * <p>This class is stateless with respect to the game — it only knows
 * how to turn {@link SaveData} into bytes and back. Converting between
 * live services and {@link SaveData} is the job of
 * {@link GameStateMapper}.
 */
public final class SaveManager {

    /** Extension appended to every save file. */
    public static final String SAVE_EXTENSION = ".atlas.json";

    /** Stable name used for the single-slot quick save. */
    public static final String QUICK_SAVE_NAME = "quicksave";

    /** Timestamp format used when the caller wants a unique save name. */
    private static final DateTimeFormatter FILENAME_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /** Human-friendly timestamp used in the load-game screen. */
    private static final DateTimeFormatter DISPLAY_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path savesDir;
    private final Gson gson;

    /**
     * Creates a manager that reads and writes to the default location
     * ({@code ~/.atlas/saves/}).
     */
    public SaveManager() {
        this(defaultSavesDirectory());
    }

    /**
     * Creates a manager that reads and writes to the given directory.
     * The directory is created eagerly if it does not yet exist.
     */
    public SaveManager(Path savesDir) {
        this.savesDir = savesDir;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            Files.createDirectories(savesDir);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Could not create saves directory " + savesDir, e);
        }
    }

    /** Returns the directory this manager writes to. */
    public Path getSavesDirectory() {
        return savesDir;
    }

    /** Returns the default saves directory: {@code ~/.atlas/saves/}. */
    public static Path defaultSavesDirectory() {
        return Path.of(System.getProperty("user.home"), ".atlas", "saves");
    }

    // ----- Write -------------------------------------------------------

    /**
     * Saves the given snapshot under the quick-save slot, overwriting any
     * existing quick save.
     *
     * @return the path that was written
     */
    public Path quickSave(SaveData data) throws IOException {
        return save(data, QUICK_SAVE_NAME);
    }

    /**
     * Saves the given snapshot under the supplied name. Any illegal
     * filename characters are collapsed to underscores so callers can
     * pass user-entered names directly.
     *
     * @return the path that was written
     */
    public Path save(SaveData data, String name) throws IOException {
        if (data == null) {
            throw new IllegalArgumentException("SaveData must not be null");
        }
        Path target = pathFor(name);
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (Writer w = Files.newBufferedWriter(tmp)) {
            gson.toJson(data, w);
        }
        try {
            Files.move(tmp, target,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailed) {
            // Some filesystems (e.g. across mount points) don't support
            // atomic moves — fall back to a plain replace.
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    // ----- Read --------------------------------------------------------

    /**
     * Loads and parses a save file. Does not apply it to any services —
     * pass the result to {@link GameStateMapper#restore} for that.
     *
     * @throws IOException              if the file cannot be read
     * @throws JsonSyntaxException      if the file exists but is malformed
     * @throws IllegalArgumentException if the file is missing required fields
     */
    public SaveData load(Path file) throws IOException {
        try (Reader r = Files.newBufferedReader(file)) {
            SaveData data = gson.fromJson(r, SaveData.class);
            if (data == null) {
                throw new IllegalArgumentException(
                        "Save file is empty or unreadable: " + file);
            }
            return data;
        }
    }

    /**
     * Lists every save in the directory, newest first. Malformed files
     * are skipped silently rather than aborting the whole listing — a
     * corrupt quick save should not hide the user's other saves.
     */
    public List<SaveInfo> listSaves() {
        List<SaveInfo> out = new ArrayList<>();
        if (!Files.isDirectory(savesDir)) {
            return out;
        }
        try (var stream = Files.list(savesDir)) {
            stream.filter(p -> p.getFileName().toString().endsWith(SAVE_EXTENSION))
                  .forEach(p -> {
                      try {
                          SaveData data = load(p);
                          out.add(new SaveInfo(
                                  p,
                                  stripExtension(p.getFileName().toString()),
                                  Instant.ofEpochMilli(data.savedAtMillis()),
                                  data.economy().capital(),
                                  data.vehicles().size(),
                                  data.routes().size()));
                      } catch (Exception ignored) {
                          // Skip unreadable / malformed entries.
                      }
                  });
        } catch (IOException e) {
            // Directory disappeared between the isDirectory check and the
            // listing — treat as empty.
            return out;
        }
        out.sort(Comparator.comparing(SaveInfo::savedAt).reversed());
        return out;
    }

    /** Deletes the save at the given path, if it exists. */
    public void delete(Path file) throws IOException {
        Files.deleteIfExists(file);
    }

    // ----- Paths -------------------------------------------------------

    /**
     * Returns the path a save with the given name would be written to,
     * without creating it. Filename-unsafe characters are replaced.
     */
    public Path pathFor(String name) {
        return savesDir.resolve(sanitize(name) + SAVE_EXTENSION);
    }

    /**
     * Produces a filename-safe timestamped save name, useful when the
     * caller wants a guaranteed-unique slot (e.g. autosaves).
     */
    public static String timestampedName() {
        return "save-" + LocalDateTime.now().format(FILENAME_TIMESTAMP);
    }

    private static String sanitize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Save name must not be blank");
        }
        return name.trim().replaceAll("[^A-Za-z0-9._-]+", "_");
    }

    private static String stripExtension(String filename) {
        if (filename.endsWith(SAVE_EXTENSION)) {
            return filename.substring(0, filename.length() - SAVE_EXTENSION.length());
        }
        return filename;
    }

    // ----- Metadata record --------------------------------------------

    /**
     * Lightweight summary of a save file, used by the load-game screen
     * so it can render the list without parsing the full snapshot for
     * every row.
     */
    public record SaveInfo(
            Path path,
            String name,
            Instant savedAt,
            long capital,
            int vehicleCount,
            int routeCount) {

        /** Convenience for UI rendering. */
        public String displayTimestamp() {
            return DISPLAY_TIMESTAMP.format(
                    LocalDateTime.ofInstant(savedAt, ZoneId.systemDefault()));
        }
    }
}
