package ru.unik.oop.ecosystem.cli;

import java.io.InputStream;
import java.io.PrintStream;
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
import ru.unik.oop.ecosystem.model.UnknownCreatureException;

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
    private final ConsoleRenderer renderer;
    private Simulation simulation;
    private GenerationResult lastResult;
    private GenerationStats baseline;
    private MapSpec mapSpec;
    private long seed;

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
        this(config, seed, initialHerbivores, initialPredators, in, out, true, null);
    }

    /**
     * @param config            конфигурация симуляции
     * @param seed              зерно генератора
     * @param initialHerbivores начальная численность травоядных
     * @param initialPredators  начальная численность хищников
     * @param in                поток ввода команд
     * @param out               поток вывода
     * @param color             {@code true}, если нужен цветной вывод
     */
    public ConsoleApp(SimulationConfig config, long seed, int initialHerbivores,
                      int initialPredators, InputStream in, PrintStream out, boolean color) {
        this(config, seed, initialHerbivores, initialPredators, in, out, color, null);
    }

    /**
     * @param config            конфигурация симуляции
     * @param seed              зерно генератора
     * @param initialHerbivores начальная численность травоядных
     * @param initialPredators  начальная численность хищников
     * @param in                поток ввода команд
     * @param out               поток вывода
     * @param color             {@code true}, если нужен цветной вывод
     * @param mapSpec           параметры карты или {@code null} для ровной карты
     */
    public ConsoleApp(SimulationConfig config, long seed, int initialHerbivores,
                      int initialPredators, InputStream in, PrintStream out, boolean color,
                      MapSpec mapSpec) {
        this.config = config;
        this.initialSeed = seed;
        this.seed = seed;
        this.initialHerbivores = initialHerbivores;
        this.initialPredators = initialPredators;
        this.scanner = new Scanner(in, "UTF-8");
        this.out = out;
        this.renderer = new ConsoleRenderer(color);
        this.mapSpec = mapSpec;
        this.simulation = createSimulation(seed);
        this.baseline = simulation.snapshotStats();
    }

    /**
     * Запускает цикл чтения команд до {@code quit}.
     */
    public void run() {
        printWelcome();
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
                switch (parts[0].toLowerCase(Locale.ROOT)) {
                    case "help", "?" -> printHelp();
                    case "grid", "g" -> printGrid();
                    case "next", "n", "step" ->
                            advance(parts.length > 1 ? Integer.parseInt(parts[1]) : 1, true);
                    case "run" -> advance(parts.length > 1 ? Integer.parseInt(parts[1]) : 10, false);
                    case "play", "watch" -> play(parts);
                    case "record" -> record(parts);
                    case "stats", "s" -> printPanel();
                    case "history" -> out.println(renderer.renderHistory(simulation.history()));
                    case "chart" -> out.println(renderer.renderChart(simulation.history()));
                    case "log" -> printLog();
                    case "who" -> who(parts);
                    case "place" -> place(parts);
                    case "move" -> move(parts);
                    case "seed" -> restart(parts);
                    case "map" -> printMap();
                    case "newmap" -> newMap(parts);
                    case "presets" -> printPresets();
                    case "config" -> printConfig();
                    case "quit", "exit", "q" -> running = false;
                    default -> out.println("Не знаю команду «" + parts[0]
                            + "». Введите help — там список команд.");
                }
            } catch (InvalidMoveException | UnknownCreatureException
                     | IllegalArgumentException e) {
                out.println("Не получилось: " + e.getMessage());
            }
        }
        out.println("Симуляция завершена. Поколений пересчитано: " + simulation.generation() + ".");
    }

    private Simulation createSimulation(long seed) {
        Simulation created = new Simulation(seed, config, mapSpec);
        created.populateRandom(initialHerbivores, initialPredators);
        return created;
    }

    private void printWelcome() {
        out.println("╔══════════════════════════════════════════════════════════╗");
        out.println("║  ЭКОСИСТЕМА НА РЕШЁТКЕ                                   ║");
        out.println("╚══════════════════════════════════════════════════════════╝");
        out.println("Травоядные (H) едят траву и размножаются, хищники (P) едят травоядных.");
        out.println("Каждое поколение считается целиком: сначала все решают, потом всё меняется.");
        out.println("Решётка " + config.width() + "×" + config.height()
                + ", зерно " + initialSeed + ". Одинаковое зерно — одинаковая партия.");
        out.println();
        out.println("Введите next — одно поколение, run 20 — сразу двадцать, "
                + "play 40 — анимация, help — все команды.");
        out.println();
        printPanel();
        out.println();
        printGrid();
    }

    private void printHelp() {
        out.println("""
                Что можно делать:
                  next [n] / step [n]  следующее поколение (или n подряд) с разбором событий
                  run [n]              быстро прогнать n поколений, показать только итог
                  play [n] [мс]        анимация: n поколений в реальном времени (пауза по умолчанию 120 мс)
                  record файл [n]      записать анимацию партии в GIF
                  grid                 показать решётку
                  map                  карта: рельеф, вода, параметры
                  newmap [рельеф] [трава 0..1] [вода 0..1] [масштаб] [зерно]
                                       сгенерировать новую карту
                  presets              список рельефов
                  stats                численность и энергия сейчас
                  chart                график численности по поколениям
                  history              полная таблица по поколениям
                  log                  подробный журнал последнего поколения
                  who id               карточка существа: вид, клетка, энергия, возраст
                  place h|p x y [эн]   поставить травоядное (h) или хищника (p)
                  move id dx dy        сдвинуть существо вручную
                  seed n               перезапустить с другим зерном
                  config               параметры правил
                  quit                 выход

                Подсказки: h — травоядное, p — хищник. Координаты: x — столбец, y — строка.
                Пример: place p 5 5 60 — хищник с энергией 60 в клетку (5,5).""");
    }

    private void printGrid() {
        out.println(renderer.renderGrid(simulation.grid(), simulation.creatures()));
        out.println(renderer.renderLegend());
    }

    private void printPanel() {
        List<GenerationStats> history = simulation.history();
        GenerationStats current = !history.isEmpty()
                && history.get(history.size() - 1).generation() == simulation.generation()
                ? history.get(history.size() - 1)
                : simulation.snapshotStats();
        GenerationStats previous = null;
        if (!history.isEmpty()) {
            if (history.get(history.size() - 1).generation() == current.generation()) {
                previous = history.size() > 1 ? history.get(history.size() - 2) : baseline;
            } else {
                previous = history.get(history.size() - 1);
            }
        }
        out.println(renderer.renderStatsPanel(current, previous, config));
    }

    private void advance(int count, boolean verbose) {
        if (count <= 0) {
            throw new IllegalArgumentException("Число поколений должно быть положительным");
        }
        int reportEvery = Math.max(1, count / 5);
        for (int i = 1; i <= count; i++) {
            GenerationResult result = simulation.step();
            lastResult = result;
            boolean report = verbose || i == count || i % reportEvery == 0;
            if (!report) {
                continue;
            }
            List<GenerationStats> history = simulation.history();
            GenerationStats previous = history.size() > 1
                    ? history.get(history.size() - 2)
                    : baseline;
            out.println();
            out.println(renderer.renderStatsPanel(result.stats(), previous, config));
            out.println("Что произошло:");
            out.println(renderer.renderDigest(result.events()));
        }
        out.println();
        printGrid();
        if (verbose && count == 1) {
            out.println("Дальше: next — ещё поколение, run 20 — быстрый прогон, "
                    + "chart — динамика, log — журнал.");
        } else {
            out.println(renderer.renderChart(simulation.history()));
            out.println("Подробный журнал последнего поколения: log. "
                    + "Динамика по поколениям: history.");
        }
    }

    private void play(String[] parts) {
        int count = parts.length > 1 ? Integer.parseInt(parts[1]) : 40;
        long pause = parts.length > 2 ? Long.parseLong(parts[2]) : 120;
        if (count <= 0) {
            throw new IllegalArgumentException("Число поколений должно быть положительным");
        }
        if (pause < 0) {
            throw new IllegalArgumentException("Пауза не может быть отрицательной");
        }
        out.print("\u001B[?25l");
        out.flush();
        try {
            for (int i = 0; i < count; i++) {
                GenerationResult result = simulation.step();
                lastResult = result;
                List<GenerationStats> history = simulation.history();
                GenerationStats previous = history.size() > 1
                        ? history.get(history.size() - 2)
                        : baseline;
                StringBuilder frame = new StringBuilder();
                frame.append(renderer.renderStatsPanel(result.stats(), previous, config))
                        .append(System.lineSeparator())
                        .append("Что произошло:")
                        .append(System.lineSeparator())
                        .append(renderer.renderDigest(result.events()))
                        .append(System.lineSeparator())
                        .append(renderer.renderGrid(simulation.grid(), simulation.creatures()));
                out.print("\u001B[H\u001B[2J");
                out.print(frame);
                out.flush();
                Thread.sleep(pause);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            out.print("\u001B[?25h");
            out.flush();
        }
        out.println();
        out.println("Анимация остановлена на поколении " + simulation.generation()
                + ". Дальше: play 40 60 — быстрее, record файл.gif — записать в видео.");
    }

    private void record(String[] parts) {
        if (parts.length < 2) {
            throw new IllegalArgumentException("Формат: record файл.gif [поколений]. "
                    + "Например: record out.gif 120");
        }
        java.nio.file.Path file = java.nio.file.Path.of(parts[1]);
        int count = parts.length > 2 ? Integer.parseInt(parts[2]) : 100;
        try {
            AnimationExporter.Result result = AnimationExporter.export(
                    simulation, count, 10, 8, file);
            out.printf(Locale.ROOT, "Записано: %s — %d кадров, %d×%d, %.1f с%n",
                    result.file(), result.frames(), result.width(), result.height(),
                    result.seconds());
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("не удалось записать файл: " + e.getMessage());
        }
    }

    private void printLog() {
        if (lastResult == null) {
            out.println("Пока не пересчитано ни одного поколения — журнала нет. Введите next.");
            return;
        }
        out.println("Поколение " + lastResult.generation() + ":");
        out.println(renderer.renderEvents(lastResult.events()));
    }

    private void who(String[] parts) {
        if (parts.length != 2) {
            throw new IllegalArgumentException("Формат: who id. Например: who 12");
        }
        int id = Integer.parseInt(parts[1]);
        Creature creature = simulation.creature(id).orElseThrow(
                () -> new IllegalArgumentException("существа #" + id + " нет на решётке"));
        out.println("#" + creature.id()
                + (creature.species() == Species.HERBIVORE ? " травоядное" : " хищник")
                + " в " + creature.position()
                + ", энергия " + creature.energy() + "/" + config.maxEnergy(creature.species())
                + ", возраст " + creature.age() + "/" + config.maxAge(creature.species()));
    }

    private void place(String[] parts) {
        if (parts.length < 4) {
            throw new IllegalArgumentException("Формат: place h|p x y [энергия]. "
                    + "Например: place h 3 4 25");
        }
        Species species = switch (parts[1].toLowerCase(Locale.ROOT)) {
            case "h", "herbivore", "травоядное" -> Species.HERBIVORE;
            case "p", "predator", "хищник" -> Species.PREDATOR;
            default -> throw new IllegalArgumentException("вид должен быть h (травоядное) "
                    + "или p (хищник)");
        };
        Position position = new Position(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        int energy = parts.length > 4
                ? Integer.parseInt(parts[4])
                : simulation.config().initialEnergy(species);
        int id = simulation.placeCreature(species, position, energy, 0);
        out.println("Готово: #" + id + " — "
                + (species == Species.HERBIVORE ? "травоядное" : "хищник")
                + " в " + position + " с энергией " + energy + ".");
    }

    private void move(String[] parts) {
        if (parts.length != 4) {
            throw new IllegalArgumentException("Формат: move id dx dy. "
                    + "Например: move 7 1 0 — существо #7 на клетку вправо");
        }
        int id = Integer.parseInt(parts[1]);
        simulation.moveCreature(id, Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        Creature creature = simulation.creature(id).orElseThrow();
        out.println("Готово: #" + id + " теперь в " + creature.position() + ".");
    }

    private void restart(String[] parts) {
        if (parts.length != 2) {
            throw new IllegalArgumentException("Формат: seed n. Например: seed 2024");
        }
        seed = Long.parseLong(parts[1]);
        simulation = createSimulation(seed);
        lastResult = null;
        baseline = simulation.snapshotStats();
        out.println("Новая партия с зерном " + seed + ".");
        out.println();
        printPanel();
        out.println();
        printGrid();
    }

    private void printMap() {
        if (mapSpec == null) {
            out.println("Карта не генерировалась: трава разбросана случайно, воды нет.");
            out.println("Сгенерировать карту: newmap islands 0.7 0.4 5");
        } else {
            out.println("Карта: " + mapSpec + ", зерно " + seed
                    + ", воды " + simulation.grid().waterCells() + " клеток.");
        }
        out.println();
        printGrid();
    }

    private void newMap(String[] parts) {
        MapSpec spec = mapSpec == null ? MapSpec.meadow() : mapSpec;
        if (parts.length > 1) {
            spec = spec.withPreset(MapPreset.byName(parts[1]));
        }
        if (parts.length > 2) {
            spec = spec.withDensity(Double.parseDouble(parts[2].replace(',', '.')));
        }
        if (parts.length > 3) {
            spec = spec.withWaterShare(Double.parseDouble(parts[3].replace(',', '.')));
        }
        if (parts.length > 4) {
            spec = spec.withScale(Integer.parseInt(parts[4]));
        }
        if (parts.length > 5) {
            seed = Long.parseLong(parts[5]);
        }
        mapSpec = spec;
        simulation = createSimulation(seed);
        lastResult = null;
        baseline = simulation.snapshotStats();
        out.println("Новая карта: " + spec + ", зерно " + seed + ".");
        out.println("Существ размещено: " + simulation.creatures().size()
                + ", воды " + simulation.grid().waterCells() + " клеток.");
        out.println();
        printGrid();
        out.println("Дальше: newmap <рельеф> — другой рельеф, presets — список, next — поколение.");
    }

    private void printPresets() {
        out.println("Рельефы (можно писать по-русски или по-английски в верхнем регистре):");
        for (MapPreset preset : MapPreset.values()) {
            out.printf(Locale.ROOT, "  %-9s %s — %s%n",
                    preset.name().toLowerCase(Locale.ROOT), preset.title(), preset.description());
        }
        out.println("Пример: newmap islands 0.7 0.45 5 42");
        out.println("        newmap river 0.6 0.2 4");
    }

    private void printConfig() {
        SimulationConfig c = config;
        out.printf(Locale.ROOT, """
                Решётка %d×%d, трава до %d (растёт на %d за поколение), порция %d ед.
                Травоядные: энергия %d, расход %d, зрелость %d, порог размножения %d, "
                стоимость %d, потомок %d, максимум %d, живут до %d.
                Хищники:   энергия %d, расход %d, зрелость %d, порог размножения %d, "
                стоимость %d, потомок %d, максимум %d, живут до %d.
                Добыча даёт %d%% энергии жертвы плюс %d.
                """,
                c.width(), c.height(), c.maxVegetation(), c.vegetationGrowth(), c.biteSize(),
                c.herbivoreInitialEnergy(), c.herbivoreMetabolism(), c.herbivoreMaturityAge(),
                c.herbivoreReproThreshold(), c.herbivoreReproCost(), c.herbivoreChildEnergy(),
                c.herbivoreMaxEnergy(), c.herbivoreMaxAge(),
                c.predatorInitialEnergy(), c.predatorMetabolism(), c.predatorMaturityAge(),
                c.predatorReproThreshold(), c.predatorReproCost(), c.predatorChildEnergy(),
                c.predatorMaxEnergy(), c.predatorMaxAge(),
                Math.round(c.predatorGainRatio() * 100), c.predatorBaseGain());
    }
}
