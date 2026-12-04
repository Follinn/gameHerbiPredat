package ru.unik.oop.ecosystem.model;

/**
 * Событие одного поколения.
 *
 * <p>Модель только создаёт события, а печатает их отдельный слой
 * ({@code ConsoleRenderer}).</p>
 */
public sealed interface Event
        permits Event.Moved, Event.AtePlant, Event.AteCreature, Event.Born, Event.Died {

    /**
     * Существо перешло в другую клетку.
     *
     * @param creatureId номер существа
     * @param species    вид
     * @param from       прежняя клетка
     * @param to         новая клетка
     */
    record Moved(int creatureId, Species species, Position from, Position to) implements Event {
    }

    /**
     * Травоядное съело траву.
     *
     * @param herbivoreId номер травоядного
     * @param cell        клетка
     * @param amount      сколько единиц травы съедено
     * @param energyGain  сколько энергии получено
     */
    record AtePlant(int herbivoreId, Position cell, int amount, int energyGain) implements Event {
    }

    /**
     * Хищник съел травоядное.
     *
     * @param predatorId номер хищника
     * @param preyId     номер съеденного травоядного
     * @param cell       клетка
     * @param energyGain сколько энергии получил хищник
     */
    record AteCreature(int predatorId, int preyId, Position cell, int energyGain)
            implements Event {
    }

    /**
     * Родилось новое существо.
     *
     * @param parentId номер родителя
     * @param childId  номер потомка
     * @param species  вид
     * @param cell     клетка потомка
     */
    record Born(int parentId, int childId, Species species, Position cell) implements Event {
    }

    /**
     * Существо погибло.
     *
     * @param creatureId номер существа
     * @param species    вид
     * @param cell       клетка
     * @param cause      причина гибели
     */
    record Died(int creatureId, Species species, Position cell, DeathCause cause) implements Event {
    }

    /** Причина гибели существа. */
    enum DeathCause {
        /** Энергия закончилась. */
        STARVATION,
        /** Возраст превысил предельный. */
        OLD_AGE
    }
}
