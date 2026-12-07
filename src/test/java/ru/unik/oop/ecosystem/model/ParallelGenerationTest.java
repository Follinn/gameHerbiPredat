package ru.unik.oop.ecosystem.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ParallelGenerationTest {
    @TempDir Path directory;

    private void assertSameState(Simulation expected, Simulation actual) throws IOException {
        Path first = directory.resolve("a.eco");
        Path second = directory.resolve("b.eco");
        expected.save(first);
        actual.save(second);
        assertEquals(-1L, Files.mismatch(first, second));
        // Занятость клеток восстанавливается из координат и отдельно в файл не пишется.
        for (int y = 0; y < expected.grid().height(); y++) {
            for (int x = 0; x < expected.grid().width(); x++) {
                Position p = new Position(x, y);
                assertEquals(expected.grid().occupantAt(p), actual.grid().occupantAt(p));
            }
        }
    }

    @Test
    void sameStepsOnUnequalStripesAndShortBoards() throws IOException {
        try (var pool = new StripeExecutor(8)) {
            for (int height : new int[]{1, 3, 17}) {
                for (long seed : new long[]{0, 42, -7}) {
                    var config = SimulationConfig.standard(9, height);
                    var one = new Simulation(seed, config);
                    var eight = new Simulation(seed, config);
                    one.populateRandom(8, 3);
                    eight.populateRandom(8, 3);
                    for (int i = 0; i < 10; i++) {
                        assertEquals(one.step(), eight.step(pool));
                        assertSameState(one, eight);
                    }
                }
            }
        }
    }

    @Test
    void huntAcrossStripeBoundaryResolvesContestedPreyOnce() {
        var game = new Simulation(42, SimulationConfig.standard(1, 8));
        Position preyCell = new Position(0, 3);
        int prey = game.placeCreature(Species.HERBIVORE, preyCell, 15, 0);
        int first = game.placeCreature(Species.PREDATOR, new Position(0, 2), 25, 0);
        game.placeCreature(Species.PREDATOR, new Position(0, 4), 25, 0);
        try (var pool = new StripeExecutor(8)) {
            var result = game.step(pool);
            assertEquals(1, result.stats().deaths());
            assertEquals(1, result.events().stream().filter(Event.AteCreature.class::isInstance).count());
            assertTrue(game.creature(prey).isEmpty());
            assertEquals(first, game.grid().occupantAt(preyCell));
            assertEquals(-1, game.grid().occupantAt(new Position(0, 2)));
        }
    }

    @Test
    void loadedCustomGameContinuesInAnotherThreadMode() throws IOException {
        var config = SimulationConfig.standard(12, 9).withVegetationGrowth(2)
                .withPredator(SpeciesRules.predator().withMetabolism(4));
        var one = new Simulation(-1729, config);
        one.populateRandom(15, 4);
        for (int i = 0; i < 6; i++) {
            one.step();
        }
        Path path = directory.resolve("save.eco");
        one.save(path);
        var loaded = Simulation.load(path);
        assertEquals(config, loaded.config());
        assertEquals(one.history(), loaded.history());
        assertSameState(one, loaded);
        try (var pool = new StripeExecutor(8)) {
            for (int i = 0; i < 20; i++) {
                assertEquals(one.step(), loaded.step(pool));
            }
        }
        assertSameState(one, loaded);
    }

    @Test
    void truncatedSnapshotRejected() throws IOException {
        Path path = directory.resolve("broken.eco");
        new Simulation(1, SimulationConfig.standard(4, 5)).save(path);
        try (var channel = java.nio.channels.FileChannel.open(path, java.nio.file.StandardOpenOption.WRITE)) {
            channel.truncate(channel.size() - 3);
        }
        assertThrows(IOException.class, () -> Simulation.load(path));
    }
}
