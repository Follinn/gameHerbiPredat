package ru.unik.oop.ecosystem.model;

import java.util.Locale;

/**
 * Пресеты рельефа для генерации карты.
 */
public enum MapPreset {

    /** Ровный луг: трава по шуму, вода — отдельные низины. */
    MEADOW("луг"),

    /** Пятна травы и проплешины. */
    PATCHES("пятна"),

    /** Суша островами среди воды. */
    ISLANDS("острова"),

    /** Извилистые реки, у берегов трава гуще. */
    RIVER("река"),

    /** Круглые водоёмы среди луга. */
    LAKES("озёра");

    private final String title;

    MapPreset(String title) {
        this.title = title;
    }

    /**
     * @return название пресета на русском
     */
    public String title() {
        return title;
    }

    /**
     * Ищет пресет по английскому или русскому имени без учёта регистра.
     *
     * @param name имя пресета
     * @return найденный пресет
     * @throws IllegalArgumentException если имя неизвестно
     */
    public static MapPreset byName(String name) {
        String value = name.trim().toLowerCase(Locale.ROOT);
        for (MapPreset preset : values()) {
            if (preset.name().toLowerCase(Locale.ROOT).equals(value) || preset.title.equals(value)) {
                return preset;
            }
        }
        throw new IllegalArgumentException("Неизвестный рельеф «" + name
                + "». Доступны: meadow, patches, islands, river, lakes");
    }
}
