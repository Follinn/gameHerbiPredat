package ru.unik.oop.ecosystem.model;

/**
 * Недопустимый ход: клетка вне решётки, занята существом или покрыта водой.
 */
public class InvalidMoveException extends RuntimeException {

    /**
     * @param message причина отказа
     */
    public InvalidMoveException(String message) {
        super(message);
    }
}
