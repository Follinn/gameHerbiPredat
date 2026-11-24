package ru.unik.oop.ecosystem.model;

import java.util.Objects;

/**
 * Неизменяемая конфигурация симуляции.
 *
 * <p>Параметры задают размеры решётки, скорость роста растительности
 * и характеристики обоих видов: стартовую энергию, расход энергии,
 * предельный возраст, зрелость, порог и стоимость размножения.
 * Для удобства параметры вида читаются через методы с аргументом
 * {@link Species}.</p>
 *
 * <p>Экземпляр создаётся через {@link #builder(int, int)}; метод
 * {@link #standard(int, int)} возвращает конфигурацию с учебными
 * значениями по умолчанию.</p>
 *
 * @param width                   ширина решётки
 * @param height                  высота решётки
 * @param maxVegetation           максимальный уровень растительности клетки
 * @param vegetationGrowth        прирост растительности за поколение
 * @param initialVegetationMax    верхняя граница случайной стартовой растительности
 * @param biteSize                сколько растительности съедает травоядное за поколение
 * @param energyPerVegetation     сколько энергии даёт единица растительности
 * @param predatorGainRatio       доля энергии жертвы, переходящая хищнику
 * @param predatorBaseGain        фиксированная добавка энергии хищнику за добычу
 * @param herbivoreInitialEnergy  стартовая энергия травоядного
 * @param herbivoreMetabolism     расход энергии травоядного за поколение
 * @param herbivoreMaxAge         предельный возраст травоядного
 * @param herbivoreMaturityAge    возраст, с которого травоядное может размножаться
 * @param herbivoreReproThreshold энергия, необходимая травоядному для размножения
 * @param herbivoreReproCost      энергия, которую травоядное тратит на потомство
 * @param herbivoreChildEnergy    стартовая энергия потомка травоядного
 * @param herbivoreMaxEnergy      максимальный запас энергии травоядного
 * @param predatorInitialEnergy   стартовая энергия хищника
 * @param predatorMetabolism      расход энергии хищника за поколение
 * @param predatorMaxAge          предельный возраст хищника
 * @param predatorMaturityAge     возраст, с которого хищник может размножаться
 * @param predatorReproThreshold  энергия, необходимая хищнику для размножения
 * @param predatorReproCost       энергия, которую хищник тратит на потомство
 * @param predatorChildEnergy     стартовая энергия потомка хищника
 * @param predatorMaxEnergy       максимальный запас энергии хищника
 */
public record SimulationConfig(
        int width,
        int height,
        int maxVegetation,
        int vegetationGrowth,
        int initialVegetationMax,
        int biteSize,
        int energyPerVegetation,
        double predatorGainRatio,
        int predatorBaseGain,
        int herbivoreInitialEnergy,
        int herbivoreMetabolism,
        int herbivoreMaxAge,
        int herbivoreMaturityAge,
        int herbivoreReproThreshold,
        int herbivoreReproCost,
        int herbivoreChildEnergy,
        int herbivoreMaxEnergy,
        int predatorInitialEnergy,
        int predatorMetabolism,
        int predatorMaxAge,
        int predatorMaturityAge,
        int predatorReproThreshold,
        int predatorReproCost,
        int predatorChildEnergy,
        int predatorMaxEnergy) {

    /**
     * Проверяет согласованность всех параметров.
     *
     * @throws IllegalArgumentException если хотя бы один параметр недопустим
     */
    public SimulationConfig {
        require(width > 0, "Ширина должна быть положительной");
        require(height > 0, "Высота должна быть положительной");
        require(maxVegetation >= 0, "Максимальная растительность не может быть отрицательной");
        require(vegetationGrowth >= 0, "Прирост растительности не может быть отрицательным");
        require(initialVegetationMax >= 0 && initialVegetationMax <= maxVegetation,
                "Стартовая растительность должна быть в диапазоне 0.." + maxVegetation);
        require(biteSize > 0, "Размер порции должен быть положительным");
        require(energyPerVegetation > 0, "Энергия за единицу растительности должна быть положительной");
        require(predatorGainRatio >= 0 && predatorGainRatio <= 1,
                "Доля энергии жертвы должна быть в диапазоне 0..1");
        require(predatorBaseGain >= 0, "Базовая добавка хищнику не может быть отрицательной");
        validateSpecies(herbivoreInitialEnergy, herbivoreMetabolism, herbivoreMaxAge,
                herbivoreMaturityAge, herbivoreReproThreshold, herbivoreReproCost,
                herbivoreChildEnergy, herbivoreMaxEnergy, "травоядного");
        validateSpecies(predatorInitialEnergy, predatorMetabolism, predatorMaxAge,
                predatorMaturityAge, predatorReproThreshold, predatorReproCost,
                predatorChildEnergy, predatorMaxEnergy, "хищника");
    }

    private static void validateSpecies(int initialEnergy, int metabolism, int maxAge,
                                        int maturityAge, int reproThreshold, int reproCost,
                                        int childEnergy, int maxEnergy, String name) {
        require(initialEnergy > 0, "Стартовая энергия " + name + " должна быть положительной");
        require(metabolism > 0, "Расход энергии " + name + " должен быть положительным");
        require(maxAge > 0, "Предельный возраст " + name + " должен быть положительным");
        require(maturityAge >= 0 && maturityAge <= maxAge,
                "Возраст зрелости " + name + " должен быть в диапазоне 0.." + maxAge);
        require(reproThreshold > 0, "Порог размножения " + name + " должен быть положительным");
        require(reproThreshold <= maxEnergy,
                "Порог размножения " + name + " не может превышать максимум энергии");
        require(reproCost >= 0, "Стоимость размножения " + name + " не может быть отрицательной");
        require(childEnergy > 0, "Стартовая энергия потомка " + name + " должна быть положительной");
        require(maxEnergy >= initialEnergy,
                "Максимум энергии " + name + " не может быть меньше стартовой");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Конфигурация с учебными значениями по умолчанию.
     *
     * @param width  ширина решётки
     * @param height высота решётки
     * @return конфигурация с параметрами по умолчанию
     */
    public static SimulationConfig standard(int width, int height) {
        return builder(width, height).build();
    }

    /**
     * Начинает построение конфигурации с параметрами по умолчанию.
     *
     * @param width  ширина решётки, больше нуля
     * @param height высота решётки, больше нуля
     * @return изменяемый построитель
     */
    public static Builder builder(int width, int height) {
        return new Builder(width, height);
    }

    /**
     * @param species вид существа
     * @return стартовая энергия вида
     */
    public int initialEnergy(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreInitialEnergy;
            case PREDATOR -> predatorInitialEnergy;
        };
    }

    /**
     * @param species вид существа
     * @return расход энергии вида за поколение
     */
    public int metabolism(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreMetabolism;
            case PREDATOR -> predatorMetabolism;
        };
    }

    /**
     * @param species вид существа
     * @return предельный возраст вида
     */
    public int maxAge(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreMaxAge;
            case PREDATOR -> predatorMaxAge;
        };
    }

    /**
     * @param species вид существа
     * @return возраст зрелости вида
     */
    public int maturityAge(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreMaturityAge;
            case PREDATOR -> predatorMaturityAge;
        };
    }

    /**
     * @param species вид существа
     * @return порог энергии для размножения
     */
    public int reproThreshold(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreReproThreshold;
            case PREDATOR -> predatorReproThreshold;
        };
    }

    /**
     * @param species вид существа
     * @return стоимость размножения в единицах энергии
     */
    public int reproCost(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreReproCost;
            case PREDATOR -> predatorReproCost;
        };
    }

    /**
     * @param species вид существа
     * @return стартовая энергия потомка
     */
    public int childEnergy(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreChildEnergy;
            case PREDATOR -> predatorChildEnergy;
        };
    }

    /**
     * @param species вид существа
     * @return максимальный запас энергии вида
     */
    public int maxEnergy(Species species) {
        return switch (species) {
            case HERBIVORE -> herbivoreMaxEnergy;
            case PREDATOR -> predatorMaxEnergy;
        };
    }

    /**
     * Построитель конфигурации с параметрами по умолчанию.
     */
    public static final class Builder {

        private final int width;
        private final int height;
        private int maxVegetation = 9;
        private int vegetationGrowth = 1;
        private int initialVegetationMax = 3;
        private int biteSize = 3;
        private int energyPerVegetation = 2;
        private double predatorGainRatio = 0.3;
        private int predatorBaseGain = 3;
        private int herbivoreInitialEnergy = 30;
        private int herbivoreMetabolism = 2;
        private int herbivoreMaxAge = 40;
        private int herbivoreMaturityAge = 3;
        private int herbivoreReproThreshold = 30;
        private int herbivoreReproCost = 12;
        private int herbivoreChildEnergy = 10;
        private int herbivoreMaxEnergy = 60;
        private int predatorInitialEnergy = 45;
        private int predatorMetabolism = 4;
        private int predatorMaxAge = 60;
        private int predatorMaturityAge = 8;
        private int predatorReproThreshold = 65;
        private int predatorReproCost = 25;
        private int predatorChildEnergy = 20;
        private int predatorMaxEnergy = 100;

        private Builder(int width, int height) {
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Размеры решётки должны быть положительными: "
                        + width + "x" + height);
            }
            this.width = width;
            this.height = height;
        }

        /** @param value максимальный уровень растительности
         * @return этот построитель */
        public Builder maxVegetation(int value) {
            this.maxVegetation = value;
            return this;
        }

        /** @param value прирост растительности за поколение
         * @return этот построитель */
        public Builder vegetationGrowth(int value) {
            this.vegetationGrowth = value;
            return this;
        }

        /** @param value верхняя граница стартовой растительности
         * @return этот построитель */
        public Builder initialVegetationMax(int value) {
            this.initialVegetationMax = value;
            return this;
        }

        /** @param value размер порции травоядного
         * @return этот построитель */
        public Builder biteSize(int value) {
            this.biteSize = value;
            return this;
        }

        /** @param value энергия за единицу растительности
         * @return этот построитель */
        public Builder energyPerVegetation(int value) {
            this.energyPerVegetation = value;
            return this;
        }

        /** @param value доля энергии жертвы, переходящая хищнику
         * @return этот построитель */
        public Builder predatorGainRatio(double value) {
            this.predatorGainRatio = value;
            return this;
        }

        /** @param value базовая добавка энергии за добычу
         * @return этот построитель */
        public Builder predatorBaseGain(int value) {
            this.predatorBaseGain = value;
            return this;
        }

        /** @param value стартовая энергия травоядного
         * @return этот построитель */
        public Builder herbivoreInitialEnergy(int value) {
            this.herbivoreInitialEnergy = value;
            return this;
        }

        /** @param value расход энергии травоядного
         * @return этот построитель */
        public Builder herbivoreMetabolism(int value) {
            this.herbivoreMetabolism = value;
            return this;
        }

        /** @param value предельный возраст травоядного
         * @return этот построитель */
        public Builder herbivoreMaxAge(int value) {
            this.herbivoreMaxAge = value;
            return this;
        }

        /** @param value возраст зрелости травоядного
         * @return этот построитель */
        public Builder herbivoreMaturityAge(int value) {
            this.herbivoreMaturityAge = value;
            return this;
        }

        /** @param value порог размножения травоядного
         * @return этот построитель */
        public Builder herbivoreReproThreshold(int value) {
            this.herbivoreReproThreshold = value;
            return this;
        }

        /** @param value стоимость размножения травоядного
         * @return этот построитель */
        public Builder herbivoreReproCost(int value) {
            this.herbivoreReproCost = value;
            return this;
        }

        /** @param value стартовая энергия потомка травоядного
         * @return этот построитель */
        public Builder herbivoreChildEnergy(int value) {
            this.herbivoreChildEnergy = value;
            return this;
        }

        /** @param value максимум энергии травоядного
         * @return этот построитель */
        public Builder herbivoreMaxEnergy(int value) {
            this.herbivoreMaxEnergy = value;
            return this;
        }

        /** @param value стартовая энергия хищника
         * @return этот построитель */
        public Builder predatorInitialEnergy(int value) {
            this.predatorInitialEnergy = value;
            return this;
        }

        /** @param value расход энергии хищника
         * @return этот построитель */
        public Builder predatorMetabolism(int value) {
            this.predatorMetabolism = value;
            return this;
        }

        /** @param value предельный возраст хищника
         * @return этот построитель */
        public Builder predatorMaxAge(int value) {
            this.predatorMaxAge = value;
            return this;
        }

        /** @param value возраст зрелости хищника
         * @return этот построитель */
        public Builder predatorMaturityAge(int value) {
            this.predatorMaturityAge = value;
            return this;
        }

        /** @param value порог размножения хищника
         * @return этот построитель */
        public Builder predatorReproThreshold(int value) {
            this.predatorReproThreshold = value;
            return this;
        }

        /** @param value стоимость размножения хищника
         * @return этот построитель */
        public Builder predatorReproCost(int value) {
            this.predatorReproCost = value;
            return this;
        }

        /** @param value стартовая энергия потомка хищника
         * @return этот построитель */
        public Builder predatorChildEnergy(int value) {
            this.predatorChildEnergy = value;
            return this;
        }

        /** @param value максимум энергии хищника
         * @return этот построитель */
        public Builder predatorMaxEnergy(int value) {
            this.predatorMaxEnergy = value;
            return this;
        }

        /**
         * Собирает и валидирует конфигурацию.
         *
         * @return неизменяемая конфигурация
         * @throws IllegalArgumentException если параметры несогласованы
         */
        public SimulationConfig build() {
            return new SimulationConfig(width, height, maxVegetation, vegetationGrowth,
                    initialVegetationMax, biteSize, energyPerVegetation, predatorGainRatio,
                    predatorBaseGain, herbivoreInitialEnergy, herbivoreMetabolism, herbivoreMaxAge,
                    herbivoreMaturityAge, herbivoreReproThreshold, herbivoreReproCost,
                    herbivoreChildEnergy, herbivoreMaxEnergy, predatorInitialEnergy,
                    predatorMetabolism, predatorMaxAge, predatorMaturityAge,
                    predatorReproThreshold, predatorReproCost, predatorChildEnergy,
                    predatorMaxEnergy);
        }
    }
}
