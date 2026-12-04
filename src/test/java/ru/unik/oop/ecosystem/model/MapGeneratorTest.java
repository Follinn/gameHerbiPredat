package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Проверки генератора карты и правил воды.
 */
class MapGeneratorTest {

    private static SimulationConfig config(int width, int height) {
        return SimulationConfig.standard(width, height);
    }

    private static String signature(Simulation simulation) {
        Grid grid = simulation.grid();
        StringBuilder builder = new StringBuilder();
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                Position position = new Position(x, y);
                builder.append(grid.isWater(position) ? 'W' : grid.vegetationAt(position));
            }
            builder.append('|');
        }
        return builder.toString();
    }

    @Test
    void sameSeedGivesSameMap() {
        MapSpec spec = MapSpec.of(MapPreset.ISLANDS).withWater(0.4).withScale(3);
        Simulation first = new Simulation(11, config(24, 16), spec);
        Simulation second = new Simulation(11, config(24, 16), spec);

        assertEquals(signature(first), signature(second));
        assertEquals(first.grid().waterCells(), second.grid().waterCells());
    }

    @Test
    void differentSeedsGiveDifferentMaps() {
        MapSpec spec = MapSpec.of(MapPreset.PATCHES);
        assertNotEquals(signature(new Simulation(1, config(20, 20), spec)),
                signature(new Simulation(2, config(20, 20), spec)));
    }

    @Test
    void waterAppearsForEveryPreset() {
        for (MapPreset preset : MapPreset.values()) {
            Simulation simulation = new Simulation(5, config(20, 16),
                    MapSpec.of(preset).withWater(0.3));
            assertTrue(simulation.grid().waterCells() > 0, "нет воды в пресете " + preset);
        }
    }

    @Test
    void zeroWaterLeavesDryMap() {
        for (MapPreset preset : MapPreset.values()) {
            Simulation simulation = new Simulation(3, config(16, 12),
                    MapSpec.of(preset).withWater(0.0));
            assertEquals(0, simulation.grid().waterCells(), "вода в пресете " + preset);
        }
    }

    @Test
    void waterHasNoGrass() {
        Simulation simulation = new Simulation(8, config(20, 14),
                MapSpec.of(MapPreset.LAKES).withWater(0.4));

        for (int y = 0; y < 14; y++) {
            for (int x = 0; x < 20; x++) {
                Position position = new Position(x, y);
                if (simulation.grid().isWater(position)) {
                    assertEquals(0, simulation.grid().vegetationAt(position));
                }
            }
        }
    }

    @Test
    void densityChangesAmountOfGrass() {
        Simulation sparse = new Simulation(4, config(20, 20),
                MapSpec.meadow().withDensity(0.1));
        Simulation rich = new Simulation(4, config(20, 20),
                MapSpec.meadow().withDensity(0.9));

        assertTrue(totalGrass(rich) > totalGrass(sparse) * 2,
                "густая трава должна быть заметно выше редкой");
    }

    @Test
    void creaturesStayOutOfWater() {
        Simulation simulation = new Simulation(21, config(24, 16),
                MapSpec.of(MapPreset.ISLANDS).withWater(0.45));
        simulation.populateRandom(25, 6);

        for (int i = 0; i < 60; i++) {
            simulation.step();
            for (Creature creature : simulation.creatures()) {
                assertTrue(!simulation.grid().isWater(creature.position()),
                        "существо в воде: " + creature.position());
            }
        }
    }

    @Test
    void presetLookupAcceptsBothLanguages() {
        assertEquals(MapPreset.ISLANDS, MapPreset.byName("islands"));
        assertEquals(MapPreset.ISLANDS, MapPreset.byName("ОСТРОВА"));
        assertEquals(MapPreset.LAKES, MapPreset.byName("озёра"));
        assertThrows(IllegalArgumentException.class, () -> MapPreset.byName("вулкан"));
    }

    @Test
    void specRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new MapSpec(MapPreset.MEADOW, 1.5, 0.1, 3));
        assertThrows(IllegalArgumentException.class,
                () -> new MapSpec(MapPreset.MEADOW, 0.5, -0.1, 3));
        assertThrows(IllegalArgumentException.class,
                () -> new MapSpec(MapPreset.MEADOW, 0.5, 0.1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new MapSpec(null, 0.5, 0.1, 3));
    }

    @Test
    void specCopiesKeepOtherValues() {
        MapSpec base = new MapSpec(MapPreset.PATCHES, 0.4, 0.2, 6);

        assertEquals(new MapSpec(MapPreset.PATCHES, 0.8, 0.2, 6), base.withDensity(0.8));
        assertEquals(new MapSpec(MapPreset.PATCHES, 0.4, 0.5, 6), base.withWater(0.5));
        assertEquals(new MapSpec(MapPreset.PATCHES, 0.4, 0.2, 9), base.withScale(9));
        assertEquals(MapPreset.LAKES, base.withPreset(MapPreset.LAKES).preset());
    }

    private int totalGrass(Simulation simulation) {
        int sum = 0;
        for (int y = 0; y < simulation.config().height(); y++) {
            for (int x = 0; x < simulation.config().width(); x++) {
                sum += simulation.grid().vegetationAt(new Position(x, y));
            }
        }
        return sum;
    }
}
