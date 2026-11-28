package ru.unik.oop.ecosystem.cli;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.Event;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Grid;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Species;

/**
 * Слой вывода: преобразует состояние модели и события в текст.
 *
 * <p>Класс только читает модель и ничего в ней не меняет. Вся печать
 * консольного приложения проходит через него.</p>
 */
public final class ConsoleRenderer {

    /**
     * Рисует решётку символами.
     *
     * @param grid      решётка
     * @param creatures живые существа
     * @return многострочное изображение решётки
     */
    public String renderGrid(Grid grid, Collection<Creature> creatures) {
        char[][] cells = new char[grid.height()][grid.width()];
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                cells[y][x] = vegetationSymbol(grid.vegetationAt(new Position(x, y)));
            }
        }
        for (Creature creature : creatures) {
            Position position = creature.position();
            cells[position.y()][position.x()] = creature.species() == Species.HERBIVORE ? 'H' : 'P';
        }
        StringBuilder builder = new StringBuilder();
        builder.append("    ");
        for (int x = 0; x < grid.width(); x++) {
            builder.append(x % 10).append(' ');
        }
        builder.append(System.lineSeparator());
        for (int y = 0; y < grid.height(); y++) {
            builder.append(String.format(Locale.ROOT, "%2d  ", y));
            for (int x = 0; x < grid.width(); x++) {
                builder.append(cells[y][x]).append(' ');
            }
            builder.append(System.lineSeparator());
        }
        return builder.toString().stripTrailing();
    }

    /**
     * @return подпись к изображению решётки
     */
    public String renderLegend() {
        return "H — травоядное, P — хищник, . — пусто, , — мало травы, \" — трава, * — много травы";
    }

    /**
     * Форматирует события поколения.
     *
     * @param events события
     * @return по одному событию на строку или сообщение об отсутствии событий
     */
    public String renderEvents(List<Event> events) {
        if (events.isEmpty()) {
            return "События: нет";
        }
        StringBuilder builder = new StringBuilder("События:");
        for (Event event : events) {
            builder.append(System.lineSeparator()).append("  ").append(describe(event));
        }
        return builder.toString();
    }

    /**
     * Форматирует статистику одного поколения.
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
     * Форматирует таблицу статистики по поколениям.
     *
     * @param history история поколений
     * @return таблица с заголовком
     */
    public String renderHistory(List<GenerationStats> history) {
        StringBuilder builder = new StringBuilder();
        builder.append(String.format(Locale.ROOT, "%4s %10s %8s %13s %7s %8s%n",
                "пок.", "травояд.", "хищники", "растит.", "рожд.", "смертей"));
        for (GenerationStats stats : history) {
            builder.append(String.format(Locale.ROOT, "%4d %10d %8d %13d %7d %8d%n",
                    stats.generation(), stats.herbivores(), stats.predators(),
                    stats.vegetation(), stats.births(), stats.deaths()));
        }
        return builder.toString().stripTrailing();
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

    private String deathCause(Event.DeathCause cause) {
        return switch (cause) {
            case STARVATION -> "голод";
            case OLD_AGE -> "старость";
            case CROWDED -> "давка";
        };
    }

    private char vegetationSymbol(int level) {
        if (level <= 0) {
            return '.';
        }
        if (level <= 3) {
            return ',';
        }
        if (level <= 6) {
            return '"';
        }
        return '*';
    }
}
