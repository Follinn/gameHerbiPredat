package ru.unik.oop.ecosystem.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.GenerationResult;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.InvalidMoveException;
import ru.unik.oop.ecosystem.model.MapPreset;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Консольное приложение: человек управляет симуляцией командами,
 * а существа действуют по правилам модели при пересчёте поколения.
 *
 * <p>Ошибки модели перехватываются и печатаются; состояние при этом
 * не меняется.</p>
 */
public final class ConsoleApp {

    private SimulationConfig config;
    private final double herbivoreDensity;
    private final double predatorDensity;
    private final Scanner scanner;
    private final PrintStream out;
    private final ConsoleRenderer renderer;
    private Simulation simulation;
    private MapSpec mapSpec;
    private long seed;
    private GenerationStats baseline;

    /**
     * @param config        параметры симуляции
     * @param seed          зерно генератора
     * @param herbivores    стартовое число травоядных
     * @param predators     стартовое число хищников
     * @param mapSpec       параметры карты
     * @param in            поток команд
     * @param out           поток вывода
     * @param color         цветной вывод
     */
    public ConsoleApp(SimulationConfig config, long seed, int herbivores, int predators,
                      MapSpec mapSpec, InputStream in, PrintStream out, boolean color) {
        this.config = config;
        this.seed = seed;
        int area = config.width() * config.height();
        this.herbivoreDensity = (double) herbivores / area;
        this.predatorDensity = (double) predators / area;
        this.mapSpec = mapSpec;
        this.scanner = new Scanner(in, "UTF-8");
        this.out = out;
        this.renderer = new ConsoleRenderer(color);
        restart(seed);
    }

    /**
     * Запускает цикл команд до {@code quit}.
     */
    public void run() {
        welcome();
        boolean running = true;
        while (running) {
            out.print("экосистема> ");
            out.flush();
            if (!scanner.hasNextLine()) {
                out.println();
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            try {
                running = execute(parts);
            } catch (InvalidMoveException | IllegalArgumentException e) {
                out.println("Не получилось: " + e.getMessage());
            }
        }
        out.println("Конец. Поколений пересчитано: " + simulation.generation() + ".");
    }

    /** Выполняет одну команду; возвращает {@code false} для выхода. */
    private boolean execute(String[] parts) {
        switch (parts[0].toLowerCase(Locale.ROOT)) {
            case "help", "?" -> printHelp();
            case "grid", "g" -> printGrid();
            case "next", "n", "step" -> advance(number(parts, 1, 1), true);
            case "run" -> advance(number(parts, 1, 20), false);
            case "play" -> play(number(parts, 1, 40), number(parts, 2, 120));
            case "record" -> record(parts);
            case "stats", "s" -> printPanel();
            case "chart" -> out.println(renderer.renderChart(simulation.history()));
            case "history" -> out.println(renderer.renderHistory(simulation.history()));
            case "map" -> printMap();
            case "newmap" -> newMap(parts);
            case "mapsize", "size" -> mapSize(parts);
            case "place" -> place(parts);
            case "move" -> move(parts);
            case "who" -> who(parts);
            case "seed" -> restart(number(parts, 1, 0));
            case "quit", "exit", "q" -> {
                return false;
            }
            default -> out.println("Не знаю команду «" + parts[0] + "». Введите help.");
        }
        return true;
    }

    private void welcome() {
        out.println("ЭКОСИСТЕМА НА РЕШЁТКЕ");
        out.println("Травоядные (H) едят траву, хищники (P) едят травоядных.");
        out.println("Поколение считается целиком: сначала все решают, потом всё меняется.");
        out.println("Решётка " + config.width() + "×" + config.height()
                + ", карта: " + mapSpec + ", зерно " + seed + ".");
        out.println("Плотность: " + String.format(Locale.ROOT, "%.2f", herbivoreDensity * 100)
                + "% клеток травоядными, " + String.format(Locale.ROOT, "%.2f", predatorDensity * 100)
                + "% хищниками — сохраняется при смене размера.");
        out.println();
        out.println("next — поколение, run 20 — двадцать, play 40 — анимация, help — всё.");
        out.println();
        printPanel();
        out.println();
        printGrid();
    }

    private void printHelp() {
        out.println("""
                Команды:
                  next [n]            пересчитать n поколений с разбором событий
                  run [n]             быстро прогнать n поколений
                  play [n] [мс]       анимация: n поколений с паузой между кадрами
                  record файл [n]     записать анимацию в GIF
                  grid                показать решётку
                  stats               численность, прирост и энергия
                  chart               график численности по поколениям
                  history             таблица по поколениям
                  map                 карта: рельеф, вода, параметры
                  newmap [рельеф] [трава] [вода] [масштаб] [зерно]
                                      новая карта, например: newmap islands 0.7 0.4 4
                  mapsize [высота] [ширина]
                                      новый размер решётки, например: mapsize 20 40
                  place h|p x y [эн]  поставить травоядное (h) или хищника (p)
                  move id dx dy       сдвинуть существо
                  who id              карточка существа
                  seed n              новая партия с другим зерном
                  quit                выход

                Рельефы: meadow (луг), patches (пятна), islands (острова),
                         river (река), lakes (озёра). Русские названия тоже работают.""");
    }

    private void printGrid() {
        out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        out.println(renderer.renderLegend());
    }

    private void printPanel() {
        GenerationStats current = simulation.snapshotStats();
        List<GenerationStats> history = simulation.history();
        GenerationStats previous = history.isEmpty() ? baseline : history.get(history.size() - 1);
        if (previous != null && previous.generation() == current.generation()) {
            previous = history.size() > 1 ? history.get(history.size() - 2) : baseline;
        }
        out.println(renderer.renderPanel(current, previous, config));
    }

    private void advance(int count, boolean verbose) {
        for (int i = 1; i <= count; i++) {
            GenerationResult result = simulation.step();
            boolean report = verbose || i == count;
            if (!report) {
                continue;
            }
            List<GenerationStats> history = simulation.history();
            GenerationStats previous = history.size() > 1
                    ? history.get(history.size() - 2)
                    : baseline;
            out.println();
            out.println(renderer.renderPanel(result.stats(), previous, config));
            out.println(renderer.renderDigest(result.events()));
        }
        out.println();
        printGrid();
        if (!verbose) {
            out.println(renderer.renderChart(simulation.history()));
        }
    }

    private void play(int count, long pause) {
        for (int i = 0; i < count; i++) {
            GenerationResult result = simulation.step();
            out.print("\u001B[H\u001B[2J");
            out.println(renderer.renderPanel(result.stats(), previousStats(), config));
            out.println(renderer.renderDigest(result.events()));
            out.println();
            printGrid();
            out.flush();
            try {
                Thread.sleep(pause);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void record(String[] parts) {
        if (parts.length < 2) {
            throw new IllegalArgumentException("Формат: record файл.gif [поколений]");
        }
        int count = number(parts, 2, 100);
        try {
            AnimationExporter.Result result = AnimationExporter.export(simulation, count,
                    10, 6, Path.of(parts[1]));
            out.printf(Locale.ROOT, "Записано: %s — %d кадров, %d×%d%n",
                    result.file(), result.frames(), result.width(), result.height());
        } catch (IOException e) {
            throw new IllegalArgumentException("не удалось записать файл: " + e.getMessage());
        }
    }

    private void mapSize(String[] parts) {
        if (parts.length == 1) {
            out.println("Размер решётки: " + config.width() + "×" + config.height()
                    + " (ширина×высота). Изменить: mapsize 20 40 — высота 20, ширина 40.");
            return;
        }
        if (parts.length != 3) {
            throw new IllegalArgumentException("Формат: mapsize высота ширина. "
                    + "Например: mapsize 20 40 — 20 строк и 40 столбцов");
        }
        int height = Integer.parseInt(parts[1]);
        int width = Integer.parseInt(parts[2]);
        config = config.withSize(width, height);
        restart(seed);
        GenerationStats stats = simulation.snapshotStats();
        out.println("Новый размер решётки: " + config.width() + "×" + config.height()
                + ". Размещено: травоядных " + stats.herbivores()
                + ", хищников " + stats.predators() + ".");
        out.println();
        printGrid();
    }

    private void printMap() {
        out.println("Карта: " + mapSpec + ", зерно " + seed + ", воды "
                + simulation.grid().waterCells() + " клеток.");
        out.println();
        printGrid();
    }

    private void newMap(String[] parts) {
        MapSpec spec = mapSpec;
        if (parts.length > 1) {
            spec = spec.withPreset(MapPreset.byName(parts[1]));
        }
        if (parts.length > 2) {
            spec = spec.withDensity(decimal(parts[2]));
        }
        if (parts.length > 3) {
            spec = spec.withWater(decimal(parts[3]));
        }
        if (parts.length > 4) {
            spec = spec.withScale(Integer.parseInt(parts[4]));
        }
        if (parts.length > 5) {
            seed = Long.parseLong(parts[5]);
        }
        mapSpec = spec;
        restart(seed);
        GenerationStats stats = simulation.snapshotStats();
        out.println("Новая карта: " + mapSpec + ", зерно " + seed + ".");
        out.println("Размещено: травоядных " + stats.herbivores()
                + ", хищников " + stats.predators()
                + ". Воды: " + simulation.grid().waterCells() + " клеток.");
        out.println();
        printGrid();
    }

    private void place(String[] parts) {
        if (parts.length < 4) {
            throw new IllegalArgumentException("Формат: place h|p x y [энергия]");
        }
        Species species = parts[1].equalsIgnoreCase("p") || parts[1].equalsIgnoreCase("хищник")
                ? Species.PREDATOR
                : Species.HERBIVORE;
        Position position = new Position(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        int energy = parts.length > 4
                ? Integer.parseInt(parts[4])
                : config.rules(species).startEnergy();
        int id = simulation.placeCreature(species, position, energy, 0);
        out.println("Готово: #" + id + " " + species.title() + " в " + position + ".");
    }

    private void move(String[] parts) {
        if (parts.length != 4) {
            throw new IllegalArgumentException("Формат: move id dx dy");
        }
        int id = Integer.parseInt(parts[1]);
        simulation.moveCreature(id, Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        out.println("Готово: #" + id + " теперь в " + simulation.creature(id).orElseThrow()
                .position() + ".");
    }

    private void who(String[] parts) {
        if (parts.length != 2) {
            throw new IllegalArgumentException("Формат: who id");
        }
        int id = Integer.parseInt(parts[1]);
        Creature creature = simulation.creature(id)
                .orElseThrow(() -> new IllegalArgumentException("существа #" + id + " нет"));
        out.println(creature + ", максимум энергии " + config.rules(creature.species()).maxEnergy());
    }

    private void restart(long newSeed) {
        seed = newSeed;
        simulation = new Simulation(seed, config, mapSpec);
        int land = config.width() * config.height() - simulation.grid().waterCells();
        int herbivores = population(herbivoreDensity, land);
        int predators = population(predatorDensity, land);
        while (herbivores + predators > land && predators > 0) {
            predators--;
        }
        while (herbivores + predators > land && herbivores > 0) {
            herbivores--;
        }
        simulation.populateRandom(herbivores, predators);
        baseline = simulation.snapshotStats();
    }

    /** Численность вида для участка суши: плотность × площадь, но не меньше одного. */
    private static int population(double density, int land) {
        if (density <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(density * land));
    }

    private GenerationStats previousStats() {
        List<GenerationStats> history = simulation.history();
        return history.size() > 1 ? history.get(history.size() - 2) : baseline;
    }

    private int number(String[] parts, int index, int fallback) {
        return parts.length > index ? Integer.parseInt(parts[index]) : fallback;
    }

    private double decimal(String text) {
        return Double.parseDouble(text.replace(',', '.'));
    }
}
