package ru.unik.oop.ecosystem.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/** Проверяем изображения в памяти, не открывая окно на рабочем столе. */
class MeadowTest {
    @Test
    void drawingDoesNotChangeTheNextGeneration() {
        var config = SimulationConfig.standard(24, 16);
        Simulation game = Simulation.initialGame(config, 42);
        Simulation reference = Simulation.initialGame(config, 42);

        Meadow.render(game);
        assertEquals(reference.step(), game.step());
    }

    @Test
    void movingAnAnimalRedrawsBothCellsAndKeepsTheOldFrame() {
        var game = new Simulation(42, SimulationConfig.standard(2, 1));
        BufferedImage empty = Meadow.render(game);
        int id = game.placeCreature(Species.HERBIVORE, new Position(0, 0), 20, 0);
        BufferedImage before = Meadow.render(game);
        game.moveCreature(id, 1, 0);
        BufferedImage after = Meadow.render(game);

        assertFalse(Arrays.equals(cell(empty, 0), cell(before, 0)));
        assertArrayEquals(cell(empty, 1), cell(before, 1));
        assertArrayEquals(cell(empty, 0), cell(after, 0));
        assertFalse(Arrays.equals(cell(empty, 1), cell(after, 1)));
    }

    private int[] cell(BufferedImage frame, int column) {
        int side = frame.getHeight();
        return frame.getRGB(column * side, 0, side, side, null, 0, side);
    }

    @Test
    void overviewShowsBothSpeciesAndGrassAtTheEdges() {
        var game = new Simulation(1, SimulationConfig.standard(2000, 2));
        game.setVegetation(new Position(0, 0), 0);
        game.setVegetation(new Position(1999, 1), 0);
        game.placeCreature(Species.HERBIVORE, new Position(0, 0), 15, 0);
        game.placeCreature(Species.PREDATOR, new Position(1999, 1), 15, 0);
        game.setVegetation(new Position(0, 1), 0);
        game.setVegetation(new Position(1999, 0), 9);

        BufferedImage frame = Meadow.render(game);

        assertEquals(2000, frame.getWidth());
        assertEquals(2, frame.getHeight());
        int bareCell = frame.getRGB(0, 1);
        assertNotEquals(bareCell, frame.getRGB(0, 0));
        assertNotEquals(bareCell, frame.getRGB(1999, 1));
        assertNotEquals(frame.getRGB(0, 0), frame.getRGB(1999, 1));
        assertNotEquals(frame.getRGB(0, 1), frame.getRGB(1999, 0));
    }
}
