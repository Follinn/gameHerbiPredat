package ru.unik.oop.ecosystem.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import ru.unik.oop.ecosystem.model.GenerationResult;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.StripeExecutor;

/** Сравнивает полный пересчёт поколения без вывода карты и файловых операций в замере. */
public final class Benchmark {
    private Benchmark() {}

    public static void run(SimulationConfig config, long seed, int count, PrintStream out) throws IOException {
        out.print(compare(config, seed, count));
    }

    /** Возвращает результаты сравнения для окна и консоли. */
    public static String compare(SimulationConfig config, long seed, int count) throws IOException {
        if (count < 1) {
            throw new IllegalArgumentException("Для сравнения нужен хотя бы один шаг после прогрева");
        }
        Simulation one = Simulation.initialGame(config, seed);
        Simulation eight = Simulation.initialGame(config, seed);
        long serialTime = 0;
        long parallelTime = 0;
        try (var serial = new StripeExecutor(1); var parallel = new StripeExecutor(8)) {
            // Прогрев создаёт рабочие потоки. Его время не входит в итог.
            checkResults(one.step(serial), eight.step(parallel));
            for (int i = 0; i < count; i++) {
                TimedStep single;
                TimedStep multi;
                // Чередуем порядок, чтобы один режим не запускался первым каждый раз.
                if (i % 2 == 0) {
                    multi = measure(eight, parallel);
                    single = measure(one, serial);
                } else {
                    single = measure(one, serial);
                    multi = measure(eight, parallel);
                }
                serialTime += single.nanos();
                parallelTime += multi.nanos();
                checkResults(single.result(), multi.result());
            }
        }
        checkSnapshots(one, eight);
        return String.format(Locale.ROOT, "%d×%d, зерно %d, шагов после прогрева: %d%n"
                + "1 поток: %.3f с, 8 потоков: %.3f с, T1/T8 = %.2f%n"
                + "События, статистика и полные снимки совпадают.%n",
                config.width(), config.height(), seed, count, serialTime / 1e9, parallelTime / 1e9,
                (double) serialTime / parallelTime);
    }

    private record TimedStep(GenerationResult result, long nanos) {}

    private static TimedStep measure(Simulation game, StripeExecutor executor) {
        long start = System.nanoTime();
        GenerationResult result = game.step(executor);
        return new TimedStep(result, System.nanoTime() - start);
    }

    private static void checkResults(GenerationResult first, GenerationResult second) {
        if (!first.equals(second)) {
            throw new IllegalStateException("Разные события или статистика поколения " + first.generation());
        }
    }

    private static void checkSnapshots(Simulation one, Simulation eight) throws IOException {
        Path directory = Files.createTempDirectory("ecosystem-benchmark-");
        Path first = directory.resolve("one.eco");
        Path second = directory.resolve("eight.eco");
        try {
            one.save(first);
            eight.save(second);
            if (Files.mismatch(first, second) != -1) {
                throw new IllegalStateException("Состояния симуляций различаются");
            }
        } finally {
            Files.deleteIfExists(first);
            Files.deleteIfExists(second);
            Files.deleteIfExists(directory);
        }
    }
}
