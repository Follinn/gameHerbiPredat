package ru.unik.oop.ecosystem.model;

/**
 * Виды существ экосистемы.
 */
public enum Species {

    /** Травоядное: ест растительность. */
    HERBIVORE("травоядное", 'H'),

    /** Хищник: ест травоядных. */
    PREDATOR("хищник", 'P');

    private final String title;
    private final char symbol;

    Species(String title, char symbol) {
        this.title = title;
        this.symbol = symbol;
    }

    /**
     * @return название вида на русском
     */
    public String title() {
        return title;
    }

    /**
     * @return символ вида для вывода на экран
     */
    public char symbol() {
        return symbol;
    }
}
