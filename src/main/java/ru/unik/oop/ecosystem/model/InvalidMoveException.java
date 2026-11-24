package ru.unik.oop.ecosystem.model;

/**
 * Исключение при недопустимом ходе: клетка вне решётки или уже занята.
 *
 * <p>Модель бросает это исключение, а консольный слой перехватывает его
 * и выводит сообщение пользователю, не изменяя состояние симуляции.</p>
 */
public class InvalidMoveException extends RuntimeException {

    /**
     * @param message описание причины
     */
    public InvalidMoveException(String message) {
        super(message);
    }
}
