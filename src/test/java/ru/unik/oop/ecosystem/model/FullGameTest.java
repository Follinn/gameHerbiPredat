package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Полная партия из зафиксированного зерна и вырожденные случаи.
 *
 * <p>Ожидаемые числа получены запуском той же конфигурации: тест замечает
 * любое изменение правил.</p>
 */
class FullGameTest {

    private static Simulation runFixedGame() {
        Simulation simulation = new Simulation(2024, SimulationConfig.standard(20, 14));
        simulation.populateRandom(30, 8);
        for (int i = 0; i < 40; i++) {
            simulation.step();
        }
        return simulation;
    }

    @Test
    void fixedSeedGivesFixedResult() {
        GenerationStats stats = runFixedGame().snapshotStats();

        assertEquals(40, stats.generation());
        assertEquals(228, stats.herbivores());
        assertEquals(4, stats.predators());
        assertEquals(352, stats.vegetation());
        assertEquals(40, runFixedGame().history().size());
    }

    @Test
    void sameSeedRepeatsWholeGame() {
        Simulation first = runFixedGame();
        Simulation second = runFixedGame();

        assertEquals(first.history(), second.history());
        assertEquals(first.creatures().size(), second.creatures().size());
    }

    @Test
    void predatorsDieWithoutPreyAndGameContinues() {
        Simulation simulation = new Simulation(7, SimulationConfig.standard(8, 8));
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
    void emptyMapGrowsGrassWithoutEvents() {
        Simulation simulation = new Simulation(11, SimulationConfig.standard(6, 6),
                MapSpec.empty());

        GenerationResult result = simulation.step();

        assertTrue(result.events().isEmpty());
        assertEquals(0, result.stats().creatures());
        assertEquals(36, result.stats().vegetation());
    }
}
