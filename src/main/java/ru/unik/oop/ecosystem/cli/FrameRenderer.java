package ru.unik.oop.ecosystem.cli;

import java.util.HashMap;
import java.util.Map;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Рисует кадр экосистемы в индексированные пиксели для GIF.
 *
 * <p>Кадр состоит из решётки (клетка — квадрат с растительностью и точкой
 * существа) и нижней панели: две полосы численности и линия прогресса
 * поколений. Текст рисуется встроенным шрифтом 3×5, поэтому внешние
 * библиотеки не нужны.</p>
 */
public final class FrameRenderer {

    /** Индекс цвета: фон. */
    public static final int BG = 0;
    /** Индекс цвета: пустая клетка. */
    public static final int DIRT = 1;
    /** Индекс цвета: трава, уровни. */
    public static final int GRASS_1 = 2;
    /** Индекс цвета: трава, уровень выше. */
    public static final int GRASS_2 = 3;
    /** Индекс цвета: трава, уровень выше. */
    public static final int GRASS_3 = 4;
    /** Индекс цвета: густая трава. */
    public static final int GRASS_4 = 5;
    /** Индекс цвета: травоядное. */
    public static final int HERBIVORE = 6;
    /** Индекс цвета: хищник. */
    public static final int PREDATOR = 7;
    /** Индекс цвета: подложка панели. */
    public static final int PANEL = 8;
    /** Индекс цвета: текст и деления. */
    public static final int TEXT = 9;
    /** Индекс цвета: вода. */
    public static final int WATER = 10;

    /** Палитра кадра: тройки RGB. */
    public static final int[] PALETTE = {
            16, 18, 22,      // BG
            46, 42, 36,      // DIRT
            54, 92, 48,      // GRASS_1
            78, 134, 58,     // GRASS_2
            106, 174, 70,    // GRASS_3
            134, 206, 84,    // GRASS_4
            245, 220, 80,    // HERBIVORE
            232, 72, 72,     // PREDATOR
            30, 33, 40,      // PANEL
            206, 212, 222,   // TEXT
            44, 92, 140      // WATER
    };

    private static final int PANEL_HEIGHT = 26;
    private static final int ROW_HEIGHT = 12;
    private static final int TEXT_SCALE = 1;
    private static final int BAR_LEFT = 44;
    private static final Map<Character, String[]> FONT = font();

    private final SimulationConfig config;
    private final int cell;
    private final int width;
    private final int height;
    private final int gridHeight;
    private final int maxGeneration;

    /**
     * @param config        конфигурация симуляции
     * @param cell          размер клетки в пикселях
     * @param maxGeneration последнее поколение анимации для линии прогресса
     */
    public FrameRenderer(SimulationConfig config, int cell, int maxGeneration) {
        if (cell < 4) {
            throw new IllegalArgumentException("Размер клетки должен быть не меньше 4 пикселей");
        }
        this.config = config;
        this.cell = cell;
        this.width = config.width() * cell;
        this.gridHeight = config.height() * cell;
        this.height = gridHeight + PANEL_HEIGHT;
        this.maxGeneration = Math.max(1, maxGeneration);
    }

    /**
     * @return ширина кадра в пикселях
     */
    public int width() {
        return width;
    }

    /**
     * @return высота кадра в пикселях
     */
    public int height() {
        return height;
    }

    /**
     * Строит кадр по текущему состоянию симуляции.
     *
     * @param simulation   симуляция
     * @param stats        статистика поколения
     * @param maxHerbivores максимум травоядных для масштаба полосы
     * @param maxPredators  максимум хищников для масштаба полосы
     * @return индексы палитры длиной {@code width * height}
     */
    public byte[] render(Simulation simulation, GenerationStats stats,
                         int maxHerbivores, int maxPredators) {
        return compose(renderGridLayer(simulation), stats, maxHerbivores, maxPredators);
    }

    /**
     * Рисует только решётку без панели — слой, который не зависит
     * от масштаба полос численности.
     *
     * @param simulation симуляция
     * @return индексы палитры длиной {@code width * gridHeight}
     */
    public byte[] renderGridLayer(Simulation simulation) {
        byte[] pixels = new byte[width * gridHeight];
        java.util.Arrays.fill(pixels, (byte) BG);

        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                Position position = new Position(x, y);
                int color = simulation.grid().isWater(position)
                        ? WATER
                        : grassIndex(simulation.grid().vegetationAt(position));
                fillRect(pixels, x * cell + 1, y * cell + 1, cell - 1, cell - 1, color);
            }
        }
        for (Creature creature : simulation.creatures()) {
            int px = creature.position().x() * cell + cell / 2;
            int py = creature.position().y() * cell + cell / 2;
            int size = Math.max(2, cell / 2);
            fillRect(pixels, px - size / 2, py - size / 2, size, size,
                    creature.species() == Species.HERBIVORE ? HERBIVORE : PREDATOR);
        }
        return pixels;
    }

    /**
     * Добавляет к слою решётки панель численности и прогресс поколений.
     *
     * @param gridLayer    слой решётки из {@link #renderGridLayer(Simulation)}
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
        fillRect(pixels, 0, gridHeight, width, PANEL_HEIGHT, PANEL);
        drawText(pixels, 3, gridHeight + 3, "H" + stats.herbivores(), TEXT);
        drawText(pixels, 3, gridHeight + 3 + ROW_HEIGHT, "P" + stats.predators(), TEXT);
        drawBar(pixels, gridHeight + 4, stats.herbivores(), maxHerbivores, HERBIVORE);
        drawBar(pixels, gridHeight + 4 + ROW_HEIGHT, stats.predators(), maxPredators, PREDATOR);
        int progress = (int) Math.round((double) stats.generation() / maxGeneration * width);
        fillRect(pixels, 0, height - 2, Math.min(width, progress), 2, TEXT);
        return pixels;
    }

    private void drawBar(byte[] pixels, int top, int value, int max, int color) {
        int trackWidth = width - BAR_LEFT - 4;
        fillRect(pixels, BAR_LEFT, top, trackWidth, 6, BG);
        if (max <= 0) {
            return;
        }
        int filled = (int) Math.round((double) Math.min(value, max) / max * trackWidth);
        fillRect(pixels, BAR_LEFT, top, filled, 6, color);
    }

    private int grassIndex(int level) {
        if (level <= 0) {
            return DIRT;
        }
        int max = Math.max(1, config.maxVegetation());
        int bucket = (int) Math.ceil(level * 4.0 / max);
        return switch (Math.min(4, Math.max(1, bucket))) {
            case 1 -> GRASS_1;
            case 2 -> GRASS_2;
            case 3 -> GRASS_3;
            default -> GRASS_4;
        };
    }

    private void fillRect(byte[] pixels, int x, int y, int w, int h, int color) {
        int x0 = Math.max(0, x);
        int y0 = Math.max(0, y);
        int x1 = Math.min(width, x + w);
        int y1 = Math.min(height, y + h);
        for (int py = y0; py < y1; py++) {
            int row = py * width;
            for (int px = x0; px < x1; px++) {
                pixels[row + px] = (byte) color;
            }
        }
    }

    private void drawText(byte[] pixels, int x, int y, String text, int color) {
        int cursor = x;
        for (char ch : text.toCharArray()) {
            String[] glyph = FONT.get(ch);
            if (glyph == null) {
                cursor += 4;
                continue;
            }
            for (int row = 0; row < glyph.length; row++) {
                String line = glyph[row];
                for (int col = 0; col < line.length(); col++) {
                    if (line.charAt(col) == '1') {
                        fillRect(pixels, cursor + col * TEXT_SCALE, y + row * TEXT_SCALE,
                                TEXT_SCALE, TEXT_SCALE, color);
                    }
                }
            }
            cursor += (glyph[0].length() + 1) * TEXT_SCALE;
        }
    }

    private static Map<Character, String[]> font() {
        Map<Character, String[]> map = new HashMap<>();
        map.put('0', new String[]{"111", "101", "101", "101", "111"});
        map.put('1', new String[]{"010", "110", "010", "010", "111"});
        map.put('2', new String[]{"111", "001", "111", "100", "111"});
        map.put('3', new String[]{"111", "001", "111", "001", "111"});
        map.put('4', new String[]{"101", "101", "111", "001", "001"});
        map.put('5', new String[]{"111", "100", "111", "001", "111"});
        map.put('6', new String[]{"111", "100", "111", "101", "111"});
        map.put('7', new String[]{"111", "001", "010", "010", "010"});
        map.put('8', new String[]{"111", "101", "111", "101", "111"});
        map.put('9', new String[]{"111", "101", "111", "001", "111"});
        map.put('H', new String[]{"101", "101", "111", "101", "101"});
        map.put('P', new String[]{"111", "101", "111", "100", "100"});
        map.put('G', new String[]{"111", "100", "101", "101", "111"});
        map.put(' ', new String[]{"000", "000", "000", "000", "000"});
        map.put(':', new String[]{"000", "010", "000", "010", "000"});
        return Map.copyOf(map);
    }
}
