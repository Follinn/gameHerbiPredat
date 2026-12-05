package ru.unik.oop.ecosystem.model;

/**
 * Недопустимый ход: клетка вне решётки или занята существом.
 */
public class InvalidMoveException extends RuntimeException {

    /**
     * @param message причина отказа
     */
    public InvalidMoveException(String message) {
        super(message);
    }
}
