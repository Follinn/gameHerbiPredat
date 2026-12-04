package ru.unik.oop.ecosystem.model;

/**
 * Параметры симуляции: размеры решётки, растительность и правила видов.
 *
 * <p>Неизменяемый объект. Создаётся методом {@link #standard(int, int)},
 * отдельные поля меняются методами {@code with...}.</p>
 *
 * @param width               ширина решётки
 * @param height              высота решётки
 * @param maxVegetation       максимальный уровень растительности клетки
 * @param vegetationGrowth    прирост растительности за поколение
 * @param biteSize            сколько травы съедает травоядное за поколение
 * @param energyPerVegetation сколько энергии даёт единица травы
 * @param predatorGain        доля энергии жертвы, переходящая хищнику
 * @param predatorBonus       добавка энергии хищнику за каждую добычу
 * @param herbivore           правила травоядных
 * @param predator            правила хищников
 */
public record SimulationConfig(
        int width,
        int height,
        int maxVegetation,
        int vegetationGrowth,
        int biteSize,
        int energyPerVegetation,
        double predatorGain,
        int predatorBonus,
        SpeciesRules herbivore,
        SpeciesRules predator) {

    /**
     * Проверяет корректность параметров.
     *
     * @throws IllegalArgumentException если параметр недопустим
     */
    public SimulationConfig {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Размеры решётки должны быть положительными: "
                    + width + "x" + height);
        }
        if (maxVegetation < 0) {
            throw new IllegalArgumentException("Максимальная растительность не может быть отрицательной");
        }
        if (vegetationGrowth < 0) {
            throw new IllegalArgumentException("Прирост растительности не может быть отрицательным");
        }
        if (biteSize <= 0) {
            throw new IllegalArgumentException("Порция травы должна быть положительной");
        }
        if (energyPerVegetation <= 0) {
            throw new IllegalArgumentException("Энергия за единицу травы должна быть положительной");
        }
        if (predatorGain < 0 || predatorGain > 1) {
            throw new IllegalArgumentException("Доля энергии жертвы должна быть в диапазоне 0..1");
        }
        if (predatorBonus < 0) {
            throw new IllegalArgumentException("Добавка за добычу не может быть отрицательной");
        }
        if (herbivore == null || predator == null) {
            throw new IllegalArgumentException("Правила обоих видов обязательны");
        }
    }

    /**
     * Параметры по умолчанию: растительность до 9, прирост 1, порция 3,
     * трава даёт 2 энергии, хищник получает 40% энергии жертвы плюс 3.
     *
     * @param width  ширина решётки
     * @param height высота решётки
     * @return параметры по умолчанию
     */
    public static SimulationConfig standard(int width, int height) {
        return new SimulationConfig(width, height, 9, 1, 3, 2, 0.4, 3,
                SpeciesRules.herbivore(), SpeciesRules.predator());
    }

    /**
     * @param width  новая ширина решётки
     * @param height новая высота решётки
     * @return копия параметров
     */
    public SimulationConfig withSize(int width, int height) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                energyPerVegetation, predatorGain, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новый максимум растительности
     * @return копия параметров
     */
    public SimulationConfig withMaxVegetation(int value) {
        return new SimulationConfig(width, height, value, vegetationGrowth, biteSize,
                energyPerVegetation, predatorGain, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новый прирост растительности
     * @return копия параметров
     */
    public SimulationConfig withVegetationGrowth(int value) {
        return new SimulationConfig(width, height, maxVegetation, value, biteSize,
                energyPerVegetation, predatorGain, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новый размер порции травы
     * @return копия параметров
     */
    public SimulationConfig withBiteSize(int value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, value,
                energyPerVegetation, predatorGain, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новая энергия за единицу травы
     * @return копия параметров
     */
    public SimulationConfig withEnergyPerVegetation(int value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                value, predatorGain, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новая доля энергии жертвы
     * @return копия параметров
     */
    public SimulationConfig withPredatorGain(double value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                energyPerVegetation, value, predatorBonus, herbivore, predator);
    }

    /**
     * @param value новая добавка за добычу
     * @return копия параметров
     */
    public SimulationConfig withPredatorBonus(int value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                energyPerVegetation, predatorGain, value, herbivore, predator);
    }

    /**
     * @param value новые правила травоядных
     * @return копия параметров
     */
    public SimulationConfig withHerbivore(SpeciesRules value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                energyPerVegetation, predatorGain, predatorBonus, value, predator);
    }

    /**
     * @param value новые правила хищников
     * @return копия параметров
     */
    public SimulationConfig withPredator(SpeciesRules value) {
        return new SimulationConfig(width, height, maxVegetation, vegetationGrowth, biteSize,
                energyPerVegetation, predatorGain, predatorBonus, herbivore, value);
    }

    /**
     * Возвращает правила вида.
     *
     * @param species вид существа
     * @return правила вида
     */
    public SpeciesRules rules(Species species) {
        return species == Species.HERBIVORE ? herbivore : predator;
    }
}
