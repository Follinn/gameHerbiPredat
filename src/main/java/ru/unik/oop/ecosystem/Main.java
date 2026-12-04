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
 * Точка входа консольного приложения.
 *
 * <p>Без аргументов запускается интерактивный режим. Если задано
 * {@code --generations N} (или флаг {@code --batch}), выполняется партия
 * из N поколений с итоговой таблицей и графиком. Если задано
 * {@code --record file.gif}, та же партия записывается в анимированный GIF.</p>
 *
 * <p>Параметры: {@code --seed}, {@code --width}, {@code --height},
 * {@code --herbivores}, {@code --predators}, {@code --generations},
 * {@code --record}, {@code --cell}, {@code --delay}, {@code --no-color}.</p>
 */
public final class Main {

    private Main() {
    }

    /**
     * Запускает приложение.
     *
     * @param args параметры командной строки
     */
    public static void main(String[] args) {
        Map<String, String> options = parse(args);
        long seed = Long.parseLong(options.getOrDefault("seed", "42"));
        int width = Integer.parseInt(options.getOrDefault("width", "20"));
        int height = Integer.parseInt(options.getOrDefault("height", "20"));
        int herbivores = Integer.parseInt(options.getOrDefault("herbivores", "30"));
        int predators = Integer.parseInt(options.getOrDefault("predators", "10"));
        int generations = Integer.parseInt(options.getOrDefault("generations", "0"));
        int cell = Integer.parseInt(options.getOrDefault("cell", "10"));
        int delay = Integer.parseInt(options.getOrDefault("delay", "8"));
        boolean batch = options.containsKey("batch") || generations > 0;
        boolean color = !options.containsKey("no-color") && System.getenv("NO_COLOR") == null;

        SimulationConfig config = configFrom(options, width, height);
        MapSpec mapSpec = mapSpecFrom(options);
        String record = options.get("record");
        if (record != null) {
            try {
                AnimationExporter.Result result = AnimationExporter.export(seed, config, mapSpec,
                        herbivores, predators, generations == 0 ? 120 : generations,
                        cell, delay, Path.of(record));
                System.out.printf(Locale.ROOT, "Готово: %s — %d кадров, %d×%d, %.1f с%n",
                        result.file(), result.frames(), result.width(), result.height(),
                        result.seconds());
            } catch (IOException e) {
                System.err.println("Не удалось записать анимацию: " + e.getMessage());
                System.exit(1);
            }
            return;
        }
        if (batch) {
            runBatch(config, mapSpec, seed, herbivores, predators,
                    generations == 0 ? 50 : generations, color);
        } else {
            new ConsoleApp(config, seed, herbivores, predators,
                    System.in, System.out, color, mapSpec).run();
        }
    }

    private static void runBatch(SimulationConfig config, MapSpec mapSpec, long seed,
                                 int herbivores, int predators, int generations,
                                 boolean color) {
        Simulation simulation = new Simulation(seed, config, mapSpec);
        simulation.populateRandom(herbivores, predators);
        ConsoleRenderer renderer = new ConsoleRenderer(color);
        System.out.println("Партия: решётка " + config.width() + "×" + config.height()
                + ", зерно " + seed + ", поколений " + generations
                + ", старт: " + herbivores + " травоядных и " + predators + " хищников.");
        if (mapSpec != null) {
            System.out.println("Карта: " + mapSpec + ", воды "
                    + simulation.grid().waterCells() + " клеток.");
        }
        System.out.println();
        int step = Math.max(1, generations / 10);
        for (int i = 1; i <= generations; i++) {
            GenerationStats stats = simulation.step().stats();
            if (i == 1 || i == generations || i % step == 0) {
                System.out.println(renderer.renderStatsPanel(stats,
                        i > 1 ? simulation.history().get(simulation.history().size() - 2) : null,
                        config));
            }
        }
        System.out.println();
        System.out.println(renderer.renderChart(simulation.history()));
        System.out.println();
        System.out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        System.out.println(renderer.renderLegend());
        System.out.println();
        System.out.println(renderer.renderHistory(simulation.history()));
    }

    private static MapSpec mapSpecFrom(Map<String, String> options) {
        if (!options.containsKey("map")) {
            return null;
        }
        MapSpec spec = MapSpec.of(MapPreset.byName(options.get("map")));
        if (options.containsKey("density")) {
            spec = spec.withDensity(Double.parseDouble(options.get("density")));
        }
        if (options.containsKey("water")) {
            spec = spec.withWaterShare(Double.parseDouble(options.get("water")));
        }
        if (options.containsKey("scale")) {
            spec = spec.withScale(Integer.parseInt(options.get("scale")));
        }
        return spec;
    }

    private static SimulationConfig configFrom(Map<String, String> options, int width, int height) {
        SimulationConfig.Builder builder = SimulationConfig.builder(width, height);
        if (options.containsKey("max-veg")) {
            builder.maxVegetation(Integer.parseInt(options.get("max-veg")));
        }
        if (options.containsKey("veg-growth")) {
            builder.vegetationGrowth(Integer.parseInt(options.get("veg-growth")));
        }
        if (options.containsKey("bite")) {
            builder.biteSize(Integer.parseInt(options.get("bite")));
        }
        if (options.containsKey("pred-metabolism")) {
            builder.predatorMetabolism(Integer.parseInt(options.get("pred-metabolism")));
        }
        if (options.containsKey("pred-gain")) {
            builder.predatorGainRatio(Double.parseDouble(options.get("pred-gain")));
        }
        if (options.containsKey("pred-threshold")) {
            builder.predatorReproThreshold(Integer.parseInt(options.get("pred-threshold")));
        }
        if (options.containsKey("herb-threshold")) {
            builder.herbivoreReproThreshold(Integer.parseInt(options.get("herb-threshold")));
        }
        return builder.build();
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
