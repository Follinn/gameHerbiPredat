package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Проверки размещения, ходов и недопустимых действий.
 */
class SimulationTest {

    private static Simulation empty(long seed) {
        return new Simulation(seed, SimulationConfig.standard(5, 5), MapSpec.empty());
    }

    @Test
    void placesCreatureOnFreeLand() {
        Simulation simulation = empty(1);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(2, 2), 20, 0);

        Creature creature = simulation.creature(id).orElseThrow();
        assertEquals(Species.HERBIVORE, creature.species());
        assertEquals(new Position(2, 2), creature.position());
        assertEquals(20, creature.energy());
        assertEquals(id, simulation.grid().occupantAt(new Position(2, 2)));
    }

    @Test
    void rejectsCellOutsideGrid() {
        Simulation simulation = empty(1);
        assertThrows(InvalidMoveException.class,
                () -> simulation.placeCreature(Species.HERBIVORE, new Position(5, 0), 10, 0));
    }

    @Test
    void rejectsOccupiedCell() {
        Simulation simulation = empty(1);
        simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 10, 0);
        assertThrows(InvalidMoveException.class,
                () -> simulation.placeCreature(Species.PREDATOR, new Position(1, 1), 10, 0));
    }

    @Test
    void rejectsWaterCell() {
        Simulation simulation = new Simulation(1, SimulationConfig.standard(9, 9),
                MapSpec.of(MapPreset.LAKES).withWater(0.5));
        Position water = null;
        for (int y = 0; y < 9 && water == null; y++) {
            for (int x = 0; x < 9 && water == null; x++) {
                Position position = new Position(x, y);
                if (simulation.grid().isWater(position)) {
                    water = position;
                }
            }
        }
        Position target = water;
        assertThrows(InvalidMoveException.class,
                () -> simulation.placeCreature(Species.HERBIVORE, target, 10, 0));
    }

    @Test
    void rejectsNonPositiveEnergyAndNegativeAge() {
        Simulation simulation = empty(1);
        assertThrows(IllegalArgumentException.class,
                () -> simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 10, -1));
    }

    @Test
    void movesCreatureToFreeCell() {
        Simulation simulation = empty(1);
        int id = simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 10, 0);

        simulation.moveCreature(id, 1, 0);

        assertEquals(new Position(2, 1), simulation.creature(id).orElseThrow().position());
        assertEquals(-1, simulation.grid().occupantAt(new Position(1, 1)));
        assertEquals(id, simulation.grid().occupantAt(new Position(2, 1)));
    }

    @Test
    void rejectsMoveOutsideGridAndOntoOccupiedCell() {
        Simulation simulation = empty(1);
        int first = simulation.placeCreature(Species.HERBIVORE, new Position(0, 0), 10, 0);
        simulation.placeCreature(Species.HERBIVORE, new Position(1, 0), 10, 0);

        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(first, -1, 0));
        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(first, 1, 0));
    }

    @Test
    void failedMoveKeepsState() {
        Simulation simulation = empty(1);
        int first = simulation.placeCreature(Species.HERBIVORE, new Position(1, 1), 10, 0);
        simulation.placeCreature(Species.HERBIVORE, new Position(2, 1), 10, 0);

        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(first, 1, 0));

        assertEquals(new Position(1, 1), simulation.creature(first).orElseThrow().position());
        assertEquals(first, simulation.grid().occupantAt(new Position(1, 1)));
    }

    @Test
    void rejectsMoveOfUnknownCreature() {
        Simulation simulation = empty(1);
        assertThrows(IllegalArgumentException.class, () -> simulation.moveCreature(99, 0, 0));
    }

    @Test
    void vegetationLevelMustBeInRange() {
        Simulation simulation = empty(1);
        Position position = new Position(0, 0);
        assertThrows(IllegalArgumentException.class, () -> simulation.setVegetation(position, 10));
        assertThrows(IllegalArgumentException.class, () -> simulation.setVegetation(position, -1));

        simulation.setVegetation(position, 4);
        assertEquals(4, simulation.grid().vegetationAt(position));
    }

    @Test
    void populatesOnlyFreeLandCells() {
        Simulation simulation = new Simulation(3, SimulationConfig.standard(10, 8),
                MapSpec.of(MapPreset.LAKES).withWater(0.4));

        simulation.populateRandom(20, 5);

        assertEquals(25, simulation.creatures().size());
        for (Creature creature : simulation.creatures()) {
            assertTrue(simulation.grid().isLand(creature.position()));
        }
    }
}
