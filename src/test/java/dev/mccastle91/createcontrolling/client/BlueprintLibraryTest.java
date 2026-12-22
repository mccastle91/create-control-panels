package dev.mccastle91.createcontrolling.client;

import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import net.minecraft.SharedConstants;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The folder of saved blueprints: safe names, whole files, and a list that survives whatever is in it. */
class BlueprintLibraryTest {

    @TempDir
    Path game;
    private static byte[] file;

    @BeforeAll
    static void bootstrap() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PanelElements.init();
        PanelLayout layout = new PanelLayout();
        layout.addElement(PanelElements.LAMP.create());
        file = BlueprintFile.encode(layout, VanillaRegistries.createLookup());
    }

    private Path folder() {
        return game.resolve("console_blueprints");
    }

    private BlueprintLibrary library() {
        return new BlueprintLibrary(folder());
    }

    @Test
    void namesAreMadeSafe() {
        assertEquals("ab", BlueprintLibrary.cleanName("../a/b"));
        assertEquals("Reactor desk", BlueprintLibrary.cleanName("  Reactor desk "));
        assertEquals("Poste élec", BlueprintLibrary.cleanName("Poste élec"));
        assertEquals("train_cab-2", BlueprintLibrary.cleanName("train_cab-2"));
        for (String refused : List.of("con", "LPT1", "...", ""))
            assertEquals("", BlueprintLibrary.cleanName(refused), refused);
        assertEquals("a".repeat(64), BlueprintLibrary.cleanName("a".repeat(80)));
    }

    @Test
    void savesAndReadsBack() throws Exception {
        BlueprintLibrary library = library();
        assertFalse(library.exists("Desk"));
        library.save("Desk", file);
        assertTrue(library.exists("Desk"));
        List<BlueprintLibrary.Entry> entries = library.list();
        assertEquals(1, entries.size());
        assertEquals("Desk", entries.get(0).name());
        assertEquals(1, entries.get(0).parts());
        assertArrayEquals(file, library.read(entries.get(0)));
        try (var left = Files.list(folder())) {
            assertEquals(1, left.count(), "no temporary file should stay behind");
        }
    }

    @Test
    void aNameDifferingOnlyInCaseIsTaken() throws Exception {
        BlueprintLibrary library = library();
        library.save("Desk", new byte[] { 1 });
        assertTrue(library.exists("desk"));
        library.save("desk", file);
        assertEquals(1, library.list().size(), "the file should have been written over");
        assertArrayEquals(file, library.read(library.list().get(0)));
    }

    @Test
    void listsByNameAndMarksBadFiles() throws Exception {
        BlueprintLibrary library = library();
        assertTrue(library.list().isEmpty());
        library.save("b", file);
        library.save("A", file);
        Files.write(folder().resolve("c.nbt"), new byte[] { 1, 2, 3 });
        Files.writeString(folder().resolve("notes.txt"), "not a blueprint");
        Files.createDirectory(folder().resolve("old.nbt"));
        assertEquals(List.of("A 1", "b 1", "c -1"),
                library.list().stream().map(entry -> entry.name() + " " + entry.parts()).toList());
    }

    @Test
    void theListSaysWhyAFileCantBeUsed() throws Exception {
        net.minecraft.nbt.CompoundTag root = new net.minecraft.nbt.CompoundTag();
        root.putInt("Format", BlueprintFile.FORMAT + 1);
        java.io.ByteArrayOutputStream newer = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.DataOutputStream(new java.util.zip.GZIPOutputStream(newer))) {
            net.minecraft.nbt.NbtIo.write(root, out);
        }
        library().save("fine", file);
        library().save("junk", new byte[] { 1, 2, 3 });
        library().save("newer", newer.toByteArray());
        assertEquals(java.util.Arrays.asList(null, BlueprintFile.Reason.UNREADABLE, BlueprintFile.Reason.NEWER),
                library().list().stream().map(BlueprintLibrary.Entry::problem).toList());
    }

    @Test
    void anOversizedFileIsNotReadIn() throws Exception {
        Files.createDirectories(folder());
        Files.write(folder().resolve("big.nbt"), new byte[5 * 1024 * 1024]);
        BlueprintLibrary.Entry big = library().list().get(0);
        assertEquals(-1, big.parts());
        assertEquals(BlueprintFile.Reason.TOO_LARGE,
                assertThrows(BlueprintFile.BadFile.class, () -> library().read(big)).reason());
    }
}
