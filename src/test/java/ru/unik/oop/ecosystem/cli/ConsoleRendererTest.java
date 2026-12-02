package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.Event;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Проверки слоя вывода: текст без ANSI-кодов, понятные подписи, сводка событий.
 */
class ConsoleRendererTest {

    private final ConsoleRenderer renderer = new ConsoleRenderer(false);

    @Test
    void gridShowsCreaturesAndLegend() {
        Simulation simulation = new Simulation(1L,
                SimulationConfig.builder(4, 3).initialVegetationMax(0).vegetationGrowth(0).build());
        simulation.placeHerbivore(new Position(1, 1), 10, 0);
        simulation.placePredator(new Position(2, 0), 10, 0);

        String grid = renderer.renderGrid(simulation.grid(), simulation.creatures());

        assertTrue(grid.contains("H"));
        assertTrue(grid.contains("P"));
        assertEquals(4, grid.lines().count());
        assertFalse(grid.contains("\u001B"));
        assertTrue(renderer.renderLegend().contains("травоядное"));
    }

    @Test
    void panelShowsGenerationAndDelta() {
        GenerationStats before = new GenerationStats(1, 5, 2, 10, 1.0, 2.0, 0, 0);
        GenerationStats after = new GenerationStats(2, 7, 1, 12, 1.0, 2.0, 3, 1);

        String panel = renderer.renderStatsPanel(after,
                before, SimulationConfig.standard(4, 4));

        assertTrue(panel.contains("Поколение 2"));
        assertTrue(panel.contains("▲2"));
        assertTrue(panel.contains("▼1"));
    }

    @Test
    void digestSummarisesHuntsBirthsAndDeaths() {
        List<Event> events = List.of(
                new Event.AteCreature(2, 3, new Position(1, 1), 9),
                new Event.Born(2, 4, ru.unik.oop.ecosystem.model.Species.HERBIVORE,
                        new Position(0, 1)),
                new Event.Died(5, ru.unik.oop.ecosystem.model.Species.PREDATOR,
                        new Position(2, 2), Event.DeathCause.STARVATION));

        String digest = renderer.renderDigest(events);

        assertTrue(digest.contains("Охота (1)"));
        assertTrue(digest.contains("Потомство (1)"));
        assertTrue(digest.contains("Гибель (1)"));
        assertTrue(digest.contains("голод"));
    }

    @Test
    void digestHandlesEmptyGeneration() {
        assertTrue(renderer.renderDigest(List.of()).contains("Тишина"));
    }

    @Test
    void chartAndHistoryAreNotEmpty() {
        Simulation simulation = new Simulation(3L, SimulationConfig.standard(6, 6));
        simulation.populateRandom(4, 2);
        for (int i = 0; i < 5; i++) {
            simulation.step();
        }

        assertTrue(renderer.renderChart(simulation.history()).contains("травоядные"));
        assertTrue(renderer.renderHistory(simulation.history()).contains("пок."));
        assertTrue(renderer.renderStats(simulation.snapshotStats()).contains("Поколение 5"));
    }

    @Test
    void colorModeAddsAnsiCodes() {
        ConsoleRenderer colored = new ConsoleRenderer(true);
        Simulation simulation = new Simulation(1L, SimulationConfig.standard(3, 3));

        assertTrue(colored.renderGrid(simulation.grid(), simulation.creatures())
                .contains("\u001B["));
    }
}
