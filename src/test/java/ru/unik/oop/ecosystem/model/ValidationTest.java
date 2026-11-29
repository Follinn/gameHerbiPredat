package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Проверки граничных ситуаций и недопустимых ходов.
 */
class ValidationTest {

    private static SimulationConfig.Builder base() {
        return SimulationConfig.builder(5, 5)
                .initialVegetationMax(0)
                .vegetationGrowth(0);
    }

    private static Simulation simulation() {
        return new Simulation(1L, base().build());
    }

    @Test
    void gridRejectsNonPositiveSize() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(0, 5));
        assertThrows(IllegalArgumentException.class, () -> new Grid(5, -1));
    }

    @Test
    void configRejectsZeroWidth() {
        assertThrows(IllegalArgumentException.class, () -> SimulationConfig.builder(0, 5));
    }

    @Test
    void configRejectsZeroMetabolism() {
        assertThrows(IllegalArgumentException.class, () -> base().herbivoreMetabolism(0).build());
    }

    @Test
    void configRejectsThresholdAboveMaxEnergy() {
        assertThrows(IllegalArgumentException.class,
                () -> base().herbivoreReproThreshold(100).build());
    }

    @Test
    void placeOutsideGridThrows() {
        Simulation simulation = simulation();
        assertThrows(InvalidMoveException.class,
                () -> simulation.placeHerbivore(new Position(5, 0), 10, 0));
    }

    @Test
    void placeOnOccupiedCellThrows() {
        Simulation simulation = simulation();
        simulation.placeHerbivore(new Position(2, 2), 10, 0);
        assertThrows(InvalidMoveException.class,
                () -> simulation.placePredator(new Position(2, 2), 10, 0));
    }

    @Test
    void placeWithNonPositiveEnergyThrows() {
        Simulation simulation = simulation();
        assertThrows(IllegalArgumentException.class,
                () -> simulation.placeHerbivore(new Position(1, 1), 0, 0));
    }

    @Test
    void moveOutsideGridThrows() {
        Simulation simulation = simulation();
        int id = simulation.placeHerbivore(new Position(0, 0), 10, 0);
        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(id, -1, 0));
        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(id, 0, 5));
    }

    @Test
    void moveIntoOccupiedCellThrows() {
        Simulation simulation = simulation();
        int first = simulation.placeHerbivore(new Position(1, 1), 10, 0);
        simulation.placeHerbivore(new Position(2, 1), 10, 0);
        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(first, 1, 0));
    }

    @Test
    void moveUnknownCreatureThrows() {
        Simulation simulation = simulation();
        assertThrows(UnknownCreatureException.class, () -> simulation.moveCreature(99, 0, 0));
    }

    @Test
    void invalidMoveDoesNotChangeState() {
        Simulation simulation = simulation();
        int id = simulation.placeHerbivore(new Position(1, 1), 10, 0);
        simulation.placeHerbivore(new Position(2, 1), 10, 0);
        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(id, 1, 0));
        assertEquals(new Position(1, 1), simulation.creature(id).orElseThrow().position());
        assertEquals(id, simulation.grid().occupantAt(new Position(1, 1)));
    }

    @Test
    void vegetationOutsideRangeThrows() {
        Simulation simulation = simulation();
        assertThrows(IllegalArgumentException.class,
                () -> simulation.setVegetation(new Position(0, 0), 10));
        assertThrows(IllegalArgumentException.class,
                () -> simulation.setVegetation(new Position(0, 0), -1));
    }

    @Test
    void neighborsDependOnCornerAndCenter() {
        Grid grid = new Grid(5, 5);
        assertEquals(3, grid.neighbors(new Position(0, 0)).size());
        assertEquals(5, grid.neighbors(new Position(0, 2)).size());
        assertEquals(8, grid.neighbors(new Position(2, 2)).size());
    }

    @Test
    void positionShiftIsImmutable() {
        Position position = new Position(1, 2);
        assertEquals(new Position(2, 0), position.plus(1, -2));
        assertEquals(new Position(1, 2), position);
        assertTrue(gridContains(new Grid(3, 3), position));
    }

    private boolean gridContains(Grid grid, Position position) {
        return grid.contains(position);
    }
}
