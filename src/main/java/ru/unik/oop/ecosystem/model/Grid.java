package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Решётка клеток: уровень растительности, вода и занятость существом.
 *
 * <p>Каждая клетка хранит целочисленный уровень растительности
 * от {@code 0} до {@link SimulationConfig#maxVegetation()} и идентификатор
 * находящегося в ней существа ({@code -1} — клетка свободна).
 * В одной клетке может находиться не более одного существа.</p>
 *
 * <p>Клетка может быть водой: на воде нет растительности, существа
 * не могут в неё войти. Вода создаётся генератором карты
 * ({@link MapGenerator}) и делает рельеф разнообразнее.</p>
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
    private final int[][] occupant;
    private final boolean[][] water;

    /**
     * Создаёт пустую решётку заданного размера без воды.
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
        this.occupant = new int[height][width];
        this.water = new boolean[height][width];
        clearOccupants();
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
     * Проверяет, находится ли позиция в границах решётки.
     *
     * @param position проверяемая позиция
     * @return {@code true}, если позиция принадлежит решётке
     */
    public boolean contains(Position position) {
        return position.x() >= 0 && position.x() < width
                && position.y() >= 0 && position.y() < height;
    }

    /**
     * @param position позиция внутри решётки
     * @return {@code true}, если клетка занята водой
     * @throws IllegalArgumentException если позиция вне решётки
     */
    public boolean isWater(Position position) {
        requireInside(position);
        return water[position.y()][position.x()];
    }

    /**
     * Проверяет, может ли существо находиться в клетке: она внутри решётки
     * и не является водой.
     *
     * @param position проверяемая позиция
     * @return {@code true}, если клетка проходима
     */
    public boolean isPassable(Position position) {
        return contains(position) && !water[position.y()][position.x()];
    }

    /**
     * @param position позиция внутри решётки
     * @return уровень растительности клетки; на воде всегда {@code 0}
     * @throws IllegalArgumentException если позиция вне решётки
     */
    public int vegetationAt(Position position) {
        requireInside(position);
        return vegetation[position.y()][position.x()];
    }

    /**
     * @param position позиция внутри решётки
     * @return идентификатор существа в клетке или {@code -1}, если клетка свободна
     * @throws IllegalArgumentException если позиция вне решётки
     */
    public int occupantAt(Position position) {
        requireInside(position);
        return occupant[position.y()][position.x()];
    }

    /**
     * Возвращает соседние клетки в пределах решётки (окрестность Мура,
     * до восьми клеток), включая воду. Порядок обхода фиксирован.
     *
     * @param position позиция внутри решётки
     * @return список соседних позиций
     * @throws IllegalArgumentException если позиция вне решётки
     */
    public List<Position> neighbors(Position position) {
        requireInside(position);
        List<Position> result = new ArrayList<>(8);
        for (int[] d : DIRECTIONS) {
            Position candidate = new Position(position.x() + d[0], position.y() + d[1]);
            if (contains(candidate)) {
                result.add(candidate);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Возвращает соседние клетки, в которые существо может войти:
     * без воды и без выхода за границы.
     *
     * @param position позиция внутри решётки
     * @return список проходимых соседних позиций
     * @throws IllegalArgumentException если позиция вне решётки
     */
    public List<Position> passableNeighbors(Position position) {
        List<Position> result = new ArrayList<>(8);
        for (Position candidate : neighbors(position)) {
            if (!isWater(candidate)) {
                result.add(candidate);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * @return число клеток, занятых водой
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
        requireInside(position);
        water[position.y()][position.x()] = value;
        if (value) {
            vegetation[position.y()][position.x()] = 0;
        }
    }

    void setVegetation(Position position, int level) {
        requireInside(position);
        vegetation[position.y()][position.x()] = level;
    }

    void setOccupant(Position position, int creatureId) {
        requireInside(position);
        occupant[position.y()][position.x()] = creatureId;
    }

    void clearOccupants() {
        for (int[] row : occupant) {
            java.util.Arrays.fill(row, -1);
        }
    }

    private void requireInside(Position position) {
        if (!contains(position)) {
            throw new IllegalArgumentException("Позиция " + position + " вне решётки "
                    + width + "x" + height);
        }
    }
}
