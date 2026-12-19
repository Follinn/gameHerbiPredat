package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.unik.oop.ecosystem.model.SimulationConfig;

class ConsoleAppTest {
    private String run(String commands) {
        var output = new ByteArrayOutputStream();
        var input = new ByteArrayInputStream(commands.getBytes(StandardCharsets.UTF_8));
        new ConsoleApp(SimulationConfig.standard(5, 3), 42, input,
                new PrintStream(output, true, StandardCharsets.UTF_8), false).run();
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void saveAndLoadFromConsole(@TempDir Path dir) {
        var file = dir.resolve("поколение 2.eco");
        String output = run("next 2\nsave " + file + "\nnewmap\nload " + file + "\nnext\n");
        assertTrue(output.contains("Сохранено поколение 2"));
        assertTrue(output.contains("Поколение 3"));
        assertTrue(Files.isRegularFile(file));
    }

    @Test
    void failedLoadPreservesTheCurrentGame(@TempDir Path dir) throws IOException {
        Path broken = Files.writeString(dir.resolve("broken.eco"), "неверный формат");
        Path expected = dir.resolve("expected.eco");
        Path actual = dir.resolve("actual.eco");
        run("next 4\nsave " + expected + "\n");
        String output = run("next 3\nload " + broken + "\nnext\nsave " + actual + "\n");

        assertTrue(output.contains("Ошибка:"));
        assertEquals(-1L, Files.mismatch(expected, actual));
    }

    @Test
    void savingTwiceRestoresTheLatestGeneration(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("world.eco");
        Path expected = dir.resolve("expected.eco");
        Path resumed = dir.resolve("resumed.eco");
        run("save " + file + "\nnext 3\nsave " + file + "\nnext\nsave " + expected + "\n");
        run("load " + file + "\nnext\nsave " + resumed + "\n");

        assertEquals(-1L, Files.mismatch(expected, resumed));
    }

    @Test
    void singleAndMultipleStepsAccumulate() {
        assertTrue(run("next\nnext 3\n").contains("Поколение 4"));
    }

    @Test
    void resizeStartsAtGenerationZero() {
        String output = run("next 4\nmapsize 2 7\n");
        assertTrue(output.contains("Решётка 7×2, зерно 42\nПоколение 0"));
    }

    @Test
    void newMapCanRepeatOrChangeSeed() {
        String output = run("next\nnewmap 42\nnext\nnewmap\n");
        String[] parts = output.split("> ");
        assertEquals(parts[1], parts[3]);
        assertTrue(output.contains("Решётка 5×3, зерно 43\nПоколение 0"));
    }

    @Test
    void invalidCommandsKeepTheCurrentGame() {
        String output = run("next\nmapsize 0 3\nnext -1\nnext\n");
        assertEquals(2, output.split("Ошибка:", -1).length - 1);
        assertTrue(output.contains("Поколение 2"));
    }
}
