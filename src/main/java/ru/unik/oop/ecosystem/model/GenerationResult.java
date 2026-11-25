package ru.unik.oop.ecosystem.model;

import java.util.List;

/**
 * Результат пересчёта одного поколения.
 *
 * @param generation номер поколения
 * @param events     события поколения в порядке применения
 * @param stats      статистика после пересчёта
 */
public record GenerationResult(int generation, List<Event> events, GenerationStats stats) {

    /**
     * Создаёт результат с неизменяемой копией списка событий.
     */
    public GenerationResult {
        events = List.copyOf(events);
    }
}
