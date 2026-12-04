package ru.unik.oop.ecosystem.model;

import java.util.Random;

/**
 * Генератор карты: заполняет решётку растительностью и водой по пресету.
 *
 * <p>Генератор детерминирован: при одном зерне и одинаковых параметрах
 * получается одинаковая карта. Рельеф строится сглаженным шумом
 * (value noise с билинейной интерполяцией), поэтому пятна травы и острова
 * выходят связными, а не «солью с перцем».</p>
 *
 * <p>Вода непроходима для существ, растительности на ней нет.</p>
 */
public final class MapGenerator {

    private MapGenerator() {
    }

    /**
     * Заполняет решётку по параметрам карты.
     *
     * @param grid   решётка (пустая)
     * @param config конфигурация симуляции: задаёт максимальную растительность
     * @param spec   параметры карты
     * @param random генератор случайных чисел
     */
    public static void fill(Grid grid, SimulationConfig config, MapSpec spec, Random random) {
        int width = grid.width();
        int height = grid.height();
        int max = config.maxVegetation();
        int scale = Math.max(1, spec.scale());

        double[][] height2d = valueNoise(width, height, scale, random);
        double[][] detail = valueNoise(width, height, Math.max(1, scale / 2), random);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                height2d[y][x] = 0.7 * height2d[y][x] + 0.3 * detail[y][x];
            }
        }

        switch (spec.preset()) {
            case MEADOW -> meadow(grid, max, spec, random);
            case PATCHES -> patches(grid, max, spec, height2d);
            case ISLANDS -> islands(grid, max, spec, height2d, random);
            case RIVER -> river(grid, max, spec, height2d, random);
            case LAKES -> lakes(grid, max, spec, height2d, random);
            default -> throw new IllegalStateException("Неизвестный пресет: " + spec.preset());
        }
    }

    private static void meadow(Grid grid, int max, MapSpec spec, Random random) {
        double peak = spec.density() * max;
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                if (random.nextDouble() < spec.waterShare()) {
                    grid.setWater(position, true);
                    continue;
                }
                grid.setVegetation(position, clamp((int) Math.round(peak * random.nextDouble()), max));
            }
        }
    }

    private static void patches(Grid grid, int max, MapSpec spec, double[][] noise) {
        double peak = spec.density() * max;
        double threshold = spec.waterShare() <= 0 ? Double.NEGATIVE_INFINITY
                : quantile(noise, spec.waterShare());
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                double value = noise[y][x];
                if (value <= threshold) {
                    grid.setWater(position, true);
                    continue;
                }
                double shaped = Math.pow(clamp01((value - 0.25) / 0.75), 1.4);
                grid.setVegetation(position, clamp((int) Math.round(peak * shaped), max));
            }
        }
    }

    private static void islands(Grid grid, int max, MapSpec spec, double[][] noise, Random random) {
        int width = grid.width();
        int height = grid.height();
        int area = width * height;
        int landTarget = (int) Math.round((1.0 - spec.waterShare()) * area);
        int islandCount = clampInt((int) Math.round((double) area / (spec.scale() * spec.scale() * 9)),
                1, 8);

        double[][] score = new double[height][width];
        for (double[] row : score) {
            java.util.Arrays.fill(row, Double.MAX_VALUE);
        }
        for (int i = 0; i < islandCount; i++) {
            double cx = random.nextDouble() * width;
            double cy = random.nextDouble() * height;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    double dx = (x - cx) / spec.scale();
                    double dy = (y - cy) / spec.scale();
                    score[y][x] = Math.min(score[y][x], dx * dx + dy * dy);
                }
            }
        }
        // Ближайшие к центрам клетки становятся сушей — ровно нужная доля.
        boolean[][] land = thresholdSmallest(score, noise, landTarget);
        double peak = spec.density() * max;
        double maxScore = maxOf(score);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position position = new Position(x, y);
                if (!land[y][x]) {
                    grid.setWater(position, true);
                    continue;
                }
                double fertility = 1.0 - Math.min(1.0, score[y][x] / Math.max(1e-9, maxScore));
                grid.setVegetation(position,
                        clamp((int) Math.round(peak * (0.35 + 0.65 * fertility)), max));
            }
        }
    }

    private static void river(Grid grid, int max, MapSpec spec, double[][] noise, Random random) {
        int width = grid.width();
        int height = grid.height();
        boolean[][] wet = new boolean[height][width];
        double target = spec.waterShare() * width * height;
        int riverCount = spec.waterShare() <= 0 ? 0
                : clampInt((int) Math.ceil(target / Math.max(width, height)), 1, 5);
        double widthPerRiver = target / riverCount / Math.max(width, height);
        int thickness = clampInt((int) Math.round((widthPerRiver - 1) / 2), 0, 3);
        for (int r = 0; r < riverCount; r++) {
            boolean vertical = random.nextBoolean();
            int span = vertical ? width : height;
            int steps = vertical ? height : width;
            double pos = random.nextDouble() * span;
            for (int step = 0; step < steps; step++) {
                int moving = (int) Math.round(pos);
                for (int t = -thickness; t <= thickness; t++) {
                    int x = vertical ? moving + t : step;
                    int y = vertical ? step : moving + t;
                    if (x >= 0 && x < width && y >= 0 && y < height) {
                        wet[y][x] = true;
                    }
                }
                pos += (random.nextDouble() - 0.5) * 1.6;
                pos = Math.max(thickness, Math.min(span - 1 - thickness, pos));
            }
        }
        double peak = spec.density() * max;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position position = new Position(x, y);
                if (wet[y][x]) {
                    grid.setWater(position, true);
                    continue;
                }
                boolean bank = isNearWater(wet, x, y, 1);
                double value = bank ? 0.55 + 0.45 * noise[y][x] : 0.25 + 0.75 * noise[y][x];
                grid.setVegetation(position, clamp((int) Math.round(peak * value), max));
            }
        }
    }

    private static void lakes(Grid grid, int max, MapSpec spec, double[][] noise, Random random) {
        int width = grid.width();
        int height = grid.height();
        int area = width * height;
        int waterTarget = (int) Math.round(spec.waterShare() * area);
        int lakeCount = clampInt((int) Math.round((double) area
                / (spec.scale() * spec.scale() * 3)), 1, 8);

        double[][] score = new double[height][width];
        for (double[] row : score) {
            java.util.Arrays.fill(row, Double.MAX_VALUE);
        }
        for (int i = 0; i < lakeCount; i++) {
            double cx = random.nextDouble() * width;
            double cy = random.nextDouble() * height;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    double dx = (x - cx) / Math.max(1.0, spec.scale() * 0.7);
                    double dy = (y - cy) / Math.max(1.0, spec.scale() * 0.7);
                    score[y][x] = Math.min(score[y][x], dx * dx + dy * dy);
                }
            }
        }
        boolean[][] wet = thresholdSmallest(score, noise, waterTarget);
        double peak = spec.density() * max;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position position = new Position(x, y);
                if (wet[y][x]) {
                    grid.setWater(position, true);
                    continue;
                }
                boolean bank = isNearWater(wet, x, y, 1);
                double value = bank ? 0.6 + 0.4 * noise[y][x] : 0.2 + 0.8 * noise[y][x];
                grid.setVegetation(position, clamp((int) Math.round(peak * value), max));
            }
        }
    }

    private static boolean isNearWater(boolean[][] wet, int x, int y, int radius) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int nx = x + dx;
                int ny = y + dy;
                if (ny >= 0 && ny < wet.length && nx >= 0 && nx < wet[0].length && wet[ny][nx]) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Сглаженный шум со значениями 0..1. */
    private static double[][] valueNoise(int width, int height, int scale, Random random) {
        int latticeWidth = Math.max(2, width / scale + 2);
        int latticeHeight = Math.max(2, height / scale + 2);
        double[][] lattice = new double[latticeHeight][latticeWidth];
        for (double[] row : lattice) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        double[][] result = new double[height][width];
        for (int y = 0; y < height; y++) {
            double gy = (double) y / scale;
            int y0 = Math.min((int) gy, latticeHeight - 2);
            double fy = smooth(gy - y0);
            for (int x = 0; x < width; x++) {
                double gx = (double) x / scale;
                int x0 = Math.min((int) gx, latticeWidth - 2);
                double fx = smooth(gx - x0);
                double top = lattice[y0][x0] * (1 - fx) + lattice[y0][x0 + 1] * fx;
                double bottom = lattice[y0 + 1][x0] * (1 - fx) + lattice[y0 + 1][x0 + 1] * fx;
                result[y][x] = top * (1 - fy) + bottom * fy;
            }
        }
        return result;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Значение шума, ниже которого лежит заданная доля клеток. */
    private static double quantile(double[][] values, double fraction) {
        double[] flat = new double[values.length * values[0].length];
        int i = 0;
        for (double[] row : values) {
            for (double value : row) {
                flat[i++] = value;
            }
        }
        java.util.Arrays.sort(flat);
        int index = (int) Math.floor(clamp01(fraction) * (flat.length - 1));
        return flat[Math.max(0, Math.min(flat.length - 1, index))];
    }

    /** Клетки с наименьшими значениями score (с шумом для неровной границы). */
    private static boolean[][] thresholdSmallest(double[][] score, double[][] noise, int count) {
        int height = score.length;
        int width = score[0].length;
        int total = height * width;
        int target = Math.max(0, Math.min(total, count));
        Integer[] order = new Integer[total];
        for (int i = 0; i < total; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Double.compare(
                score[a / width][a % width] + (noise[a / width][a % width] - 0.5) * 0.05,
                score[b / width][b % width] + (noise[b / width][b % width] - 0.5) * 0.05));
        boolean[][] selected = new boolean[height][width];
        for (int i = 0; i < target; i++) {
            int index = order[i];
            selected[index / width][index % width] = true;
        }
        return selected;
    }

    private static double maxOf(double[][] values) {
        double max = 0;
        for (double[] row : values) {
            for (double value : row) {
                if (value < Double.MAX_VALUE) {
                    max = Math.max(max, value);
                }
            }
        }
        return max;
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
