package edu.chronicle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChronicleCliTest {
    @TempDir Path directory;

    private String run(Path file, String... args) throws Exception {
        String previousFile = System.getProperty("chronicle.file");
        PrintStream previousOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            System.setProperty("chronicle.file", file.toString());
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8.name()));
            ChronicleCli.run(args);
        } finally {
            System.setOut(previousOut);
            if (previousFile == null) {
                System.clearProperty("chronicle.file");
            } else {
                System.setProperty("chronicle.file", previousFile);
            }
        }
        return buffer.toString(StandardCharsets.UTF_8.name());
    }

    private String lines(List<String> entries) {
        return String.join(System.lineSeparator(), entries) + System.lineSeparator();
    }

    @Test void listWithoutLimitPrintsAllEntries() throws Exception {
        Path file = directory.resolve("journal.txt");
        List<String> entries = List.of("[2026-01-01T00:00:00Z] first",
                "[2026-01-01T00:00:01Z] second", "[2026-01-01T00:00:02Z] third");
        Files.write(file, entries, StandardCharsets.UTF_8);
        assertEquals(lines(entries), run(file, "list"));
    }

    @Test void listLimitPrintsLastEntriesInFileOrder() throws Exception {
        Path file = directory.resolve("journal.txt");
        List<String> entries = List.of("[2026-01-01T00:00:00Z] first",
                "[2026-01-01T00:00:01Z] second", "[2026-01-01T00:00:02Z] third",
                "[2026-01-01T00:00:03Z] fourth");
        Files.write(file, entries, StandardCharsets.UTF_8);
        assertEquals(lines(entries.subList(2, 4)), run(file, "list", "--limit", "2"));
    }

    @Test void listLimitLargerThanJournalPrintsAllEntries() throws Exception {
        Path file = directory.resolve("journal.txt");
        List<String> entries = List.of("[2026-01-01T00:00:00Z] first",
                "[2026-01-01T00:00:01Z] second");
        Files.write(file, entries, StandardCharsets.UTF_8);
        assertEquals(lines(entries), run(file, "list", "--limit", "10"));
    }

    @Test void emptyOrMissingJournalWithLimitPrintsNothingAndStaysUntouched() throws Exception {
        Path missing = directory.resolve("missing.txt");
        assertEquals("", run(missing, "list", "--limit", "3"));
        assertFalse(Files.exists(missing));

        Path empty = directory.resolve("empty.txt");
        Files.write(empty, new byte[0]);
        assertEquals("", run(empty, "list", "--limit", "3"));
        assertEquals(0, Files.size(empty));
    }

    @Test void listLimitReadsOnlyActiveJournalWithoutModifyingIt() throws Exception {
        Path file = directory.resolve("journal.txt");
        List<String> active = List.of("[2026-01-02T00:00:00Z] active first",
                "[2026-01-02T00:00:01Z] active second");
        Files.write(file, active, StandardCharsets.UTF_8);
        Path archive = directory.resolve("journal.txt.1");
        String archiveText = "[2026-01-01T00:00:00Z] archived entry\n";
        Files.writeString(archive, archiveText, StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file);

        assertEquals(lines(active), run(file, "list", "--limit", "2"));
        assertArrayEquals(before, Files.readAllBytes(file));
        assertEquals(archiveText, Files.readString(archive, StandardCharsets.UTF_8));
    }

    @Test void listRejectsInvalidLimits() {
        Path file = directory.resolve("journal.txt");
        for (String[] args : List.of(
                new String[] {"list", "--limit", "0"},
                new String[] {"list", "--limit", "-1"},
                new String[] {"list", "--limit", "abc"},
                new String[] {"list", "--limit"},
                new String[] {"list", "--limit", "2", "extra"},
                new String[] {"list", "extra"})) {
            assertThrows(IllegalArgumentException.class, () -> run(file, args));
        }
    }
}
