package ru.unik.oop.ecosystem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import ru.unik.oop.ecosystem.cli.AnimationExporter;
import ru.unik.oop.ecosystem.cli.ConsoleApp;
import ru.unik.oop.ecosystem.cli.ConsoleRenderer;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.MapPreset;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Точка входа.
 *
 * <p>Без аргументов запускается консоль. С {@code --generations N} выполняется
 * партия с таблицей и графиком, с {@code --record файл.gif} — запись анимации.</p>
 *
 * <p>Параметры: {@code --seed}, {@code --width}, {@code --height},
 * {@code --herbivores}, {@code --predators}, {@code --generations},
 * {@code --map}, {@code --density}, {@code --water}, {@code --scale},
 * {@code --record}, {@code --cell}, {@code --delay}, {@code --no-color}.</p>
 */
public final class Main {

    private Main() {
    }

    /** Доля клеток, занятых травоядными при запуске без явной численности. */
    private static final double HERBIVORE_DENSITY = 0.13;
    /** Доля клеток, занятых хищниками при запуске без явной численности. */
    private static final double PREDATOR_DENSITY = 0.036;

    private static int defaultCount(double density, int area) {
        return Math.max(1, (int) Math.round(density * area));
    }

    /**
     * Запускает приложение.
     *
     * @param args параметры командной строки
     */
    public static void main(String[] args) {
        Map<String, String> options = parse(args);
        long seed = number(options, "seed", 42);
        int width = number(options, "width", 24);
        int height = number(options, "height", 16);
        int herbivores = number(options, "herbivores", -1);
        int predators = number(options, "predators", -1);
        if (herbivores < 0) {
            herbivores = defaultCount(HERBIVORE_DENSITY, width * height);
        }
        if (predators < 0) {
            predators = defaultCount(PREDATOR_DENSITY, width * height);
        }
        int generations = number(options, "generations", 0);
        int cell = number(options, "cell", 10);
        int delay = number(options, "delay", 6);
        boolean color = !options.containsKey("no-color") && System.getenv("NO_COLOR") == null;

        SimulationConfig config = SimulationConfig.standard(width, height);
        MapSpec mapSpec = mapSpec(options);

        if (options.containsKey("record")) {
            record(seed, config, mapSpec, herbivores, predators,
                    generations == 0 ? 120 : generations, cell, delay, options.get("record"));
            return;
        }
        if (generations > 0 || options.containsKey("batch")) {
            batch(seed, config, mapSpec, herbivores, predators,
                    generations == 0 ? 50 : generations, color);
            return;
        }
        new ConsoleApp(config, seed, herbivores, predators, mapSpec,
                System.in, System.out, color).run();
    }

    private static void record(long seed, SimulationConfig config, MapSpec mapSpec,
                               int herbivores, int predators, int generations, int cell,
                               int delay, String file) {
        Simulation simulation = new Simulation(seed, config, mapSpec);
        populate(simulation, herbivores, predators);
        try {
            AnimationExporter.Result result = AnimationExporter.export(simulation, generations,
                    cell, delay, Path.of(file));
            System.out.printf(Locale.ROOT, "Готово: %s — %d кадров, %d×%d, %.1f с%n",
                    result.file(), result.frames(), result.width(), result.height(),
                    result.seconds());
        } catch (IOException e) {
            System.err.println("Не удалось записать анимацию: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void batch(long seed, SimulationConfig config, MapSpec mapSpec,
                              int herbivores, int predators, int generations, boolean color) {
        Simulation simulation = new Simulation(seed, config, mapSpec);
        populate(simulation, herbivores, predators);
        ConsoleRenderer renderer = new ConsoleRenderer(color);
        GenerationStats start = simulation.snapshotStats();
        System.out.println("Партия: " + config.width() + "×" + config.height()
                + ", карта: " + mapSpec + ", зерно " + seed
                + ", поколений " + generations + ".");
        System.out.println("Старт: травоядных " + start.herbivores()
                + ", хищников " + start.predators() + ".");
        System.out.println();

        int every = Math.max(1, generations / 10);
        for (int i = 1; i <= generations; i++) {
            GenerationStats stats = simulation.step().stats();
            if (i == 1 || i == generations || i % every == 0) {
                System.out.println(renderer.renderStats(stats));
            }
        }
        System.out.println();
        System.out.println(renderer.renderChart(simulation.history()));
        System.out.println();
        System.out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        System.out.println(renderer.renderLegend());
    }

    /**
     * Расселяет существ; если их больше, чем клеток суши, численность обоих
     * видов уменьшается пропорционально, чтобы соотношение сохранилось.
     */
    private static void populate(Simulation simulation, int herbivores, int predators) {
        int land = simulation.config().width() * simulation.config().height()
                - simulation.grid().waterCells();
        int total = herbivores + predators;
        if (total > land && total > 0) {
            double factor = (double) land / total;
            herbivores = (int) Math.floor(herbivores * factor);
            predators = (int) Math.floor(predators * factor);
        }
        simulation.populateRandom(herbivores, predators);
    }

    private static MapSpec mapSpec(Map<String, String> options) {
        if (!options.containsKey("map")) {
            return MapSpec.meadow();
        }
        MapSpec spec = MapSpec.of(MapPreset.byName(options.get("map")));
        if (options.containsKey("density")) {
            spec = spec.withDensity(decimal(options.get("density")));
        }
        if (options.containsKey("water")) {
            spec = spec.withWater(decimal(options.get("water")));
        }
        if (options.containsKey("scale")) {
            spec = spec.withScale(number(options, "scale", 5));
        }
        return spec;
    }

    private static int number(Map<String, String> options, String key, int fallback) {
        return options.containsKey(key) ? Integer.parseInt(options.get(key)) : fallback;
    }

    private static double decimal(String text) {
        return Double.parseDouble(text.replace(',', '.'));
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String key = arg.substring(2);
            if (key.equals("batch") || key.equals("no-color")) {
                options.put(key, "true");
            } else if (i + 1 < args.length) {
                options.put(key, args[++i]);
            }
        }
        return options;
    }
}
