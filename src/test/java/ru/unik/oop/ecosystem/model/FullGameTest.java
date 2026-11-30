package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Полная партия из зафиксированного зерна и вырожденные случаи.
 *
 * <p>Ожидаемые числа получены запуском этой же конфигурации и зерна:
 * они фиксируют поведение модели, чтобы изменения правил были заметны.</p>
 */
class FullGameTest {

    @Test
    void fullGameFromFixedSeed() {
        Simulation simulation = new Simulation(2024L, SimulationConfig.standard(12, 12));
        simulation.populateRandom(8, 4);

        for (int i = 0; i < 30; i++) {
            simulation.step();
        }

        GenerationStats stats = simulation.snapshotStats();
        assertEquals(30, stats.generation());
        assertEquals(35, stats.herbivores());
        assertEquals(5, stats.predators());
        assertEquals(1176, stats.vegetation());
        assertEquals(19.714285714285715, stats.herbivoreEnergy(), 1e-9);
        assertEquals(47.4, stats.predatorEnergy(), 1e-9);
        assertEquals(30, simulation.history().size());
    }

    @Test
    void fullGameRepeatsAfterRestartWithSameSeed() {
        Simulation first = runFixedGame();
        Simulation second = runFixedGame();

        assertEquals(first.history(), second.history());
        assertEquals(first.creatures().size(), second.creatures().size());
    }

    @Test
    void predatorsDieOutWithoutPreyButSimulationContinues() {
        Simulation simulation = new Simulation(7L, SimulationConfig.standard(8, 8));
        simulation.populateRandom(0, 3);

        for (int i = 0; i < 60; i++) {
            simulation.step();
        }

        GenerationStats stats = simulation.snapshotStats();
        assertEquals(0, stats.predators());
        assertTrue(stats.vegetation() > 0);
        assertEquals(60, stats.generation());
    }

    @Test
    void emptyGridRunsWithoutEvents() {
        SimulationConfig config = SimulationConfig.builder(6, 6)
                .initialVegetationMax(0)
                .vegetationGrowth(1)
                .build();
        Simulation simulation = new Simulation(11L, config);

        GenerationResult result = simulation.step();

        assertTrue(result.events().isEmpty());
        assertEquals(0, result.stats().totalCreatures());
        assertEquals(36, result.stats().vegetation());
    }

    private Simulation runFixedGame() {
        Simulation simulation = new Simulation(2024L, SimulationConfig.standard(12, 12));
        simulation.populateRandom(8, 4);
        for (int i = 0; i < 30; i++) {
            simulation.step();
        }
        return simulation;
    }
}
