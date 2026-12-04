package ru.unik.oop.ecosystem.cli;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.Event;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Grid;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Слой вывода: превращает состояние модели в текст.
 *
 * <p>Класс только читает модель. Цветной вывод можно отключить —
 * тогда текст остаётся тем же, но без escape-последовательностей.</p>
 */
public final class ConsoleRenderer {

    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";
    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String BLUE = "\u001B[34m";
    private static final String CYAN = "\u001B[36m";
    private static final String[] SPARK = {"▁", "▂", "▃", "▄", "▅", "▆", "▇", "█"};

    private final boolean color;

    /**
     * @param color {@code true}, если нужен цветной вывод
     */
    public ConsoleRenderer(boolean color) {
        this.color = color;
    }

    /**
     * Рисует решётку: трава оттенками, вода и существа — символами.
     *
     * @param grid      решётка
     * @param creatures живые существа
     * @return многострочное изображение
     */
    public String renderGrid(Grid grid, Collection<Creature> creatures) {
        char[][] symbols = new char[grid.height()][grid.width()];
        int[][] levels = new int[grid.height()][grid.width()];
        boolean[][] water = new boolean[grid.height()][grid.width()];
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                water[y][x] = grid.isWater(position);
                levels[y][x] = grid.vegetationAt(position);
                symbols[y][x] = water[y][x] ? '~' : grassSymbol(levels[y][x]);
            }
        }
        for (Creature creature : creatures) {
            Position position = creature.position();
            symbols[position.y()][position.x()] = creature.species().symbol();
        }

        StringBuilder builder = new StringBuilder();
        if (grid.width() > 10) {
            builder.append("     ");
            for (int x = 0; x < grid.width(); x++) {
                builder.append(x % 10 == 0 ? String.valueOf(x / 10) : " ").append(' ');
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
                String paint = switch (symbol) {
                    case 'H' -> BOLD + GREEN;
                    case 'P' -> BOLD + RED;
                    case '~' -> BLUE;
                    default -> grassColor(levels[y][x]);
                };
                builder.append(paint(paint, String.valueOf(symbol))).append(' ');
            }
            builder.append(System.lineSeparator());
        }
        return builder.toString().stripTrailing();
    }

    /**
     * @return расшифровка символов решётки
     */
    public String renderLegend() {
        return "H — " + paint(BOLD + GREEN, "травоядное")
                + ", P — " + paint(BOLD + RED, "хищник")
                + ", " + paint(BLUE, "~") + " вода"
                + ", " + paint(DIM, "·") + " пусто"
                + ", " + paint(GREEN, "░▒█") + " трава";
    }

    /**
     * Панель поколения: численность, прирост, трава, рождения и смерти.
     *
     * @param current  статистика поколения
     * @param previous статистика предыдущего поколения или {@code null}
     * @param config   параметры для расчёта доли травы
     * @return многострочная панель
     */
    public String renderPanel(GenerationStats current, GenerationStats previous,
                              SimulationConfig config) {
        String title = "┌─ Поколение " + current.generation() + " ";
        String line = "─".repeat(Math.max(4, 62 - title.length()));
        StringBuilder builder = new StringBuilder();
        builder.append(paint(DIM, title + line))
                .append(System.lineSeparator());
        builder.append("│ Травоядные ")
                .append(paint(BOLD + GREEN, String.valueOf(current.herbivores())))
                .append(delta(current.herbivores(), previous == null ? null : previous.herbivores()))
                .append("   Хищники ")
                .append(paint(BOLD + RED, String.valueOf(current.predators())))
                .append(delta(current.predators(), previous == null ? null : previous.predators()))
                .append("   Трава ").append(current.vegetation())
                .append(paint(DIM, " (" + grassPercent(current, config) + "%)"))
                .append(System.lineSeparator());
        builder.append("│ Родилось ").append(current.births())
                .append(", погибло ").append(current.deaths())
                .append("   Средняя энергия: H ")
                .append(String.format(Locale.ROOT, "%.1f", current.herbivoreEnergy()))
                .append(", P ")
                .append(String.format(Locale.ROOT, "%.1f", current.predatorEnergy()))
                .append(System.lineSeparator());
        builder.append(paint(DIM, "└" + "─".repeat(61)));
        return builder.toString();
    }

    /**
     * Короткая сводка событий поколения.
     *
     * @param events события
     * @return несколько строк с итогами
     */
    public String renderDigest(List<Event> events) {
        if (events.isEmpty()) {
            return "  " + paint(DIM, "Никто не двигался, не ел и не погиб.");
        }
        List<Event.AteCreature> hunts = new ArrayList<>();
        List<Event.Born> births = new ArrayList<>();
        List<Event.Died> deaths = new ArrayList<>();
        int fed = 0;
        int eaten = 0;
        int gained = 0;
        for (Event event : events) {
            if (event instanceof Event.AteCreature hunt) {
                hunts.add(hunt);
            } else if (event instanceof Event.Born born) {
                births.add(born);
            } else if (event instanceof Event.Died died) {
                deaths.add(died);
            } else if (event instanceof Event.AtePlant meal) {
                fed++;
                eaten += meal.amount();
                gained += meal.energyGain();
            }
        }
        StringBuilder builder = new StringBuilder();
        if (!hunts.isEmpty()) {
            builder.append("  ").append(paint(RED, "Охота"))
                    .append(" (").append(hunts.size()).append("): ")
                    .append(join(hunts, 3, hunt -> "#" + hunt.predatorId() + " съел #"
                            + hunt.preyId() + " в " + hunt.cell()))
                    .append(System.lineSeparator());
        }
        if (fed > 0) {
            builder.append("  ").append(paint(GREEN, "Питание"))
                    .append(": травоядных ").append(fed)
                    .append(", съедено ").append(eaten).append(" ед. травы, получено ")
                    .append(gained).append(" энергии")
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
                    .append(join(deaths, 4, died -> "#" + died.creatureId()
                            + " (" + cause(died.cause()) + ")"))
                    .append(System.lineSeparator());
        }
        return builder.toString().stripTrailing();
    }

    /**
     * Таблица численности по поколениям.
     *
     * @param history история
     * @return таблица с заголовком
     */
    public String renderHistory(List<GenerationStats> history) {
        if (history.isEmpty()) {
            return "История пуста: поколения ещё не пересчитывались.";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.ROOT, "%5s %11s %9s %10s %7s %8s%n",
                "пок.", "травояд.", "хищники", "трава", "рожд.", "смертей"));
        for (GenerationStats stats : history) {
            builder.append(String.format(Locale.ROOT, "%5d %11d %9d %10d %7d %8d%n",
                    stats.generation(), stats.herbivores(), stats.predators(),
                    stats.vegetation(), stats.births(), stats.deaths()));
        }
        return builder.toString().stripTrailing();
    }

    /**
     * Компактный график численности двух видов.
     *
     * @param history история
     * @return две строки с «свечами»
     */
    public String renderChart(List<GenerationStats> history) {
        if (history.isEmpty()) {
            return "График появится после первого поколения.";
        }
        GenerationStats last = history.get(history.size() - 1);
        return "Численность по поколениям" + System.lineSeparator()
                + "  травоядные " + paint(GREEN, sparkline(history, true))
                + "  " + last.herbivores() + System.lineSeparator()
                + "  хищники    " + paint(RED, sparkline(history, false))
                + "  " + last.predators();
    }

    /**
     * Статистика одной строкой.
     *
     * @param stats статистика
     * @return строка вида «Поколение 5: травоядные=10, ...»
     */
    public String renderStats(GenerationStats stats) {
        return String.format(Locale.ROOT,
                "Поколение %d: травоядные=%d, хищники=%d, трава=%d, рождения=%d, смерти=%d",
                stats.generation(), stats.herbivores(), stats.predators(),
                stats.vegetation(), stats.births(), stats.deaths());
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

    private int grassPercent(GenerationStats stats, SimulationConfig config) {
        int capacity = config.width() * config.height() * config.maxVegetation();
        return capacity == 0 ? 0 : (int) Math.round(stats.vegetation() * 100.0 / capacity);
    }

    private String delta(int current, Integer previous) {
        if (previous == null) {
            return paint(DIM, " старт");
        }
        int difference = current - previous;
        if (difference > 0) {
            return " " + paint(GREEN, "▲" + difference);
        }
        if (difference < 0) {
            return " " + paint(RED, "▼" + -difference);
        }
        return " " + paint(DIM, "=");
    }

    private <T> String join(List<T> items, int limit, java.util.function.Function<T, String> map) {
        StringBuilder builder = new StringBuilder();
        int shown = Math.min(items.size(), limit);
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(map.apply(items.get(i)));
        }
        if (items.size() > shown) {
            builder.append(paint(DIM, " и ещё " + (items.size() - shown)));
        }
        return builder.toString();
    }

    private String cause(Event.DeathCause cause) {
        return cause == Event.DeathCause.STARVATION ? "голод" : "старость";
    }

    private char grassSymbol(int level) {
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

    private String grassColor(int level) {
        if (level <= 0) {
            return DIM;
        }
        return level <= 6 ? GREEN : BOLD + GREEN;
    }

    private String paint(String code, String text) {
        return color ? code + text + RESET : text;
    }
}
