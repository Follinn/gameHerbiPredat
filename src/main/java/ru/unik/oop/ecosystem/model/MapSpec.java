package ru.unik.oop.ecosystem.model;

/**
 * Параметры генерации карты.
 *
 * @param preset  рельеф
 * @param density плотность травы от 0 до 1 (доля от максимума)
 * @param water   доля воды от 0 до 1; выдерживается приблизительно
 * @param scale   характерный размер пятен, островов и озёр в клетках
 */
public record MapSpec(MapPreset preset, double density, double water, int scale) {

    /**
     * Проверяет диапазоны параметров.
     *
     * @throws IllegalArgumentException если параметр вне диапазона
     */
    public MapSpec {
        if (preset == null) {
            throw new IllegalArgumentException("Рельеф обязателен");
        }
        if (density < 0 || density > 1) {
            throw new IllegalArgumentException("Плотность травы должна быть в диапазоне 0..1, "
                    + "получено " + density);
        }
        if (water < 0 || water > 1) {
            throw new IllegalArgumentException("Доля воды должна быть в диапазоне 0..1, "
                    + "получено " + water);
        }
        if (scale < 1) {
            throw new IllegalArgumentException("Масштаб должен быть не меньше 1, получено " + scale);
        }
    }

    /**
     * Параметры по умолчанию для пресета: трава 0.6, воды 0.15, масштаб 5.
     *
     * @param preset рельеф
     * @return параметры карты
     */
    public static MapSpec of(MapPreset preset) {
        return new MapSpec(preset, 0.6, 0.15, 5);
    }

    /**
     * @return обычный луг без воды
     */
    public static MapSpec meadow() {
        return new MapSpec(MapPreset.MEADOW, 0.6, 0.0, 5);
    }

    /**
     * @return пустая карта без травы и воды (для тестов)
     */
    public static MapSpec empty() {
        return new MapSpec(MapPreset.MEADOW, 0.0, 0.0, 5);
    }

    /**
     * @param value новый рельеф
     * @return копия параметров
     */
    public MapSpec withPreset(MapPreset value) {
        return new MapSpec(value, density, water, scale);
    }

    /**
     * @param value новая плотность травы
     * @return копия параметров
     */
    public MapSpec withDensity(double value) {
        return new MapSpec(preset, value, water, scale);
    }

    /**
     * @param value новая доля воды
     * @return копия параметров
     */
    public MapSpec withWater(double value) {
        return new MapSpec(preset, density, value, scale);
    }

    /**
     * @param value новый масштаб
     * @return копия параметров
     */
    public MapSpec withScale(int value) {
        return new MapSpec(preset, density, water, value);
    }

    @Override
    public String toString() {
        return preset.name().toLowerCase(java.util.Locale.ROOT)
                + ", трава " + Math.round(density * 100) + "%"
                + ", вода " + Math.round(water * 100) + "%"
                + ", масштаб " + scale;
    }
}
