package ru.unik.oop.ecosystem.cli;

import java.util.Arrays;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Рисует кадр анимации: решётку и нижнюю панель с полосами численности.
 *
 * <p>Цвета — номера палитры {@link #PALETTE}; кадр состоит из индексов,
 * а не из RGB, чтобы GIF сжимался компактно.</p>
 */
public final class FrameRenderer {

    /** Фон. */
    public static final int BACKGROUND = 0;
    /** Пустая клетка. */
    public static final int SOIL = 1;
    /** Трава, четыре уровня густоты. */
    public static final int GRASS_1 = 2;
    /** Трава, второй уровень. */
    public static final int GRASS_2 = 3;
    /** Трава, третий уровень. */
    public static final int GRASS_3 = 4;
    /** Трава, четвёртый уровень. */
    public static final int GRASS_4 = 5;
    /** Травоядное. */
    public static final int HERBIVORE = 6;
    /** Хищник. */
    public static final int PREDATOR = 7;
    /** Подложка панели. */
    public static final int PANEL = 8;
    /** Вода. */
    public static final int WATER = 9;
    /** Дорожка полосы. */
    public static final int TRACK = 10;

    /** Палитра: тройки RGB. */
    public static final int[] PALETTE = {
            16, 18, 22,
            46, 42, 36,
            54, 92, 48,
            78, 134, 58,
            106, 174, 70,
            134, 206, 84,
            245, 220, 80,
            232, 72, 72,
            30, 33, 40,
            44, 92, 140,
            60, 64, 74
    };

    private static final int PANEL_HEIGHT = 22;

    private final SimulationConfig config;
    private final int cell;
    private final int width;
    private final int height;
    private final int gridHeight;
    private final int lastGeneration;

    /**
     * @param config         параметры симуляции
     * @param cell           размер клетки в пикселях, не меньше 4
     * @param lastGeneration последнее поколение для линии прогресса
     */
    public FrameRenderer(SimulationConfig config, int cell, int lastGeneration) {
        if (cell < 4) {
            throw new IllegalArgumentException("Клетка должна быть не меньше 4 пикселей");
        }
        this.config = config;
        this.cell = cell;
        this.width = config.width() * cell;
        this.gridHeight = config.height() * cell;
        this.height = gridHeight + PANEL_HEIGHT;
        this.lastGeneration = Math.max(1, lastGeneration);
    }

    /**
     * @return ширина кадра
     */
    public int width() {
        return width;
    }

    /**
     * @return высота кадра
     */
    public int height() {
        return height;
    }

    /**
     * Собирает кадр по текущему состоянию симуляции.
     *
     * @param simulation симуляция
     * @param stats      статистика поколения
     * @param maxHerbivores максимум травоядных для масштаба полосы
     * @param maxPredators  максимум хищников для масштаба полосы
     * @return индексы палитры
     */
    public byte[] render(Simulation simulation, GenerationStats stats,
                         int maxHerbivores, int maxPredators) {
        return compose(renderGridLayer(simulation), stats, maxHerbivores, maxPredators);
    }

    /**
     * Рисует только решётку — слой, не зависящий от масштаба полос.
     *
     * @param simulation симуляция
     * @return индексы палитры размером {@code width * gridHeight}
     */
    public byte[] renderGridLayer(Simulation simulation) {
        byte[] pixels = new byte[width * gridHeight];
        Arrays.fill(pixels, (byte) BACKGROUND);
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                Position position = new Position(x, y);
                int color = simulation.grid().isWater(position)
                        ? WATER
                        : grassColor(simulation.grid().vegetationAt(position));
                fill(pixels, x * cell + 1, y * cell + 1, cell - 1, cell - 1, color);
            }
        }
        for (Creature creature : simulation.creatures()) {
            int size = Math.max(2, cell / 2);
            int px = creature.position().x() * cell + (cell - size) / 2;
            int py = creature.position().y() * cell + (cell - size) / 2;
            fill(pixels, px, py, size, size,
                    creature.species() == Species.HERBIVORE ? HERBIVORE : PREDATOR);
        }
        return pixels;
    }

    /**
     * Добавляет к слою решётки панель численности.
     *
     * @param gridLayer    слой из {@link #renderGridLayer(Simulation)}
     * @param stats        статистика поколения
     * @param maxHerbivores максимум травоядных для масштаба
     * @param maxPredators  максимум хищников для масштаба
     * @return полный кадр
     */
    public byte[] compose(byte[] gridLayer, GenerationStats stats,
                          int maxHerbivores, int maxPredators) {
        if (gridLayer.length != width * gridHeight) {
            throw new IllegalArgumentException("Слой решётки не совпадает по размеру");
        }
        byte[] pixels = new byte[width * height];
        System.arraycopy(gridLayer, 0, pixels, 0, gridLayer.length);
        drawPanel(pixels, stats, maxHerbivores, maxPredators);
        return pixels;
    }

    private void drawPanel(byte[] pixels, GenerationStats stats,
                           int maxHerbivores, int maxPredators) {
        fill(pixels, 0, gridHeight, width, PANEL_HEIGHT, PANEL);
        drawBar(pixels, gridHeight + 4, stats.herbivores(), maxHerbivores, HERBIVORE);
        drawBar(pixels, gridHeight + 12, stats.predators(), maxPredators, PREDATOR);
        int progress = (int) Math.round((double) stats.generation() / lastGeneration * width);
        fill(pixels, 0, height - 2, Math.min(width, progress), 2, HERBIVORE);
    }

    private void drawBar(byte[] pixels, int top, int value, int max, int color) {
        int left = 4;
        int trackWidth = width - 8;
        fill(pixels, left, top, trackWidth, 5, TRACK);
        if (max > 0) {
            int filled = (int) Math.round((double) Math.min(value, max) / max * trackWidth);
            fill(pixels, left, top, filled, 5, color);
        }
    }

    private int grassColor(int level) {
        if (level <= 0) {
            return SOIL;
        }
        int step = (int) Math.ceil(level * 4.0 / Math.max(1, config.maxVegetation()));
        return switch (Math.min(4, Math.max(1, step))) {
            case 1 -> GRASS_1;
            case 2 -> GRASS_2;
            case 3 -> GRASS_3;
            default -> GRASS_4;
        };
    }

    private void fill(byte[] pixels, int x, int y, int w, int h, int color) {
        int x1 = Math.min(width, x + w);
        int y1 = Math.min(height, y + h);
        for (int py = Math.max(0, y); py < y1; py++) {
            for (int px = Math.max(0, x); px < x1; px++) {
                pixels[py * width + px] = (byte) color;
            }
        }
    }
}
