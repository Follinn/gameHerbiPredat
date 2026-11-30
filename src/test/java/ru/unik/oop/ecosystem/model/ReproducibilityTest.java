package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Проверки воспроизводимости: одно зерно — одна и та же партия.
 */
class ReproducibilityTest {

    private static String signature(Simulation simulation) {
        StringBuilder builder = new StringBuilder();
        for (Creature creature : simulation.creatures()) {
            builder.append(creature).append('|');
        }
        return builder.toString();
    }

    @Test
    void sameSeedProducesSameStatsAndState() {
        Simulation first = new Simulation(777L, SimulationConfig.standard(12, 12));
        Simulation second = new Simulation(777L, SimulationConfig.standard(12, 12));
        first.populateRandom(10, 4);
        second.populateRandom(10, 4);

        for (int i = 0; i < 30; i++) {
            assertEquals(first.step().stats(), second.step().stats());
        }

        assertEquals(first.history(), second.history());
        assertEquals(signature(first), signature(second));
    }

    @Test
    void sameSeedProducesSameEventSequence() {
        Simulation first = new Simulation(99L, SimulationConfig.standard(10, 10));
        Simulation second = new Simulation(99L, SimulationConfig.standard(10, 10));
        first.populateRandom(8, 3);
        second.populateRandom(8, 3);

        for (int i = 0; i < 10; i++) {
            List<Event> firstEvents = first.step().events();
            List<Event> secondEvents = second.step().events();
            assertEquals(firstEvents, secondEvents);
        }
    }

    @Test
    void differentSeedsProduceDifferentGames() {
        Simulation first = new Simulation(1L, SimulationConfig.standard(20, 20));
        Simulation second = new Simulation(2L, SimulationConfig.standard(20, 20));
        first.populateRandom(15, 5);
        second.populateRandom(15, 5);

        for (int i = 0; i < 30; i++) {
            first.step();
            second.step();
        }

        assertNotEquals(signature(first), signature(second));
    }

    @Test
    void historyHasOneEntryPerGeneration() {
        Simulation simulation = new Simulation(5L, SimulationConfig.standard(8, 8));
        simulation.populateRandom(4, 2);

        for (int i = 0; i < 12; i++) {
            simulation.step();
        }

        List<GenerationStats> history = simulation.history();
        assertEquals(12, history.size());
        for (int i = 0; i < history.size(); i++) {
            assertEquals(i + 1, history.get(i).generation());
        }
    }
}
