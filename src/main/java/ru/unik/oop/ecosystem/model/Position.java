package ru.unik.oop.ecosystem.model;

/**
 * Координата клетки решётки: {@code x} — столбец, {@code y} — строка.
 *
 * @param x номер столбца
 * @param y номер строки
 */
public record Position(int x, int y) {

    /**
     * Возвращает позицию, сдвинутую на заданное смещение.
     *
     * @param dx смещение по горизонтали
     * @param dy смещение по вертикали
     * @return новая позиция
     */
    public Position plus(int dx, int dy) {
        return new Position(x + dx, y + dy);
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}
