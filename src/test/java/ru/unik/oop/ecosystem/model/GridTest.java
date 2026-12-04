package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Проверки решётки: размеры, соседи, вода и растительность.
 */
class GridTest {

    @Test
    void rejectsNonPositiveSize() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(0, 5));
        assertThrows(IllegalArgumentException.class, () -> new Grid(5, -1));
    }

    @Test
    void reportsSize() {
        Grid grid = new Grid(7, 3);
        assertEquals(7, grid.width());
        assertEquals(3, grid.height());
    }

    @Test
    void checksContainment() {
        Grid grid = new Grid(5, 4);
        assertTrue(grid.contains(new Position(0, 0)));
        assertTrue(grid.contains(new Position(4, 3)));
        assertFalse(grid.contains(new Position(5, 0)));
        assertFalse(grid.contains(new Position(0, 4)));
        assertFalse(grid.contains(new Position(-1, 2)));
    }

    @Test
    void countsNeighborsByPlacement() {
        Grid grid = new Grid(5, 5);
        assertEquals(3, grid.neighbors(new Position(0, 0)).size());
        assertEquals(5, grid.neighbors(new Position(0, 2)).size());
        assertEquals(8, grid.neighbors(new Position(2, 2)).size());
    }

    @Test
    void waterIsNotNeighborAndHasNoGrass() {
        Grid grid = new Grid(3, 3);
        Position water = new Position(1, 1);
        grid.setWater(water, true);

        assertTrue(grid.isWater(water));
        assertFalse(grid.isLand(water));
        assertEquals(0, grid.vegetationAt(water));
        assertFalse(grid.neighbors(new Position(0, 0)).contains(water));
        assertEquals(1, grid.waterCells());
    }

    @Test
    void waterClearsVegetation() {
        Grid grid = new Grid(3, 3);
        Position position = new Position(1, 1);
        grid.setVegetation(position, 7);

        grid.setWater(position, true);

        assertEquals(0, grid.vegetationAt(position));
    }

    @Test
    void occupancyIsTracked() {
        Grid grid = new Grid(3, 3);
        Position position = new Position(2, 1);
        assertEquals(-1, grid.occupantAt(position));

        grid.setOccupant(position, 5);
        assertEquals(5, grid.occupantAt(position));

        grid.clearOccupants();
        assertEquals(-1, grid.occupantAt(position));
    }
}
