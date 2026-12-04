package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.unik.oop.ecosystem.model.MapPreset;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Проверки раскадровки и записи анимации.
 */
class AnimationExporterTest {

    private static SimulationConfig config() {
        return SimulationConfig.standard(10, 8);
    }

    @Test
    void frameHasGridAndPanel() {
        Simulation simulation = new Simulation(1, config(), MapSpec.empty());
        simulation.placeCreature(ru.unik.oop.ecosystem.model.Species.HERBIVORE,
                new Position(1, 1), 20, 0);
        FrameRenderer renderer = new FrameRenderer(config(), 10, 10);

        byte[] frame = renderer.render(simulation, simulation.snapshotStats(), 5, 5);

        assertEquals(renderer.width() * renderer.height(), frame.length);
        assertEquals(100, renderer.width());
        assertEquals(80 + 22, renderer.height());
        int herbivore = frame[(1 * 10 + 6) * renderer.width() + (1 * 10 + 6)];
        assertEquals(FrameRenderer.HERBIVORE, herbivore);
        assertEquals(FrameRenderer.PANEL, frame[82 * renderer.width() + 2]);
    }

    @Test
    void waterAndGrassHaveOwnColours() {
        SimulationConfig config = config();
        Simulation simulation = new Simulation(6, config,
                MapSpec.of(MapPreset.LAKES).withWater(0.4));
        FrameRenderer renderer = new FrameRenderer(config, 10, 10);

        byte[] layer = renderer.renderGridLayer(simulation);
        int water = 0;
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                if (simulation.grid().isWater(new Position(x, y))) {
                    water++;
                    int index = (y * 10 + 5) * renderer.width() + (x * 10 + 5);
                    assertEquals(FrameRenderer.WATER, layer[index]);
                }
            }
        }
        assertTrue(water > 0);
    }

    @Test
    void exportWritesAllFrames(@TempDir Path dir) throws IOException {
        Simulation simulation = new Simulation(5, config());
        simulation.populateRandom(6, 2);

        AnimationExporter.Result result = AnimationExporter.export(simulation, 12, 8, 5,
                dir.resolve("out.gif"));

        assertTrue(Files.exists(result.file()));
        assertEquals(12, result.frames());
        assertEquals(80, result.width());
        assertEquals(64 + 22, result.height());
        assertEquals(0.6, result.seconds(), 1e-9);
        byte[] bytes = Files.readAllBytes(result.file());
        assertEquals("GIF89a", new String(bytes, 0, 6, StandardCharsets.US_ASCII));
        assertEquals(0x3B, bytes[bytes.length - 1] & 0xFF);
    }

    @Test
    void exportAdvancesSimulation(@TempDir Path dir) throws IOException {
        Simulation simulation = new Simulation(9, config());
        simulation.populateRandom(8, 3);

        AnimationExporter.export(simulation, 7, 8, 5, dir.resolve("adv.gif"));

        assertEquals(7, simulation.generation());
    }

    @Test
    void exportIsReproducible(@TempDir Path dir) throws IOException {
        Path first = dir.resolve("a.gif");
        Path second = dir.resolve("b.gif");

        Simulation one = new Simulation(3, config());
        one.populateRandom(10, 4);
        AnimationExporter.export(one, 5, 8, 5, first);

        Simulation two = new Simulation(3, config());
        two.populateRandom(10, 4);
        AnimationExporter.export(two, 5, 8, 5, second);

        assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));
    }

    @Test
    void rejectsZeroGenerations(@TempDir Path dir) {
        Simulation simulation = new Simulation(1, config());
        assertThrows(IllegalArgumentException.class,
                () -> AnimationExporter.export(simulation, 0, 8, 5, dir.resolve("none.gif")));
    }

    @Test
    void rejectsTinyCell() {
        assertThrows(IllegalArgumentException.class, () -> new FrameRenderer(config(), 2, 5));
    }
}
