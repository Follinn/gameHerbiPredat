package ru.unik.oop.ecosystem.model;

/**
 * Исключение при обращении к существу с неизвестным идентификатором.
 */
public class UnknownCreatureException extends RuntimeException {

    /**
     * @param id идентификатор, которого нет в симуляции
     */
    public UnknownCreatureException(int id) {
        super("Нет существа с идентификатором " + id);
    }
}
