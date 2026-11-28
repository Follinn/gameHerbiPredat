package ru.unik.oop.ecosystem.cli;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.Locale;
import java.util.Scanner;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.GenerationResult;
import ru.unik.oop.ecosystem.model.InvalidMoveException;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Консольное приложение: человек за консолью управляет симуляцией,
 * боты модели действуют при пересчёте поколения.
 *
 * <p>Команды вводятся построчно; ошибки модели перехватываются и печатаются,
 * состояние симуляции при этом не меняется.</p>
 */
public final class ConsoleApp {

    private final SimulationConfig config;
    private final long initialSeed;
    private final int initialHerbivores;
    private final int initialPredators;
    private final Scanner scanner;
    private final PrintStream out;
    private final ConsoleRenderer renderer = new ConsoleRenderer();
    private Simulation simulation;

    /**
     * @param config            конфигурация симуляции
     * @param seed              зерно генератора
     * @param initialHerbivores начальная численность травоядных
     * @param initialPredators  начальная численность хищников
     * @param in                поток ввода команд
     * @param out               поток вывода
     */
    public ConsoleApp(SimulationConfig config, long seed, int initialHerbivores,
                      int initialPredators, InputStream in, PrintStream out) {
        this.config = config;
        this.initialSeed = seed;
        this.initialHerbivores = initialHerbivores;
        this.initialPredators = initialPredators;
        this.scanner = new Scanner(in, "UTF-8");
        this.out = out;
        this.simulation = createSimulation(seed);
    }

    /**
     * Запускает цикл чтения команд до {@code quit}.
     */
    public void run() {
        out.println("Экосистема на решётке. Зерно: " + initialSeed
                + ". Введите help для списка команд.");
        boolean running = true;
        while (running) {
            out.print("> ");
            out.flush();
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            try {
                switch (parts[0].toLowerCase(Locale.ROOT)) {
                    case "help" -> printHelp();
                    case "grid" -> printGrid();
                    case "step" -> step(parts.length > 1 ? Integer.parseInt(parts[1]) : 1, true);
                    case "run" -> step(parts.length > 1 ? Integer.parseInt(parts[1]) : 10, false);
                    case "stats" -> out.println(renderer.renderStats(simulation.snapshotStats()));
                    case "history" -> out.println(renderer.renderHistory(simulation.history()));
                    case "place" -> place(parts);
                    case "move" -> move(parts);
                    case "seed" -> restart(parts);
                    case "config" -> out.println(simulation.config());
                    case "quit", "exit" -> running = false;
                    default -> out.println("Неизвестная команда: " + parts[0] + ". Введите help.");
                }
            } catch (InvalidMoveException | IllegalArgumentException e) {
                out.println("Ошибка: " + e.getMessage());
            }
        }
    }

    private Simulation createSimulation(long seed) {
        Simulation created = new Simulation(seed, config);
        created.populateRandom(initialHerbivores, initialPredators);
        return created;
    }

    private void printHelp() {
        out.println("""
                Команды:
                  help                — эта справка
                  grid                — показать решётку
                  step [n]            — пересчитать n поколений с журналом (по умолчанию 1)
                  run [n]             — пересчитать n поколений без журнала каждого шага
                  stats               — текущая статистика
                  history             — таблица численности по поколениям
                  place h|p x y [en]  — поставить травоядное (h) или хищника (p) с энергией en
                  move id dx dy       — сдвинуть существо вручную
                  seed n              — перезапустить симуляцию с новым зерном
                  config              — параметры симуляции
                  quit                — выход""");
    }

    private void printGrid() {
        out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        out.println(renderer.renderLegend());
    }

    private void step(int count, boolean withLog) {
        if (count <= 0) {
            throw new IllegalArgumentException("Число поколений должно быть положительным");
        }
        for (int i = 0; i < count; i++) {
            GenerationResult result = simulation.step();
            if (withLog) {
                out.println();
                out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
                out.println(renderer.renderEvents(result.events()));
            }
            out.println(renderer.renderStats(result.stats()));
        }
    }

    private void place(String[] parts) {
        if (parts.length < 4) {
            throw new IllegalArgumentException("Формат: place h|p x y [энергия]");
        }
        Species species = switch (parts[1].toLowerCase(Locale.ROOT)) {
            case "h", "herbivore" -> Species.HERBIVORE;
            case "p", "predator" -> Species.PREDATOR;
            default -> throw new IllegalArgumentException("Вид должен быть h или p");
        };
        Position position = new Position(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        int energy = parts.length > 4
                ? Integer.parseInt(parts[4])
                : simulation.config().initialEnergy(species);
        int id = simulation.placeCreature(species, position, energy, 0);
        out.println("Размещено существо #" + id + " в " + position);
    }

    private void move(String[] parts) {
        if (parts.length != 4) {
            throw new IllegalArgumentException("Формат: move id dx dy");
        }
        simulation.moveCreature(Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        Creature creature = simulation.creature(Integer.parseInt(parts[1])).orElseThrow();
        out.println("Существо #" + creature.id() + " теперь в " + creature.position());
    }

    private void restart(String[] parts) {
        if (parts.length != 2) {
            throw new IllegalArgumentException("Формат: seed n");
        }
        long seed = Long.parseLong(parts[1]);
        simulation = createSimulation(seed);
        out.println("Симуляция перезапущена с зерном " + seed);
        out.println("Существ на решётке: " + simulation.creatures().size());
    }
}
