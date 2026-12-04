package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.Event;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Проверки текстового вывода.
 */
class ConsoleRendererTest {

    private final ConsoleRenderer renderer = new ConsoleRenderer(false);

    @Test
    void gridShowsCreaturesAndWater() {
        Simulation simulation = new Simulation(1, SimulationConfig.standard(6, 4),
                MapSpec.empty());
        simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 10, 0);
        simulation.placeCreature(Species.PREDATOR, new Position(2, 0), 10, 0);

        String grid = renderer.renderGrid(simulation.grid(), simulation.creatures());

        assertTrue(grid.contains("H"));
        assertTrue(grid.contains("P"));
        assertFalse(grid.contains("\u001B"));
        assertEquals(5, grid.lines().count());
    }

    @Test
    void legendExplainsSymbols() {
        String legend = renderer.renderLegend();
        assertTrue(legend.contains("травоядное"));
        assertTrue(legend.contains("вода"));
    }

    @Test
    void panelShowsGenerationAndChange() {
        GenerationStats before = new GenerationStats(1, 5, 2, 10, 1, 2, 0, 0);
        GenerationStats after = new GenerationStats(2, 7, 1, 12, 1, 2, 3, 1);

        String panel = renderer.renderPanel(after, before, SimulationConfig.standard(4, 4));

        assertTrue(panel.contains("Поколение 2"));
        assertTrue(panel.contains("▲2"));
        assertTrue(panel.contains("▼1"));
    }

    @Test
    void digestSummarisesEvents() {
        List<Event> events = List.of(
                new Event.AteCreature(2, 3, new Position(1, 1), 9),
                new Event.Born(2, 4, Species.HERBIVORE, new Position(0, 1)),
                new Event.Died(5, Species.PREDATOR, new Position(2, 2),
                        Event.DeathCause.STARVATION));

        String digest = renderer.renderDigest(events);

        assertTrue(digest.contains("Охота (1)"));
        assertTrue(digest.contains("Потомство (1)"));
        assertTrue(digest.contains("Гибель (1)"));
        assertTrue(digest.contains("голод"));
    }

    @Test
    void digestHandlesQuietGeneration() {
        assertTrue(renderer.renderDigest(List.of()).contains("Никто"));
    }

    @Test
    void historyChartAndStatsAreFilled() {
        Simulation simulation = new Simulation(3, SimulationConfig.standard(6, 6));
        simulation.populateRandom(4, 2);
        for (int i = 0; i < 5; i++) {
            simulation.step();
        }

        assertTrue(renderer.renderHistory(simulation.history()).contains("пок."));
        assertTrue(renderer.renderChart(simulation.history()).contains("травоядные"));
        assertTrue(renderer.renderStats(simulation.snapshotStats()).contains("Поколение 5"));
    }

    @Test
    void colorModeAddsEscapeCodes() {
        ConsoleRenderer colored = new ConsoleRenderer(true);
        Simulation simulation = new Simulation(1, SimulationConfig.standard(3, 3));

        assertTrue(colored.renderGrid(simulation.grid(), simulation.creatures())
                .contains("\u001B["));
    }
}
