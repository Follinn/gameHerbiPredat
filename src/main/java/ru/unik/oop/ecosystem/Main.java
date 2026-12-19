package ru.unik.oop.ecosystem;

import java.io.IOException;
import ru.unik.oop.ecosystem.cli.Benchmark;
import ru.unik.oop.ecosystem.cli.ConsoleApp;
import ru.unik.oop.ecosystem.gui.EcosystemWindow;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.StripeExecutor;

/** Запуск консоли, графического окна или сравнения потоков. */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        boolean benchmark = java.util.Arrays.asList(args).contains("--benchmark");
        boolean gui = false;
        int threads = 1;
        int width = benchmark ? 2000 : 24;
        int height = benchmark ? 1000 : 16;
        long seed = 42;
        int generations = 0;
        boolean color = System.console() != null && System.getenv("NO_COLOR") == null;
        try {
            for (int i = 0; i < args.length; i++) {
                String option = args[i];
                if (option.equals("--benchmark")) {
                    continue;
                }
                if (option.equals("--gui")) {
                    gui = true;
                    continue;
                }
                if (option.equals("--no-color")) {
                    color = false;
                    continue;
                }
                if (i + 1 == args.length) {
                    throw new IllegalArgumentException("Для " + option + " нужно значение");
                }
                String value = args[++i];
                switch (option) {
                    case "--threads" -> threads = Integer.parseInt(value);
                    case "--width" -> width = Integer.parseInt(value);
                    case "--height" -> height = Integer.parseInt(value);
                    case "--seed" -> seed = Long.parseLong(value);
                    case "--generations" -> {
                        generations = Integer.parseInt(value);
                        if (generations <= 0) {
                            throw new IllegalArgumentException("Укажите положительное число поколений");
                        }
                    }
                    default -> throw new IllegalArgumentException("Неизвестный параметр " + option);
                }
            }
            var config = SimulationConfig.standard(width, height);
            if (gui) {
                if (benchmark || generations > 0) {
                    throw new IllegalArgumentException("Для --gui доступны размер, зерно и число потоков");
                }
                EcosystemWindow.open(config, seed, threads);
                return;
            }
            if (benchmark) {
                Benchmark.run(config, seed, generations == 0 ? 3 : generations, System.out);
                return;
            }
            try (var executor = new StripeExecutor(threads)) {
                ConsoleApp app = new ConsoleApp(config, seed, System.in, System.out, color, executor);
                if (generations > 0) {
                    app.advance(generations);
                } else {
                    app.run();
                }
            }
        } catch (IllegalArgumentException | IOException ex) {
            System.err.println("Ошибка: " + ex.getMessage());
            System.exit(1);
        }
    }
}
