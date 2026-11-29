package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Проверки правил питания, старения, гибели и размножения.
 */
class RulesTest {

    private static SimulationConfig.Builder base() {
        return SimulationConfig.builder(5, 5)
                .initialVegetationMax(0)
                .vegetationGrowth(0);
    }

    @Test
    void herbivoreEatsVegetationAndGainsEnergy() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.setVegetation(new Position(2, 2), 5);
        int id = simulation.placeHerbivore(new Position(2, 1), 20, 0);

        GenerationResult result = simulation.step();

        // 20 + 3 * 2 - 2 = 24
        assertEquals(24, simulation.creature(id).orElseThrow().energy());
        assertEquals(2, simulation.grid().vegetationAt(new Position(2, 2)));
        assertEquals(new Position(2, 2), simulation.creature(id).orElseThrow().position());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.AtePlant eaten && eaten.amount() == 3
                        && eaten.energyGained() == 6));
    }

    @Test
    void herbivoreStaysWhenNoVegetationAround() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placeHerbivore(new Position(2, 2), 20, 0);

        GenerationResult result = simulation.step();

        assertEquals(new Position(2, 2), simulation.creature(id).orElseThrow().position());
        assertTrue(result.events().stream().noneMatch(event -> event instanceof Event.AtePlant));
    }

    @Test
    void herbivoreEatsOnlyBiteSizePerGeneration() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.setVegetation(new Position(2, 2), 9);
        int id = simulation.placeHerbivore(new Position(2, 2), 10, 0);

        simulation.step();

        assertEquals(6, simulation.grid().vegetationAt(new Position(2, 2)));
        assertEquals(10 + 6 - 2, simulation.creature(id).orElseThrow().energy());
    }

    @Test
    void herbivoreStarvesWhenEnergyRunsOut() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placeHerbivore(new Position(2, 2), 2, 0);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Died died
                        && died.creatureId() == id
                        && died.cause() == Event.DeathCause.STARVATION));
    }

    @Test
    void herbivoreDiesOfOldAge() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placeHerbivore(new Position(2, 2), 100, 40);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Died died
                        && died.cause() == Event.DeathCause.OLD_AGE));
    }

    @Test
    void predatorEatsHerbivoreAndGainsEnergy() {
        Simulation simulation = new Simulation(1L, base().build());
        int predatorId = simulation.placePredator(new Position(2, 2), 40, 0);
        int preyId = simulation.placeHerbivore(new Position(2, 3), 20, 0);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(preyId).isEmpty());
        Creature predator = simulation.creature(predatorId).orElseThrow();
        // 40 + 3 + 20 * 0.3 - 4 = 45
        assertEquals(45, predator.energy());
        assertEquals(new Position(2, 3), predator.position());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.AteCreature eaten
                        && eaten.predatorId() == predatorId
                        && eaten.preyId() == preyId
                        && eaten.energyGained() == 9));
    }

    @Test
    void predatorDoesNotEatVegetation() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.setVegetation(new Position(2, 2), 5);
        int predatorId = simulation.placePredator(new Position(2, 2), 40, 0);

        GenerationResult result = simulation.step();

        assertEquals(36, simulation.creature(predatorId).orElseThrow().energy());
        assertEquals(5, simulation.grid().vegetationAt(new Position(2, 2)));
        assertTrue(result.events().stream().noneMatch(event -> event instanceof Event.AtePlant));
    }

    @Test
    void predatorStarvesWithoutPrey() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placePredator(new Position(1, 1), 3, 0);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Died died
                        && died.cause() == Event.DeathCause.STARVATION));
    }

    @Test
    void herbivoreReproducesWhenFedAndMature() {
        Simulation simulation = new Simulation(1L, base().build());
        int parentId = simulation.placeHerbivore(new Position(2, 2), 50, 5);

        GenerationResult result = simulation.step();

        assertEquals(2, simulation.creatures().size());
        // 50 - 2 - 12 = 36
        assertEquals(36, simulation.creature(parentId).orElseThrow().energy());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Born born && born.parentId() == parentId));
        Creature child = simulation.creatures().stream()
                .filter(creature -> creature.id() != parentId)
                .findFirst()
                .orElseThrow();
        assertEquals(0, child.age());
        assertEquals(10, child.energy());
    }

    @Test
    void herbivoreDoesNotReproduceBelowThreshold() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.placeHerbivore(new Position(2, 2), 20, 5);

        simulation.step();

        assertEquals(1, simulation.creatures().size());
    }

    @Test
    void herbivoreDoesNotReproduceBeforeMaturity() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.placeHerbivore(new Position(2, 2), 50, 1);

        simulation.step();

        assertEquals(1, simulation.creatures().size());
    }

    @Test
    void reproductionNeedsFreeNeighborCell() {
        SimulationConfig config = SimulationConfig.builder(1, 1)
                .initialVegetationMax(0)
                .vegetationGrowth(0)
                .build();
        Simulation simulation = new Simulation(1L, config);
        int parentId = simulation.placeHerbivore(new Position(0, 0), 50, 5);

        simulation.step();

        assertEquals(1, simulation.creatures().size());
        assertEquals(48, simulation.creature(parentId).orElseThrow().energy());
    }

    @Test
    void ageIncrementsEveryGeneration() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placeHerbivore(new Position(2, 2), 20, 0);

        simulation.step();
        simulation.step();

        assertEquals(2, simulation.creature(id).orElseThrow().age());
    }

    @Test
    void energyIsCappedAtMaximum() {
        Simulation simulation = new Simulation(1L, base().build());
        simulation.setVegetation(new Position(2, 2), 9);
        int id = simulation.placeHerbivore(new Position(2, 2), 58, 0);

        simulation.step();

        // 58 + 6 ограничивается 60, затем минус 2 на обмен веществ
        assertEquals(58, simulation.creature(id).orElseThrow().energy());
    }

    @Test
    void vegetationGrowsAndIsCapped() {
        SimulationConfig config = SimulationConfig.builder(3, 3)
                .initialVegetationMax(0)
                .vegetationGrowth(2)
                .maxVegetation(3)
                .build();
        Simulation simulation = new Simulation(1L, config);

        simulation.step();
        assertEquals(2, simulation.grid().vegetationAt(new Position(0, 0)));
        simulation.step();
        assertEquals(3, simulation.grid().vegetationAt(new Position(0, 0)));
        simulation.step();
        assertEquals(3, simulation.grid().vegetationAt(new Position(0, 0)));
    }

    @Test
    void deadCreatureFreesItsCell() {
        Simulation simulation = new Simulation(1L, base().build());
        int id = simulation.placeHerbivore(new Position(2, 2), 2, 0);

        simulation.step();

        assertEquals(-1, simulation.grid().occupantAt(new Position(2, 2)));
        assertFalse(simulation.creature(id).isPresent());
    }

    @Test
    void noTwoCreaturesShareCellAfterManyGenerations() {
        Simulation simulation = new Simulation(123L, SimulationConfig.standard(10, 10));
        simulation.populateRandom(20, 6);
        for (int i = 0; i < 40; i++) {
            simulation.step();
        }

        Set<Position> occupied = new HashSet<>();
        for (Creature creature : simulation.creatures()) {
            assertTrue(occupied.add(creature.position()),
                    "Клетка " + creature.position() + " занята дважды");
        }
    }

    @Test
    void snapshotStatsMatchesPopulation() {
        Simulation simulation = new Simulation(5L, base().build());
        simulation.placeHerbivore(new Position(1, 1), 20, 0);
        simulation.placePredator(new Position(3, 3), 40, 0);

        GenerationStats stats = simulation.snapshotStats();

        assertEquals(1, stats.herbivores());
        assertEquals(1, stats.predators());
        assertEquals(2, stats.totalCreatures());
        assertEquals(0, stats.births());
        assertEquals(0, stats.deaths());
    }
}
