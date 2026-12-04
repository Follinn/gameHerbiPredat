package ru.unik.oop.ecosystem.cli;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.Event;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Grid;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.SimulationConfig;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Слой вывода: превращает состояние модели и события в понятный текст.
 *
 * <p>Класс только читает модель и ничего в ней не меняет. Вся печать
 * консольного приложения проходит через него. Поддерживается цветной вывод
 * через ANSI-последовательности; его можно отключить.</p>
 */
public final class ConsoleRenderer {

    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";
    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String CYAN = "\u001B[36m";
    private static final String BLUE = "\u001B[34m";

    private static final String[] SPARK = {"▁", "▂", "▃", "▄", "▅", "▆", "▇", "█"};

    private final boolean color;

    /**
     * Создаёт рендерер с цветным выводом.
     */
    public ConsoleRenderer() {
        this(true);
    }

    /**
     * @param color {@code true}, если нужен цветной вывод
     */
    public ConsoleRenderer(boolean color) {
        this.color = color;
    }

    /**
     * Рисует решётку: растительность оттенками зелёного, существа буквами.
     *
     * @param grid      решётка
     * @param creatures живые существа
     * @return многострочное изображение решётки
     */
    public String renderGrid(Grid grid, Collection<Creature> creatures) {
        char[][] symbols = new char[grid.height()][grid.width()];
        int[][] levels = new int[grid.height()][grid.width()];
        boolean[][] water = new boolean[grid.height()][grid.width()];
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                water[y][x] = grid.isWater(position);
                int level = grid.vegetationAt(position);
                levels[y][x] = level;
                symbols[y][x] = water[y][x] ? '~' : vegetationSymbol(level);
            }
        }
        for (Creature creature : creatures) {
            Position position = creature.position();
            symbols[position.y()][position.x()] =
                    creature.species() == Species.HERBIVORE ? 'H' : 'P';
        }

        StringBuilder builder = new StringBuilder();
        if (grid.width() > 10) {
            builder.append("     ");
            for (int x = 0; x < grid.width(); x++) {
                builder.append(x % 10 == 0 ? String.valueOf((x / 10) % 10) : " ").append(' ');
            }
            builder.append(System.lineSeparator());
        }
        builder.append("     ");
        for (int x = 0; x < grid.width(); x++) {
            builder.append(x % 10).append(' ');
        }
        builder.append(System.lineSeparator());
        for (int y = 0; y < grid.height(); y++) {
            builder.append(String.format(Locale.ROOT, "%3d  ", y));
            for (int x = 0; x < grid.width(); x++) {
                char symbol = symbols[y][x];
                if (symbol == 'H') {
                    builder.append(paint(BOLD + GREEN, "H")).append(' ');
                } else if (symbol == 'P') {
                    builder.append(paint(BOLD + RED, "P")).append(' ');
                } else if (water[y][x]) {
                    builder.append(paint(BLUE, "~")).append(' ');
                } else {
                    builder.append(paint(vegetationColor(levels[y][x]), String.valueOf(symbol)))
                            .append(' ');
                }
            }
            builder.append(System.lineSeparator());
        }
        return builder.toString().stripTrailing();
    }

    /**
     * @return подпись к изображению решётки
     */
    public String renderLegend() {
        return "H — " + paint(BOLD + GREEN, "травоядное")
                + ", P — " + paint(BOLD + RED, "хищник")
                + ", " + paint(BLUE, "~") + " вода"
                + ", " + paint(DIM, "·") + " пусто"
                + ", " + paint(GREEN, "░") + " мало травы"
                + ", " + paint(GREEN, "▒") + " трава"
                + ", " + paint(BOLD + GREEN, "█") + " много травы";
    }

    /**
     * Шапка поколения с численностью, приростом и долей растительности.
     *
     * @param current  статистика текущего поколения
     * @param previous статистика предыдущего поколения или {@code null}
     * @param config   конфигурация для расчёта доли растительности
     * @return многострочная панель
     */
    public String renderStatsPanel(GenerationStats current, GenerationStats previous,
                                   SimulationConfig config) {
        String top = "┌─ Поколение " + current.generation() + " ";
        String bottom = "└";
        int width = 62;
        top = top + "─".repeat(Math.max(0, width - top.length()));
        bottom = bottom + "─".repeat(width - 1);
        StringBuilder builder = new StringBuilder();
        builder.append(paint(DIM, top)).append(System.lineSeparator());
        builder.append("│ Травоядные ").append(paint(BOLD + GREEN, String.valueOf(current.herbivores())))
                .append(delta(current.herbivores(), previous == null ? null : previous.herbivores()))
                .append("    Хищники ").append(paint(BOLD + RED, String.valueOf(current.predators())))
                .append(delta(current.predators(), previous == null ? null : previous.predators()))
                .append("    Трава ").append(current.vegetation())
                .append(paint(DIM, " (" + vegetationPercent(current, config) + "%)"))
                .append(System.lineSeparator());
        builder.append("│ За поколение: родилось ").append(current.births())
                .append(", погибло ").append(current.deaths())
                .append("    Средняя энергия: H ")
                .append(String.format(Locale.ROOT, "%.1f", current.herbivoreEnergy()))
                .append(", P ")
                .append(String.format(Locale.ROOT, "%.1f", current.predatorEnergy()))
                .append(System.lineSeparator());
        builder.append(paint(DIM, bottom));
        return builder.toString();
    }

    /**
     * Короткая сводка событий: кто охотился, кто родился, кто погиб.
     * Подробный список доступен в {@link #renderEvents(List)}.
     *
     * @param events события поколения
     * @return несколько строк с итогами
     */
    public String renderDigest(List<Event> events) {
        if (events.isEmpty()) {
            return "  " + paint(DIM, "Тишина: никто не двигался, не ел и не погиб.");
        }
        List<Event.AteCreature> hunts = new ArrayList<>();
        List<Event.Died> deaths = new ArrayList<>();
        List<Event.Born> births = new ArrayList<>();
        int plantsEaten = 0;
        int plantUnits = 0;
        int plantEnergy = 0;
        for (Event event : events) {
            if (event instanceof Event.AteCreature eaten) {
                hunts.add(eaten);
            } else if (event instanceof Event.Died died) {
                deaths.add(died);
            } else if (event instanceof Event.Born born) {
                births.add(born);
            } else if (event instanceof Event.AtePlant eaten) {
                plantsEaten++;
                plantUnits += eaten.amount();
                plantEnergy += eaten.energyGained();
            }
        }

        StringBuilder builder = new StringBuilder();
        if (!hunts.isEmpty()) {
            builder.append("  ").append(paint(RED, "Охота"))
                    .append(" (").append(hunts.size()).append("): ")
                    .append(join(hunts, 3, eaten -> "#" + eaten.predatorId() + " съел #"
                            + eaten.preyId() + " в " + eaten.cell()
                            + " (+" + eaten.energyGained() + ")"))
                    .append(System.lineSeparator());
        }
        if (plantsEaten > 0) {
            builder.append("  ").append(paint(GREEN, "Питание"))
                    .append(": ").append(plantsEaten).append(" травоядных съели ")
                    .append(plantUnits).append(" ед. травы, получили ")
                    .append(plantEnergy).append(" энергии")
                    .append(System.lineSeparator());
        }
        if (!births.isEmpty()) {
            builder.append("  ").append(paint(CYAN, "Потомство"))
                    .append(" (").append(births.size()).append("): ")
                    .append(join(births, 4, born -> "#" + born.childId() + " в " + born.cell()))
                    .append(System.lineSeparator());
        }
        if (!deaths.isEmpty()) {
            builder.append("  ").append(paint(YELLOW, "Гибель"))
                    .append(" (").append(deaths.size()).append("): ")
                    .append(join(deaths, 4, died -> "#" + died.creatureId() + " ("
                            + speciesShort(died.species()) + ", " + deathCause(died.cause()) + ")"))
                    .append(System.lineSeparator());
        }
        return builder.toString().stripTrailing();
    }

    /**
     * Полный список событий поколения, по одному в строке.
     *
     * @param events события
     * @return подробный журнал
     */
    public String renderEvents(List<Event> events) {
        if (events.isEmpty()) {
            return "События: нет";
        }
        StringBuilder builder = new StringBuilder("Подробный журнал:");
        for (Event event : events) {
            builder.append(System.lineSeparator()).append("  ").append(describe(event));
        }
        return builder.toString();
    }

    /**
     * Форматирует статистику одного поколения одной строкой.
     *
     * @param stats статистика
     * @return одна строка
     */
    public String renderStats(GenerationStats stats) {
        return String.format(Locale.ROOT,
                "Поколение %d: травоядные=%d, хищники=%d, растительность=%d, "
                        + "средняя энергия H=%.1f P=%.1f, рождения=%d, смерти=%d",
                stats.generation(), stats.herbivores(), stats.predators(), stats.vegetation(),
                stats.herbivoreEnergy(), stats.predatorEnergy(), stats.births(), stats.deaths());
    }

    /**
     * Таблица численности по поколениям.
     *
     * @param history история поколений
     * @return таблица с заголовком
     */
    public String renderHistory(List<GenerationStats> history) {
        if (history.isEmpty()) {
            return "История пуста: ещё не пересчитано ни одного поколения.";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.ROOT, "%5s %10s %9s %12s %7s %8s%n",
                "пок.", "травояд.", "хищники", "трава", "рожд.", "смертей"));
        for (GenerationStats stats : history) {
            builder.append(String.format(Locale.ROOT, "%5d %10d %9d %12d %7d %8d%n",
                    stats.generation(), stats.herbivores(), stats.predators(),
                    stats.vegetation(), stats.births(), stats.deaths()));
        }
        return builder.toString().stripTrailing();
    }

    /**
     * Компактный график численности видов по поколениям.
     *
     * @param history история поколений
     * @return две строки со «свечами» и текущими значениями
     */
    public String renderChart(List<GenerationStats> history) {
        if (history.isEmpty()) {
            return "График появится после первого поколения.";
        }
        String herbivores = sparkline(history, true);
        String predators = sparkline(history, false);
        GenerationStats last = history.get(history.size() - 1);
        return "Численность по поколениям (1–" + last.generation() + ")" + System.lineSeparator()
                + "  травоядные " + paint(GREEN, herbivores) + "  " + last.herbivores()
                + System.lineSeparator()
                + "  хищники    " + paint(RED, predators) + "  " + last.predators();
    }

    private String sparkline(List<GenerationStats> history, boolean herbivores) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (GenerationStats stats : history) {
            int value = herbivores ? stats.herbivores() : stats.predators();
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        StringBuilder builder = new StringBuilder();
        for (GenerationStats stats : history) {
            int value = herbivores ? stats.herbivores() : stats.predators();
            int index = max == min ? 0 : (value - min) * (SPARK.length - 1) / (max - min);
            builder.append(SPARK[index]);
        }
        return builder.toString();
    }

    private int vegetationPercent(GenerationStats stats, SimulationConfig config) {
        int capacity = config.width() * config.height() * config.maxVegetation();
        if (capacity == 0) {
            return 0;
        }
        return (int) Math.round(stats.vegetation() * 100.0 / capacity);
    }

    private String delta(int current, Integer previous) {
        if (previous == null) {
            return paint(DIM, "  старт");
        }
        int difference = current - previous;
        if (difference > 0) {
            return " " + paint(GREEN, "▲" + difference);
        }
        if (difference < 0) {
            return " " + paint(RED, "▼" + (-difference));
        }
        return " " + paint(DIM, "=");
    }

    private <T> String join(List<T> items, int limit, Function<T, String> mapper) {
        StringBuilder builder = new StringBuilder();
        int shown = Math.min(items.size(), limit);
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(mapper.apply(items.get(i)));
        }
        if (items.size() > shown) {
            builder.append(paint(DIM, " и ещё " + (items.size() - shown)));
        }
        return builder.toString();
    }

    private String describe(Event event) {
        if (event instanceof Event.Moved moved) {
            return String.format(Locale.ROOT, "#%d %s %s -> %s",
                    moved.creatureId(), speciesName(moved.species()), moved.from(), moved.to());
        }
        if (event instanceof Event.AtePlant eaten) {
            return String.format(Locale.ROOT, "#%d съело растительность в %s: %d ед., +%d энергии",
                    eaten.herbivoreId(), eaten.cell(), eaten.amount(), eaten.energyGained());
        }
        if (event instanceof Event.AteCreature eaten) {
            return String.format(Locale.ROOT, "#%d съел травоядное #%d в %s: +%d энергии",
                    eaten.predatorId(), eaten.preyId(), eaten.cell(), eaten.energyGained());
        }
        if (event instanceof Event.Born born) {
            return String.format(Locale.ROOT, "#%d оставил потомка #%d (%s) в %s",
                    born.parentId(), born.childId(), speciesName(born.species()), born.cell());
        }
        if (event instanceof Event.Died died) {
            return String.format(Locale.ROOT, "#%d %s погиб в %s: %s",
                    died.creatureId(), speciesName(died.species()), died.cell(),
                    deathCause(died.cause()));
        }
        return event.toString();
    }

    private String speciesName(Species species) {
        return species == Species.HERBIVORE ? "травоядное" : "хищник";
    }

    private String speciesShort(Species species) {
        return species == Species.HERBIVORE ? "H" : "P";
    }

    private String deathCause(Event.DeathCause cause) {
        return switch (cause) {
            case STARVATION -> "голод";
            case OLD_AGE -> "старость";
            case CROWDED -> "давка";
        };
    }

    private char vegetationSymbol(int level) {
        if (level <= 0) {
            return '·';
        }
        if (level <= 3) {
            return '░';
        }
        if (level <= 6) {
            return '▒';
        }
        return '█';
    }

    private String vegetationColor(int level) {
        if (level <= 0) {
            return DIM;
        }
        if (level <= 6) {
            return GREEN;
        }
        return BOLD + GREEN;
    }

    private String paint(String code, String text) {
        return color ? code + text + RESET : text;
    }
}
