package ru.unik.oop.ecosystem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavePathsTest {
    @Test
    void consoleAndWindowDefaultToWorldInProjectRoot() {
        assertTrue(Files.isRegularFile(SavePaths.DIRECTORY.resolve("pom.xml")));
        assertEquals(SavePaths.DIRECTORY.resolve("world.eco"), SavePaths.DEFAULT_FILE);
        assertEquals(SavePaths.DEFAULT_FILE, SavePaths.resolve(""));
    }

    @Test
    void simpleFileNameIsRelativeToProject() {
        assertEquals(SavePaths.DIRECTORY.resolve("мой мир.eco"), SavePaths.resolve("мой мир.eco"));
    }

    @Test
    void explicitPathsKeepTheirDirectory(@TempDir Path temp) {
        Path absolute = temp.resolve("поле.eco");
        Path relative = Path.of("saves", "поле.eco");
        assertEquals(absolute, SavePaths.resolve(absolute.toString()));
        assertEquals(relative, SavePaths.resolve(relative.toString()));
    }
}
