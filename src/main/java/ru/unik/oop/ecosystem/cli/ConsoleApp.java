package ru.unik.oop.ecosystem.cli;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Scanner;
import ru.unik.oop.ecosystem.model.GenerationResult;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.StripeExecutor;

/** Управление поколениями и размером поля из терминала. */
public final class ConsoleApp {
    private static final String HELP = """
            next [n]                 пройти одно или несколько поколений
            mapsize высота ширина    создать поле нового размера
            newmap [зерно]           начать заново на поле текущего размера
            save путь                сохранить поколение в файл
            load путь                продолжить из файла
            history                  показать статистику по поколениям
            quit                     выйти""";

    private final Scanner scanner;
    private final PrintStream out;
    private final ConsoleRenderer renderer;
    private final StripeExecutor executor;
    private Simulation simulation;
    private GenerationStats stats;

    public ConsoleApp(SimulationConfig config, long seed, InputStream in, PrintStream out,
                      boolean color) {
        this(config, seed, in, out, color, new StripeExecutor(1));
    }

    public ConsoleApp(SimulationConfig config, long seed, InputStream in, PrintStream out,
                      boolean color, StripeExecutor executor) {
        this.executor = executor;
        this.scanner = new Scanner(in, StandardCharsets.UTF_8);
        this.out = out;
        this.renderer = new ConsoleRenderer(color);
        restart(config, seed);
    }

    private void restart(SimulationConfig config, long seed) {
        simulation = initialGame(config, seed);
        stats = simulation.snapshotStats();
    }

    static Simulation initialGame(SimulationConfig config, long seed) {
        long area = (long) config.width() * config.height();
        if (area > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Слишком большая решётка");
        }
        int herbivores = Math.max(1, (int) Math.round(area * 0.13));
        int predators = Math.min((int) area - herbivores, Math.max(1, (int) Math.round(area * 0.036)));
        Simulation game = new Simulation(seed, config);
        game.populateRandom(herbivores, predators);
        return game;
    }

    private void showMap() {
        out.printf("Решётка %d×%d, зерно %d%n", simulation.grid().width(),
                simulation.grid().height(), simulation.seed());
        out.println(renderer.renderStats(stats));
        printGrid();
        out.println(renderer.renderLegend());
    }

    private void printGrid() {
        if ((long) simulation.grid().width() * simulation.grid().height() <= 10_000) {
            out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        }
    }

    public void run() {
        showMap();
        out.println(HELP);
        while (true) {
            out.print("> ");
            out.flush();
            if (!scanner.hasNextLine()) {
                return;
            }
            String line = scanner.nextLine().strip();
            String[] parts = line.split("\\s+");
            try {
                switch (parts[0].toLowerCase(Locale.ROOT)) {
                    case "" -> { }
                    case "quit", "exit" -> { return; }
                    case "help" -> out.println(HELP);
                    case "next", "step", "run" -> {
                        if (parts.length > 2) {
                            throw new IllegalArgumentException("Формат: next [n]");
                        }
                        advance(parts.length == 2 ? Integer.parseInt(parts[1]) : 1);
                    }
                    case "mapsize", "size" -> {
                        if (parts.length != 3) {
                            throw new IllegalArgumentException("Формат: mapsize высота ширина");
                        }
                        int height = Integer.parseInt(parts[1]);
                        int width = Integer.parseInt(parts[2]);
                        restart(simulation.config().withSize(width, height), simulation.seed());
                        showMap();
                    }
                    case "newmap", "seed" -> {
                        if (parts.length > 2) {
                            throw new IllegalArgumentException("Формат: newmap [зерно]");
                        }
                        long seed = parts.length == 2 ? Long.parseLong(parts[1]) : simulation.seed() + 1;
                        restart(simulation.config(), seed);
                        showMap();
                    }
                    case "save", "load" -> {
                        String[] command = line.split("\\s+", 2);
                        if (command.length != 2) {
                            throw new IllegalArgumentException("Укажите путь к файлу");
                        }
                        Path file = Path.of(command[1]);
                        if (parts[0].equalsIgnoreCase("save")) {
                            simulation.save(file);
                            out.println("Сохранено поколение " + simulation.generation());
                        } else {
                            simulation = Simulation.load(file);
                            var history = simulation.history();
                            stats = history.isEmpty() ? simulation.snapshotStats() : history.getLast();
                            showMap();
                        }
                    }
                    case "history" -> out.println(renderer.renderHistory(simulation.history()));
                    default -> out.println("Неизвестная команда. Введите help.");
                }
            } catch (IllegalArgumentException | IOException ex) {
                out.println("Ошибка: " + ex.getMessage());
            }
        }
    }

    /** Выводит журнал поколений и итоговую карту. */
    public void advance(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("Число поколений должно быть положительным");
        }
        for (int i = 0; i < count; i++) {
            GenerationResult result = simulation.step(executor);
            stats = result.stats();
            out.println(renderer.renderStats(stats));
            out.println(renderer.renderDigest(result.events()));
        }
        printGrid();
    }
}
