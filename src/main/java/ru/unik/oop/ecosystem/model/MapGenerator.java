package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Генератор карты: заполняет решётку травой и водой по пресету.
 *
 * <p>Один и тот же {@link Random} с одним зерном даёт одинаковую карту.
 * Рельеф строится по сглаженному шуму, поэтому пятна и берега получаются
 * связными. Шум переводится в процентили (0 — самая низкая клетка,
 * 1 — самая высокая), поэтому доля воды совпадает с заданной, а трава
 * гуще в высоких местах.</p>
 */
public final class MapGenerator {

    private MapGenerator() {
    }

    /**
     * Заполняет решётку по параметрам карты.
     *
     * @param grid   пустая решётка
     * @param config параметры симуляции (нужен максимум растительности)
     * @param spec   параметры карты
     * @param random источник случайности
     */
    public static void fill(Grid grid, SimulationConfig config, MapSpec spec, Random random) {
        double[][] noise = noise(grid, spec.scale(), random);
        if (spec.preset() == MapPreset.RIVER) {
            river(grid, config, spec, noise, random);
            return;
        }

        double[][] height = percentile(noise);
        double[][] distance = spec.preset() == MapPreset.ISLANDS
                || spec.preset() == MapPreset.LAKES
                ? percentile(distanceToCenters(grid, random))
                : null;

        for (Position position : cells(grid)) {
            double h = height[position.y()][position.x()];
            if (distance == null) {
                // Луг и пятна: вода в низинах, трава гуще на возвышенностях.
                if (h < spec.water()) {
                    place(grid, config, spec, position, -1);
                    continue;
                }
                double factor = (h - spec.water()) / Math.max(0.01, 1 - spec.water());
                if (spec.preset() == MapPreset.PATCHES) {
                    factor = factor * factor;
                }
                place(grid, config, spec, position, factor);
            } else {
                // Острова и озёра: вода зависит от близости к центрам.
                double d = distance[position.y()][position.x()];
                boolean islands = spec.preset() == MapPreset.ISLANDS;
                double factor = islands ? 1 - d : d;
                if (islands ? d > 1 - spec.water() : d < spec.water()) {
                    factor = -1;
                }
                place(grid, config, spec, position, factor);
            }
        }
    }

    /** Извилистая река; у берегов трава гуще. */
    private static void river(Grid grid, SimulationConfig config, MapSpec spec,
                              double[][] noise, Random random) {
        if (spec.water() <= 0) {
            for (Position position : cells(grid)) {
                place(grid, config, spec, position, noise[position.y()][position.x()]);
            }
            return;
        }
        int rivers = spec.water() > 0.25 ? 2 : 1;
        double thickness = Math.max(1, spec.water() * grid.width() / rivers / 2);
        double amplitude = grid.width() / 8.0;
        for (int r = 0; r < rivers; r++) {
            double center = (r + 0.5) * grid.width() / rivers;
            double phase = random.nextDouble() * Math.PI * 2;
            double frequency = 0.1 + random.nextDouble() * 0.15;
            for (int y = 0; y < grid.height(); y++) {
                double x0 = center + amplitude * Math.sin(y * frequency + phase);
                for (int x = 0; x < grid.width(); x++) {
                    Position position = new Position(x, y);
                    double distance = Math.abs(x - x0);
                    if (distance <= thickness) {
                        grid.setWater(position, true);
                    } else {
                        double bank = distance <= thickness + 2 ? 0.6 : 0.2;
                        place(grid, config, spec, position, bank + (1 - bank) * noise[y][x]);
                    }
                }
            }
        }
    }

    /** Ставит воду или траву: отрицательный {@code factor} означает воду. */
    private static void place(Grid grid, SimulationConfig config, MapSpec spec,
                              Position position, double factor) {
        if (factor < 0) {
            grid.setWater(position, true);
            return;
        }
        double value = spec.density() * config.maxVegetation() * Math.min(1, factor);
        grid.setVegetation(position, (int) Math.round(value));
    }

    /** Расстояние от каждой клетки до ближайшего случайного центра. */
    private static double[][] distanceToCenters(Grid grid, Random random) {
        int centers = Math.max(1, grid.width() * grid.height() / 40);
        double[][] distance = new double[grid.height()][grid.width()];
        for (double[] row : distance) {
            Arrays.fill(row, Double.MAX_VALUE);
        }
        for (int i = 0; i < centers; i++) {
            double cx = random.nextDouble() * grid.width();
            double cy = random.nextDouble() * grid.height();
            for (int y = 0; y < grid.height(); y++) {
                for (int x = 0; x < grid.width(); x++) {
                    distance[y][x] = Math.min(distance[y][x], Math.hypot(x - cx, y - cy));
                }
            }
        }
        return distance;
    }

    /** Сглаженный шум со значениями от 0 до 1. */
    private static double[][] noise(Grid grid, int scale, Random random) {
        int latticeWidth = grid.width() / scale + 2;
        int latticeHeight = grid.height() / scale + 2;
        double[][] lattice = new double[latticeHeight][latticeWidth];
        for (double[] row : lattice) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        double[][] result = new double[grid.height()][grid.width()];
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                int x0 = Math.min(x / scale, latticeWidth - 2);
                int y0 = Math.min(y / scale, latticeHeight - 2);
                double fx = smooth((double) x / scale - x0);
                double fy = smooth((double) y / scale - y0);
                double top = lattice[y0][x0] * (1 - fx) + lattice[y0][x0 + 1] * fx;
                double bottom = lattice[y0 + 1][x0] * (1 - fx) + lattice[y0 + 1][x0 + 1] * fx;
                result[y][x] = top * (1 - fy) + bottom * fy;
            }
        }
        return result;
    }

    /** Переводит значения в процентили: 0 — минимум, 1 — максимум. */
    private static double[][] percentile(double[][] values) {
        int height = values.length;
        int width = values[0].length;
        double[] sorted = new double[height * width];
        for (int y = 0; y < height; y++) {
            System.arraycopy(values[y], 0, sorted, y * width, width);
        }
        Arrays.sort(sorted);

        double[][] result = new double[height][width];
        double scale = Math.max(1, sorted.length - 1);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = Arrays.binarySearch(sorted, values[y][x]);
                result[y][x] = (index >= 0 ? index : Math.min(sorted.length - 1, -index - 1)) / scale;
            }
        }
        return result;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static Iterable<Position> cells(Grid grid) {
        List<Position> result = new ArrayList<>(grid.width() * grid.height());
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                result.add(new Position(x, y));
            }
        }
        return result;
    }
}
