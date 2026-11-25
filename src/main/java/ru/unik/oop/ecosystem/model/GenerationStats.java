package ru.unik.oop.ecosystem.model;

/**
 * Статистика одного поколения.
 *
 * @param generation      номер поколения
 * @param herbivores      численность травоядных после пересчёта
 * @param predators       численность хищников после пересчёта
 * @param vegetation      суммарная растительность на решётке
 * @param herbivoreEnergy средняя энергия травоядных (0, если их нет)
 * @param predatorEnergy  средняя энергия хищников (0, если их нет)
 * @param births          число рождений в этом поколении
 * @param deaths          число смертей в этом поколении
 */
public record GenerationStats(
        int generation,
        int herbivores,
        int predators,
        int vegetation,
        double herbivoreEnergy,
        double predatorEnergy,
        int births,
        int deaths) {

    /**
     * @return суммарная численность существ
     */
    public int totalCreatures() {
        return herbivores + predators;
    }
}
