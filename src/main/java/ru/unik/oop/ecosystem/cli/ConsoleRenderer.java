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
    private static final String CYAN = "\u001B[36m";

    private final boolean color;

    /**
     * @param color {@code true}, если нужен цветной вывод
     */
    public ConsoleRenderer(boolean color) {
        this.color = color;
    }

    /**
     * Рисует решётку: трава оттенками, существа — символами.
     *
     * @param grid      решётка
     * @param creatures живые существа
     * @return многострочное изображение
     */
    public String renderGrid(Grid grid, Collection<Creature> creatures) {
        char[][] symbols = new char[grid.height()][grid.width()];
        int[][] levels = new int[grid.height()][grid.width()];
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                levels[y][x] = grid.vegetationAt(position);
                symbols[y][x] = grassSymbol(levels[y][x]);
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
                + ", " + paint(DIM, "·") + " пусто"
                + ", " + paint(GREEN, "░▒█") + " трава";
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
        int moved = 0;
        int fed = 0;
        int eaten = 0;
        int gained = 0;
        for (Event event : events) {
            if (event instanceof Event.Moved) {
                moved++;
            } else if (event instanceof Event.AteCreature hunt) {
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
        if (moved > 0) {
            builder.append("  Перемещений: ").append(moved).append(System.lineSeparator());
        }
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
