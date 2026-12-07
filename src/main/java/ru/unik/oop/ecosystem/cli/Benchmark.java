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
        Simulation one = ConsoleApp.initialGame(config, seed);
        Simulation eight = ConsoleApp.initialGame(config, seed);
        long serialTime = 0;
        long parallelTime = 0;
        try (var serial = new StripeExecutor(1); var parallel = new StripeExecutor(8)) {
            // Первый шаг прогревает JVM и создаёт рабочие потоки.
            for (int i = 0; i <= count; i++) {
                GenerationResult a;
                GenerationResult b;
                long start = System.nanoTime();
                long middle;
                if (i % 2 == 0) {
                    a = one.step(serial);
                    middle = System.nanoTime();
                    b = eight.step(parallel);
                } else {
                    b = eight.step(parallel);
                    middle = System.nanoTime();
                    a = one.step(serial);
                }
                long end = System.nanoTime();
                if (i > 0) {
                    serialTime += i % 2 == 0 ? middle - start : end - middle;
                    parallelTime += i % 2 == 0 ? end - middle : middle - start;
                }
                if (!a.equals(b)) {
                    throw new IllegalStateException("Разные события или статистика поколения " + a.generation());
                }
            }
        }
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
        out.printf(Locale.ROOT, "%d×%d, зерно %d, 1 прогрев + %d поколений%n"
                + "1 поток: %.3f с; 8 потоков: %.3f с; T1/T8 = %.2f%n"
                + "События, статистика и полные снимки совпадают.%n",
                config.width(), config.height(), seed, count, serialTime / 1e9, parallelTime / 1e9,
                (double) serialTime / parallelTime);
    }
}
