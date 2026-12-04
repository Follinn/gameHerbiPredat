package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Проверки раскадровки и записи анимации.
 */
class AnimationExporterTest {

    private static SimulationConfig config() {
        return SimulationConfig.builder(10, 8).initialVegetationMax(3).build();
    }

    @Test
    void frameHasGridAndPanel() {
        Simulation simulation = new Simulation(1L, config());
        simulation.placeHerbivore(new Position(1, 1), 20, 0);
        simulation.placePredator(new Position(5, 5), 40, 0);
        FrameRenderer renderer = new FrameRenderer(config(), 10, 10);

        byte[] frame = renderer.render(simulation, simulation.snapshotStats(), 5, 5);

        assertEquals(renderer.width() * renderer.height(), frame.length);
        assertEquals(100, renderer.width());
        assertEquals(80 + 26, renderer.height());
        // клетка (1,1): центр занят травоядным
        int x = 1 * 10 + 5;
        int y = 1 * 10 + 5;
        assertEquals(FrameRenderer.HERBIVORE, frame[y * renderer.width() + x]);
        int px = 5 * 10 + 5;
        int py = 5 * 10 + 5;
        assertEquals(FrameRenderer.PREDATOR, frame[py * renderer.width() + px]);
        // панель снизу нарисована цветом подложки
        assertEquals(FrameRenderer.PANEL, frame[80 * renderer.width() + 2]);
    }

    @Test
    void grassColourGrowsWithLevel() {
        SimulationConfig config = config();
        FrameRenderer renderer = new FrameRenderer(config, 10, 10);
        Simulation simulation = new Simulation(1L, config);
        simulation.setVegetation(new Position(0, 0), 0);
        simulation.setVegetation(new Position(1, 0), 3);
        simulation.setVegetation(new Position(2, 0), 6);
        simulation.setVegetation(new Position(3, 0), 9);

        byte[] layer = renderer.renderGridLayer(simulation);
        int width = renderer.width();

        assertEquals(FrameRenderer.DIRT, layer[5 * width + 5]);
        int low = layer[5 * width + 15];
        int mid = layer[5 * width + 25];
        int high = layer[5 * width + 35];
        assertTrue(low != FrameRenderer.DIRT);
        assertTrue(mid != low);
        assertTrue(high != mid);
    }

    @Test
    void exportWritesRequestedNumberOfFrames(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("out.gif");
        AnimationExporter.Result result = AnimationExporter.export(5L, config(), 6, 2,
                12, 8, 5, file);

        assertTrue(Files.exists(file));
        assertTrue(Files.size(file) > 100);
        assertEquals(12, result.frames());
        assertEquals(80, result.width());
        assertEquals(64 + 26, result.height());
        assertEquals(0.6, result.seconds(), 1e-9);
        byte[] bytes = Files.readAllBytes(file);
        assertEquals("GIF89a", new String(bytes, 0, 6, StandardCharsets.US_ASCII));
        assertEquals(0x3B, bytes[bytes.length - 1] & 0xFF);
    }

    @Test
    void exportAdvancesExistingSimulation(@TempDir Path dir) throws IOException {
        Simulation simulation = new Simulation(9L, config());
        simulation.populateRandom(8, 3);
        int before = simulation.generation();

        AnimationExporter.Result result = AnimationExporter.export(simulation, 7, 8, 5,
                dir.resolve("adv.gif"));

        assertEquals(7, result.frames());
        assertEquals(before + 7, simulation.generation());
    }

    @Test
    void exportIsReproducibleForSameSeed(@TempDir Path dir) throws IOException {
        Path first = dir.resolve("a.gif");
        Path second = dir.resolve("b.gif");
        AnimationExporter.Result a = AnimationExporter.export(3L, config(), 10, 4, 5, 8, 5, first);
        AnimationExporter.export(3L, config(), 10, 4, 5, 8, 5, second);

        assertEquals(5, a.frames());
        org.junit.jupiter.api.Assertions.assertArrayEquals(
                Files.readAllBytes(first), Files.readAllBytes(second));

        Path other = dir.resolve("c.gif");
        AnimationExporter.export(4L, config(), 10, 4, 5, 8, 5, other);
        assertNotEquals(Files.size(first), -1);
        assertTrue(Files.mismatch(first, other) >= 0);
    }

    @Test
    void rejectsZeroGenerations(@TempDir Path dir) {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> AnimationExporter.export(1L, config(), 2, 1, 0, 8, 5,
                        dir.resolve("none.gif")));
    }

    @Test
    void waterIsDrawnInOwnColour() {
        SimulationConfig config = SimulationConfig.builder(12, 10).build();
        Simulation simulation = new Simulation(6L, config,
                ru.unik.oop.ecosystem.model.MapSpec.of(
                        ru.unik.oop.ecosystem.model.MapPreset.LAKES).withWaterShare(0.4));
        FrameRenderer renderer = new FrameRenderer(config, 10, 10);

        byte[] layer = renderer.renderGridLayer(simulation);
        int waterCells = 0;
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                if (simulation.grid().isWater(new Position(x, y))) {
                    waterCells++;
                    int px = x * 10 + 5;
                    int py = y * 10 + 5;
                    assertEquals(FrameRenderer.WATER, layer[py * renderer.width() + px]);
                }
            }
        }
        assertTrue(waterCells > 0);
    }

    @Test
    void frameRendererRejectsTinyCell() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new FrameRenderer(config(), 2, 5));
    }

    @Test
    void consoleRendersDigestAndGrid() {
        Simulation simulation = new Simulation(4L, config());
        simulation.populateRandom(5, 2);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ConsoleRenderer renderer = new ConsoleRenderer(false);

        out.writeBytes(renderer.renderGrid(simulation.grid(), simulation.creatures())
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("H"));
    }

    private int countImageDescriptors(byte[] gif) {
        int count = 0;
        for (int i = 0; i < gif.length; i++) {
            if ((gif[i] & 0xFF) == 0x2C) {
                count++;
            }
        }
        return count;
    }
}
