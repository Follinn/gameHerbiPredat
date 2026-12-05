package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Проверки правил: питание, старение, гибель, охота и размножение.
 */
class RulesTest {

    private static SimulationConfig plain() {
        return SimulationConfig.standard(5, 5).withVegetationGrowth(0);
    }

    private static Simulation simulation() {
        return TestMaps.empty(1, plain());
    }

    @Test
    void herbivoreEatsGrassAndGainsEnergy() {
        Simulation simulation = simulation();
        simulation.setVegetation(new Position(2, 2), 5);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 20, 0);

        GenerationResult result = simulation.step();

        assertEquals(23, simulation.creature(id).orElseThrow().energy());
        assertEquals(2, simulation.grid().vegetationAt(new Position(2, 2)));
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.AtePlant meal && meal.amount() == 3
                        && meal.energyGain() == 6));
    }

    @Test
    void herbivoreMovesToRichestCell() {
        Simulation simulation = simulation();
        simulation.setVegetation(new Position(3, 2), 5);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 20, 0);

        simulation.step();

        assertEquals(new Position(3, 2), simulation.creature(id).orElseThrow().position());
        assertEquals(2, simulation.grid().vegetationAt(new Position(3, 2)));
    }

    @Test
    void herbivoreEatsAtMostOnePortion() {
        Simulation simulation = simulation();
        simulation.setVegetation(new Position(2, 2), 9);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 10, 0);

        simulation.step();

        assertEquals(6, simulation.grid().vegetationAt(new Position(2, 2)));
        assertEquals(10 + 6 - 3, simulation.creature(id).orElseThrow().energy());
    }

    @Test
    void herbivoreStarvesWithoutFood() {
        Simulation simulation = simulation();
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 2, 0);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Died died && died.creatureId() == id
                        && died.cause() == Event.DeathCause.STARVATION));
    }

    @Test
    void herbivoreDiesOfOldAge() {
        Simulation simulation = simulation();
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 100, 40);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.Died died && died.cause() == Event.DeathCause.OLD_AGE));
    }

    @Test
    void predatorHuntsNeighbourHerbivore() {
        Simulation simulation = simulation();
        int predatorId = simulation.placeCreature(Species.PREDATOR, new Position(2, 2), 40, 0);
        int preyId = simulation.placeCreature(Species.HERBIVORE, new Position(2, 3), 20, 0);

        GenerationResult result = simulation.step();

        assertTrue(simulation.creature(preyId).isEmpty());
        Creature predator = simulation.creature(predatorId).orElseThrow();
        // 40 + (3 + 20 * 0.4) - 9 = 42
        assertEquals(42, predator.energy());
        assertEquals(new Position(2, 3), predator.position());
        assertTrue(result.events().stream().anyMatch(event ->
                event instanceof Event.AteCreature hunt && hunt.preyId() == preyId
                        && hunt.energyGain() == 11));
    }

    @Test
    void predatorCanHuntPreyThatHasNowhereToMove() {
        Simulation simulation = new Simulation(1, SimulationConfig.standard(2, 1));
        int prey = simulation.placeCreature(Species.HERBIVORE, new Position(0, 0), 20, 0);
        simulation.placeCreature(Species.PREDATOR, new Position(1, 0), 40, 0);

        assertEquals(1, simulation.step().stats().deaths());
        assertTrue(simulation.creature(prey).isEmpty());
    }

    @Test
    void predatorIgnoresGrass() {
        Simulation simulation = simulation();
        simulation.setVegetation(new Position(2, 2), 5);
        int id = simulation.placeCreature(Species.PREDATOR, new Position(2, 2), 40, 0);

        simulation.step();

        assertEquals(31, simulation.creature(id).orElseThrow().energy());
        assertEquals(5, simulation.grid().vegetationAt(new Position(2, 2)));
    }

    @Test
    void predatorStarvesWithoutPrey() {
        Simulation simulation = simulation();
        int id = simulation.placeCreature(Species.PREDATOR, new Position(1, 1), 3, 0);

        simulation.step();

        assertTrue(simulation.creature(id).isEmpty());
    }

    @Test
    void fedMatureHerbivoreBreeds() {
        Simulation simulation = simulation();
        int parentId = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 50, 5);

        GenerationResult result = simulation.step();

        assertEquals(2, simulation.creatures().size());
        assertEquals(50 - 3 - 12, simulation.creature(parentId).orElseThrow().energy());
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
    void hungryOrYoungHerbivoreDoesNotBreed() {
        Simulation hungry = simulation();
        hungry.placeCreature(Species.HERBIVORE, new Position(2, 2), 20, 5);
        hungry.step();
        assertEquals(1, hungry.creatures().size());

        Simulation young = simulation();
        young.placeCreature(Species.HERBIVORE, new Position(2, 2), 50, 1);
        young.step();
        assertEquals(1, young.creatures().size());
    }

    @Test
    void breedingNeedsFreeNeighbourCell() {
        SimulationConfig config = SimulationConfig.standard(1, 1).withVegetationGrowth(0);
        Simulation simulation = TestMaps.empty(1, config);
        int parentId = simulation.placeCreature(Species.HERBIVORE, new Position(0, 0), 50, 5);

        simulation.step();

        assertEquals(1, simulation.creatures().size());
        assertEquals(47, simulation.creature(parentId).orElseThrow().energy());
    }

    @Test
    void energyIsCappedByMaximum() {
        Simulation simulation = simulation();
        simulation.setVegetation(new Position(2, 2), 9);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 58, 0);

        simulation.step();

        assertEquals(57, simulation.creature(id).orElseThrow().energy());
    }

    @Test
    void ageGrowsEveryGeneration() {
        Simulation simulation = simulation();
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 20, 0);

        simulation.step();
        simulation.step();

        assertEquals(2, simulation.creature(id).orElseThrow().age());
    }

    @Test
    void grassGrowsUpToMaximum() {
        SimulationConfig config = SimulationConfig.standard(3, 3)
                .withVegetationGrowth(2)
                .withMaxVegetation(3);
        Simulation simulation = TestMaps.empty(1, config);

        simulation.step();
        assertEquals(2, simulation.grid().vegetationAt(new Position(0, 0)));
        simulation.step();
        assertEquals(3, simulation.grid().vegetationAt(new Position(0, 0)));
        simulation.step();
        assertEquals(3, simulation.grid().vegetationAt(new Position(0, 0)));
    }

    @Test
    void deadCreatureFreesItsCell() {
        Simulation simulation = simulation();
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 2, 0);

        simulation.step();

        assertEquals(-1, simulation.grid().occupantAt(new Position(2, 2)));
        assertFalse(simulation.creature(id).isPresent());
    }

    @Test
    void noTwoCreaturesShareCell() {
        Simulation simulation = new Simulation(123, SimulationConfig.standard(10, 10));
        simulation.populateRandom(20, 6);

        for (int i = 0; i < 40; i++) {
            simulation.step();
        }

        Set<Position> occupied = new HashSet<>();
        for (Creature creature : simulation.creatures()) {
            assertTrue(occupied.add(creature.position()),
                    "клетка " + creature.position() + " занята дважды");
        }
    }
}
