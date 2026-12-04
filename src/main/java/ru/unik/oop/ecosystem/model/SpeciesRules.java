package ru.unik.oop.ecosystem.model;

/**
 * Правила одного вида: энергия, старение и размножение.
 *
 * <p>Все значения задаются в единицах энергии и поколениях.
 * Неизменяемый объект; изменить одно поле можно методом {@code with...}.</p>
 *
 * @param startEnergy  энергия при рождении или размещении
 * @param metabolism   расход энергии за поколение
 * @param maxAge       предельный возраст в поколениях
 * @param maturityAge  возраст, с которого возможно размножение
 * @param breedEnergy  минимальная энергия для размножения
 * @param breedCost    энергия, которую родитель тратит на потомка
 * @param childEnergy  энергия потомка при рождении
 * @param maxEnergy    максимальный запас энергии
 */
public record SpeciesRules(
        int startEnergy,
        int metabolism,
        int maxAge,
        int maturityAge,
        int breedEnergy,
        int breedCost,
        int childEnergy,
        int maxEnergy) {

    /**
     * Проверяет, что значения согласованы между собой.
     *
     * @throws IllegalArgumentException если значение недопустимо
     */
    public SpeciesRules {
        require(startEnergy > 0, "Стартовая энергия должна быть положительной");
        require(metabolism > 0, "Расход энергии должен быть положительным");
        require(maxAge > 0, "Предельный возраст должен быть положительным");
        require(maturityAge >= 0 && maturityAge <= maxAge,
                "Возраст зрелости должен быть в диапазоне 0.." + maxAge);
        require(breedEnergy > 0, "Порог размножения должен быть положительным");
        require(breedEnergy <= maxEnergy, "Порог размножения не может превышать максимум энергии");
        require(breedCost >= 0, "Стоимость размножения не может быть отрицательной");
        require(childEnergy > 0, "Энергия потомка должна быть положительной");
        require(maxEnergy >= startEnergy, "Максимум энергии не может быть меньше стартовой");
    }

    /**
     * Правила травоядных по умолчанию.
     *
     * @return правила травоядных
     */
    public static SpeciesRules herbivore() {
        return new SpeciesRules(30, 3, 40, 3, 36, 12, 10, 60);
    }

    /**
     * Правила хищников по умолчанию.
     *
     * @return правила хищников
     */
    public static SpeciesRules predator() {
        return new SpeciesRules(45, 9, 60, 8, 70, 25, 20, 100);
    }

    /**
     * @param value новый расход энергии
     * @return копия правил
     */
    public SpeciesRules withMetabolism(int value) {
        return new SpeciesRules(startEnergy, value, maxAge, maturityAge,
                breedEnergy, breedCost, childEnergy, maxEnergy);
    }

    /**
     * @param value новая стартовая энергия
     * @return копия правил
     */
    public SpeciesRules withStartEnergy(int value) {
        return new SpeciesRules(value, metabolism, maxAge, maturityAge,
                breedEnergy, breedCost, childEnergy, maxEnergy);
    }

    /**
     * @param value новый порог размножения
     * @return копия правил
     */
    public SpeciesRules withBreedEnergy(int value) {
        return new SpeciesRules(startEnergy, metabolism, maxAge, maturityAge,
                value, breedCost, childEnergy, maxEnergy);
    }

    /**
     * @param value новый возраст зрелости
     * @return копия правил
     */
    public SpeciesRules withMaturityAge(int value) {
        return new SpeciesRules(startEnergy, metabolism, maxAge, value,
                breedEnergy, breedCost, childEnergy, maxEnergy);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
