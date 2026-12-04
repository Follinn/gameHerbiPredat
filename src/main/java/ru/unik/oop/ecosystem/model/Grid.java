package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Решётка клеток: растительность, вода и занятость существом.
 *
 * <p>У клетки есть уровень растительности {@code 0..maxVegetation},
 * признак воды и номер существа ({@code -1} — клетка свободна).
 * На воде растительности нет, и существа туда не заходят.</p>
 */
public final class Grid {

    private static final int[][] DIRECTIONS = {
            {-1, -1}, {0, -1}, {1, -1},
            {-1, 0}, {1, 0},
            {-1, 1}, {0, 1}, {1, 1}
    };

    private final int width;
    private final int height;
    private final int[][] vegetation;
    private final boolean[][] water;
    private final int[][] occupant;

    /**
     * Создаёт пустую решётку без воды.
     *
     * @param width  ширина, больше нуля
     * @param height высота, больше нуля
     * @throws IllegalArgumentException если размеры неположительны
     */
    public Grid(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Размеры решётки должны быть положительными: "
                    + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.vegetation = new int[height][width];
        this.water = new boolean[height][width];
        this.occupant = new int[height][width];
        for (int[] row : occupant) {
            Arrays.fill(row, -1);
        }
    }

    /**
     * @return ширина решётки
     */
    public int width() {
        return width;
    }

    /**
     * @return высота решётки
     */
    public int height() {
        return height;
    }

    /**
     * @param position проверяемая позиция
     * @return {@code true}, если позиция внутри решётки
     */
    public boolean contains(Position position) {
        return position.x() >= 0 && position.x() < width
                && position.y() >= 0 && position.y() < height;
    }

    /**
     * @param position позиция внутри решётки
     * @return {@code true}, если клетка занята водой
     */
    public boolean isWater(Position position) {
        return water[position.y()][position.x()];
    }

    /**
     * @param position проверяемая позиция
     * @return {@code true}, если клетка внутри решётки и не занята водой
     */
    public boolean isLand(Position position) {
        return contains(position) && !water[position.y()][position.x()];
    }

    /**
     * @param position позиция внутри решётки
     * @return уровень растительности клетки, на воде всегда 0
     */
    public int vegetationAt(Position position) {
        return vegetation[position.y()][position.x()];
    }

    /**
     * @param position позиция внутри решётки
     * @return номер существа в клетке или {@code -1}, если клетка свободна
     */
    public int occupantAt(Position position) {
        return occupant[position.y()][position.x()];
    }

    /**
     * Возвращает соседние клетки, в которые можно войти: восемь направлений
     * без выхода за границы и без воды.
     *
     * @param position позиция внутри решётки
     * @return список соседних проходимых клеток
     */
    public List<Position> neighbors(Position position) {
        List<Position> result = new ArrayList<>(8);
        for (int[] direction : DIRECTIONS) {
            Position candidate = position.plus(direction[0], direction[1]);
            if (isLand(candidate)) {
                result.add(candidate);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * @return количество клеток воды
     */
    public int waterCells() {
        int count = 0;
        for (boolean[] row : water) {
            for (boolean cell : row) {
                if (cell) {
                    count++;
                }
            }
        }
        return count;
    }

    void setWater(Position position, boolean value) {
        water[position.y()][position.x()] = value;
        if (value) {
            vegetation[position.y()][position.x()] = 0;
        }
    }

    void setVegetation(Position position, int level) {
        vegetation[position.y()][position.x()] = level;
    }

    void setOccupant(Position position, int creatureId) {
        occupant[position.y()][position.x()] = creatureId;
    }

    void clearOccupants() {
        for (int[] row : occupant) {
            Arrays.fill(row, -1);
        }
    }
}
