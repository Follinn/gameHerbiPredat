package ru.unik.oop.ecosystem.model;

/**
 * Событие одного поколения. События формирует модель, а выводит их
 * консольный слой ({@code ru.unik.oop.ecosystem.cli}).
 */
public sealed interface Event
        permits Event.Moved, Event.AtePlant, Event.AteCreature, Event.Born, Event.Died {

    /** Существо переместилось в соседнюю клетку. */
    record Moved(int creatureId, Species species, Position from, Position to) implements Event {
    }

    /** Травоядное съело растительность клетки. */
    record AtePlant(int herbivoreId, Position cell, int amount, int energyGained) implements Event {
    }

    /** Хищник съел травоядное. */
    record AteCreature(int predatorId, int preyId, Position cell, int energyGained) implements Event {
    }

    /** Родилось новое существо. */
    record Born(int parentId, int childId, Species species, Position cell) implements Event {
    }

    /** Существо погибло. */
    record Died(int creatureId, Species species, Position cell, DeathCause cause) implements Event {
    }

    /** Причина гибели существа. */
    enum DeathCause {
        /** Энергия опустилась до нуля или ниже. */
        STARVATION,
        /** Возраст превысил предельный. */
        OLD_AGE,
        /** Не осталось свободной клетки для перемещения. */
        CROWDED
    }
}
