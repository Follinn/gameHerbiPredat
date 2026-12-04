package ru.unik.oop.ecosystem.model;

import java.util.List;

/**
 * Итог пересчёта поколения: номер, события и статистика.
 *
 * @param generation номер поколения
 * @param events     события в порядке применения
 * @param stats      статистика поколения
 */
public record GenerationResult(int generation, List<Event> events, GenerationStats stats) {

    /**
     * Создаёт результат с неизменяемым списком событий.
     */
    public GenerationResult {
        events = List.copyOf(events);
    }
}
