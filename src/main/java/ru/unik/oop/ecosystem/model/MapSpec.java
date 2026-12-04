package ru.unik.oop.ecosystem.model;

/**
 * Параметры генерации карты.
 *
 * @param preset     пресет рельефа
 * @param density    плотность растительности от {@code 0} до {@code 1}:
 *                   доля от максимального уровня травы
 * @param waterShare доля воды от {@code 0} до {@code 1}; для пресетов
 *                   с реками и озёрами задаёт их количество
 * @param scale      характерный размер пятен и островов в клетках
 */
public record MapSpec(MapPreset preset, double density, double waterShare, int scale) {

    /**
     * Проверяет допустимость параметров.
     *
     * @throws IllegalArgumentException если параметр вне диапазона
     */
    public MapSpec {
        if (preset == null) {
            throw new IllegalArgumentException("Пресет рельефа обязателен");
        }
        if (density < 0 || density > 1) {
            throw new IllegalArgumentException("Плотность травы должна быть в диапазоне 0..1, "
                    + "получено " + density);
        }
        if (waterShare < 0 || waterShare > 1) {
            throw new IllegalArgumentException("Доля воды должна быть в диапазоне 0..1, "
                    + "получено " + waterShare);
        }
        if (scale < 1) {
            throw new IllegalArgumentException("Масштаб должен быть не меньше 1, получено " + scale);
        }
    }

    /**
     * Параметры по умолчанию для пресета: плотность 0.6, воды 0.15, масштаб 5.
     *
     * @param preset пресет
     * @return параметры по умолчанию
     */
    public static MapSpec of(MapPreset preset) {
        return new MapSpec(preset, 0.6, 0.15, 5);
    }

    /**
     * @return параметры ровного луга без воды
     */
    public static MapSpec meadow() {
        return new MapSpec(MapPreset.MEADOW, 0.6, 0.0, 5);
    }

    /**
     * @param value новая плотность растительности
     * @return копия с изменённой плотностью
     */
    public MapSpec withDensity(double value) {
        return new MapSpec(preset, value, waterShare, scale);
    }

    /**
     * @param value новая доля воды
     * @return копия с изменённой долей воды
     */
    public MapSpec withWaterShare(double value) {
        return new MapSpec(preset, density, value, scale);
    }

    /**
     * @param value новый масштаб рельефа
     * @return копия с изменённым масштабом
     */
    public MapSpec withScale(int value) {
        return new MapSpec(preset, density, waterShare, value);
    }

    /**
     * @param value новый пресет
     * @return копия с изменённым пресетом
     */
    public MapSpec withPreset(MapPreset value) {
        return new MapSpec(value, density, waterShare, scale);
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT,
                "рельеф=%s, трава=%.0f%%, вода=%.0f%%, масштаб=%d",
                preset.name().toLowerCase(java.util.Locale.ROOT),
                density * 100, waterShare * 100, scale);
    }
}
