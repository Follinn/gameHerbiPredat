package ru.unik.oop.ecosystem;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import ru.unik.oop.ecosystem.cli.ConsoleApp;
import ru.unik.oop.ecosystem.cli.ConsoleRenderer;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Точка входа консольного приложения.
 *
 * <p>Без аргументов запускается интерактивный режим. Если задано
 * {@code --generations N} (или флаг {@code --batch}), выполняется партия
 * из N поколений с итоговой таблицей и графиком — удобно для проверки
 * воспроизводимости.</p>
 *
 * <p>Параметры: {@code --seed}, {@code --width}, {@code --height},
 * {@code --herbivores}, {@code --predators}, {@code --generations},
 * {@code --no-color}.</p>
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
        boolean color = !options.containsKey("no-color") && System.getenv("NO_COLOR") == null;

        SimulationConfig config = SimulationConfig.standard(width, height);
        if (batch) {
            runBatch(config, seed, herbivores, predators,
                    generations == 0 ? 50 : generations, color);
        } else {
            new ConsoleApp(config, seed, herbivores, predators,
                    System.in, System.out, color).run();
        }
    }

    private static void runBatch(SimulationConfig config, long seed, int herbivores,
                                 int predators, int generations, boolean color) {
        Simulation simulation = new Simulation(seed, config);
        simulation.populateRandom(herbivores, predators);
        ConsoleRenderer renderer = new ConsoleRenderer(color);
        System.out.println("Партия: решётка " + config.width() + "×" + config.height()
                + ", зерно " + seed + ", поколений " + generations
                + ", старт: " + herbivores + " травоядных и " + predators + " хищников.");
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
