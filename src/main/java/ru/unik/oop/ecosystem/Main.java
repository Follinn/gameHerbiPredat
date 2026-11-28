package ru.unik.oop.ecosystem;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import ru.unik.oop.ecosystem.cli.ConsoleApp;
import ru.unik.oop.ecosystem.cli.ConsoleRenderer;
import ru.unik.oop.ecosystem.model.GenerationResult;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Точка входа консольного приложения.
 *
 * <p>Без аргументов запускается интерактивный режим. Если задано
 * {@code --generations N} (или флаг {@code --batch}), выполняется партия
 * из N поколений с таблицей статистики — удобно для проверки
 * воспроизводимости.</p>
 *
 * <p>Параметры: {@code --seed}, {@code --width}, {@code --height},
 * {@code --herbivores}, {@code --predators}, {@code --generations}.</p>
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
        boolean batch = options.containsKey("batch") || generations > 0;

        SimulationConfig config = SimulationConfig.standard(width, height);
        if (batch) {
            runBatch(config, seed, herbivores, predators, generations == 0 ? 50 : generations);
        } else {
            new ConsoleApp(config, seed, herbivores, predators, System.in, System.out).run();
        }
    }

    private static void runBatch(SimulationConfig config, long seed, int herbivores,
                                 int predators, int generations) {
        Simulation simulation = new Simulation(seed, config);
        simulation.populateRandom(herbivores, predators);
        ConsoleRenderer renderer = new ConsoleRenderer();
        System.out.printf(Locale.ROOT, "Партия: зерно=%d, решётка=%dx%d, поколений=%d%n",
                seed, config.width(), config.height(), generations);
        System.out.println(renderer.renderHistory(simulation.history()));
        System.out.println();
        for (int i = 0; i < generations; i++) {
            GenerationResult result = simulation.step();
            GenerationStats stats = result.stats();
            System.out.printf(Locale.ROOT, "gen=%d;herbivores=%d;predators=%d;vegetation=%d;births=%d;deaths=%d%n",
                    stats.generation(), stats.herbivores(), stats.predators(),
                    stats.vegetation(), stats.births(), stats.deaths());
        }
        System.out.println();
        System.out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        System.out.println(renderer.renderLegend());
        System.out.println(renderer.renderStats(simulation.snapshotStats()));
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String key = arg.substring(2);
            if (key.equals("batch")) {
                options.put("batch", "true");
            } else if (i + 1 < args.length) {
                options.put(key, args[++i]);
            }
        }
        return options;
    }
}
