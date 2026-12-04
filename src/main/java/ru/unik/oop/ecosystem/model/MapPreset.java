package ru.unik.oop.ecosystem.model;

/**
 * Пресеты рельефа для генерации карты.
 */
public enum MapPreset {

    /** Ровный луг: трава распределена случайно, без воды. */
    MEADOW("луг", "ровная случайная трава"),

    /** Пятна: трава собрана в крупные пятна, между ними проплешины. */
    PATCHES("пятна", "крупные пятна травы и проплешины"),

    /** Острова: несколько круглых участков суши среди воды. */
    ISLANDS("острова", "круглые острова среди воды"),

    /** Река: извилистые водные потоки делят карту на части. */
    RIVER("река", "извилистые реки и поймы"),

    /** Озёра: несколько круглых водоёмов среди луга. */
    LAKES("озёра", "круглые озёра среди луга");

    private final String title;
    private final String description;

    MapPreset(String title, String description) {
        this.title = title;
        this.description = description;
    }

    /**
     * @return короткое название пресета на русском
     */
    public String title() {
        return title;
    }

    /**
     * @return описание рельефа
     */
    public String description() {
        return description;
    }

    /**
     * Ищет пресет по имени без учёта регистра.
     *
     * @param name имя пресета
     * @return пресет
     * @throws IllegalArgumentException если имя неизвестно
     */
    public static MapPreset byName(String name) {
        String normalized = name.trim().toLowerCase(java.util.Locale.ROOT);
        for (MapPreset preset : values()) {
            if (preset.name().toLowerCase(java.util.Locale.ROOT).equals(normalized)
                    || preset.title.equals(normalized)) {
                return preset;
            }
        }
        throw new IllegalArgumentException("Неизвестный рельеф «" + name + "». Доступны: "
                + String.join(", ", java.util.Arrays.stream(values())
                        .map(preset -> preset.name().toLowerCase(java.util.Locale.ROOT)).toList()));
    }
}
