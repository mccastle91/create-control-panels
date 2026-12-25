package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The folder of saved console blueprints, one {@link BlueprintFile} each,
 * named as the player named them. It is the player's own folder: files come
 * and go in it by hand, and anything may be in it.
 */
public final class BlueprintLibrary {

    public static final String FOLDER = "console_blueprints";
    public static final int MAX_NAME_LENGTH = 64;
    private static final String EXTENSION = ".nbt";
    /** Names Windows keeps for devices, whatever the extension. */
    private static final Pattern RESERVED = Pattern.compile("(?i)con|prn|aux|nul|com[0-9]|lpt[0-9]");

    /** A file in the folder. One that can't be used has -1 {@code parts} and says why in {@code problem}. */
    public record Entry(String name, Path path, int parts, @Nullable BlueprintFile.Reason problem) {

        public boolean readable() {
            return problem == null;
        }
    }

    private final Path folder;

    public BlueprintLibrary(Path folder) {
        this.folder = folder;
    }

    /** The folder, made if it isn't there yet. */
    public Path folder() throws IOException {
        return Files.createDirectories(folder);
    }

    /**
     * What a typed name is saved as: letters, digits, spaces, {@code _} and
     * {@code -}, so it is a plain file name on every system. Empty if nothing
     * usable is left.
     */
    public static String cleanName(String typed) {
        StringBuilder clean = new StringBuilder();
        Normalizer.normalize(typed, Normalizer.Form.NFC).codePoints()
                .filter(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-')
                .forEach(clean::appendCodePoint);
        String name = clean.toString().strip();
        if (name.codePointCount(0, name.length()) > MAX_NAME_LENGTH)
            name = name.substring(0, name.offsetByCodePoints(0, MAX_NAME_LENGTH)).strip();
        return RESERVED.matcher(name).matches() ? "" : name;
    }

    public boolean exists(String name) throws IOException {
        return find(name) != null;
    }

    /** Writes the file under that (clean) name, over the one that has it. */
    public void save(String name, byte[] file) throws IOException {
        Path existing = find(name);
        Path target = existing != null ? existing : folder().resolve(name + EXTENSION);
        // written beside it first, so a crash never leaves half a blueprint
        Path half = Files.createTempFile(folder(), "saving", ".tmp");
        try {
            Files.write(half, file);
            try {
                Files.move(half, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(half, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(half);
        }
    }

    /** Every blueprint file, by name. */
    public List<Entry> list() throws IOException {
        List<Entry> entries = new ArrayList<>();
        for (Path path : files()) {
            int parts = -1;
            BlueprintFile.Reason problem = null;
            try {
                parts = BlueprintFile.partCount(read(path));
            } catch (BlueprintFile.BadFile e) {
                problem = e.reason();
            } catch (IOException e) {
                problem = BlueprintFile.Reason.UNREADABLE;
            }
            entries.add(new Entry(nameOf(path), path, parts, problem));
        }
        entries.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        return entries;
    }

    public byte[] read(Entry entry) throws IOException, BlueprintFile.BadFile {
        return read(entry.path());
    }

    /** At most one byte past the limit is read, enough for the file to be refused as too large. */
    private static byte[] read(Path path) throws IOException, BlueprintFile.BadFile {
        try (InputStream in = Files.newInputStream(path)) {
            byte[] file = in.readNBytes(BlueprintFile.MAX_FILE_BYTES + 1);
            BlueprintFile.checkSize(file);
            return file;
        }
    }

    /** The file with that name, whatever its case: on some systems they are the same file, on none are they told apart easily. */
    @Nullable
    private Path find(String name) throws IOException {
        for (Path path : files())
            if (nameOf(path).equalsIgnoreCase(name))
                return path;
        return null;
    }

    private List<Path> files() throws IOException {
        if (!Files.isDirectory(folder))
            return List.of();
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION))
                    .filter(Files::isRegularFile).toList();
        } catch (UncheckedIOException e) {
            throw e.getCause(); // the disk failed part way through the listing
        }
    }

    private static String nameOf(Path path) {
        String file = path.getFileName().toString();
        return file.substring(0, file.length() - EXTENSION.length());
    }
}
