package ru.unik.oop.ecosystem.model;

/**
 * Неизменяемая координата клетки решётки.
 *
 * <p>Ось {@code x} направлена вправо, ось {@code y} — вниз.
 * Координаты могут быть любыми целыми числами; проверка принадлежности
 * решётке выполняется методами {@link Grid} и {@link Simulation}.</p>
 *
 * @param x координата по горизонтали
 * @param y координата по вертикали
 */
public record Position(int x, int y) {

    /**
     * Возвращает новую позицию, сдвинутую на заданные смещения.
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
