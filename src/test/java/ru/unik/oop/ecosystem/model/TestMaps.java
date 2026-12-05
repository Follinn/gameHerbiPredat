package ru.unik.oop.ecosystem.model;

/** Решётка с известным начальным уровнем травы для проверки правил. */
final class TestMaps {
    private TestMaps() {}

    static Simulation empty(long seed, SimulationConfig config) {
        Simulation simulation = new Simulation(seed, config);
        for (int y = 0; y < config.height(); y++) {
            for (int x = 0; x < config.width(); x++) {
                simulation.setVegetation(new Position(x, y), 0);
            }
        }
        return simulation;
    }
}
