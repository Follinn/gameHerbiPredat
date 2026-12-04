package ru.unik.oop.ecosystem.model;

/**
 * Статистика одного поколения.
 *
 * @param generation      номер поколения
 * @param herbivores      численность травоядных
 * @param predators       численность хищников
 * @param vegetation      суммарная растительность на решётке
 * @param herbivoreEnergy средняя энергия травоядных
 * @param predatorEnergy  средняя энергия хищников
 * @param births          число рождений за поколение
 * @param deaths          число смертей за поколение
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
    public int creatures() {
        return herbivores + predators;
    }
}
