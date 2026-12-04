package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Проверки генератора карты и правил воды.
 */
class MapGeneratorTest {

    private static SimulationConfig config(int width, int height) {
        return SimulationConfig.builder(width, height)
                .initialVegetationMax(3)
                .vegetationGrowth(1)
                .build();
    }

    private static String signature(Grid grid) {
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
    void sameSeedProducesSameMap() {
        MapSpec spec = MapSpec.of(MapPreset.ISLANDS).withWaterShare(0.4).withScale(3);
        Simulation first = new Simulation(11L, config(24, 16), spec);
        Simulation second = new Simulation(11L, config(24, 16), spec);

        assertEquals(signature(first.grid()), signature(second.grid()));
        assertEquals(first.grid().waterCells(), second.grid().waterCells());
    }

    @Test
    void differentSeedsProduceDifferentMaps() {
        MapSpec spec = MapSpec.of(MapPreset.PATCHES);
        Simulation first = new Simulation(1L, config(20, 20), spec);
        Simulation second = new Simulation(2L, config(20, 20), spec);

        assertNotEquals(signature(first.grid()), signature(second.grid()));
    }

    @Test
    void waterShareIsRespectedForIslandsAndLakes() {
        int area = 20 * 20;
        for (MapPreset preset : List.of(MapPreset.ISLANDS, MapPreset.LAKES)) {
            MapSpec spec = MapSpec.of(preset).withWaterShare(0.3);
            Simulation simulation = new Simulation(5L, config(20, 20), spec);
            int water = simulation.grid().waterCells();
            assertTrue(Math.abs(water - area * 0.3) <= area * 0.08,
                    preset + ": воды " + water + " из " + area);
        }
    }

    @Test
    void zeroWaterShareLeavesNoWater() {
        for (MapPreset preset : MapPreset.values()) {
            MapSpec spec = MapSpec.of(preset).withWaterShare(0.0);
            Simulation simulation = new Simulation(3L, config(16, 12), spec);
            assertEquals(0, simulation.grid().waterCells(), "пресет " + preset);
        }
    }

    @Test
    void densityControlsVegetationAmount() {
        MapSpec sparse = MapSpec.meadow().withDensity(0.1).withWaterShare(0);
        MapSpec rich = MapSpec.meadow().withDensity(0.9).withWaterShare(0);
        double sparseMean = meanVegetation(new Simulation(4L, config(20, 20), sparse));
        double richMean = meanVegetation(new Simulation(4L, config(20, 20), rich));

        assertTrue(richMean > sparseMean * 2,
                "плотная трава " + richMean + " должна быть заметно выше " + sparseMean);
    }

    @Test
    void waterCellsHaveNoVegetation() {
        Simulation simulation = new Simulation(8L, config(20, 14),
                MapSpec.of(MapPreset.LAKES).withWaterShare(0.3));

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
    void cannotPlaceCreatureIntoWater() {
        Simulation simulation = new Simulation(9L, config(20, 14),
                MapSpec.of(MapPreset.LAKES).withWaterShare(0.5));
        Position water = firstWater(simulation);

        assertThrows(InvalidMoveException.class,
                () -> simulation.placeHerbivore(water, 20, 0));
    }

    @Test
    void cannotMoveIntoWater() {
        Simulation simulation = new Simulation(9L, config(20, 14),
                MapSpec.of(MapPreset.LAKES).withWaterShare(0.5));
        Position water = firstWater(simulation);
        Position land = firstLandNear(simulation, water);
        int id = simulation.placeHerbivore(land, 40, 0);

        assertThrows(InvalidMoveException.class, () -> simulation.moveCreature(
                id, water.x() - land.x(), water.y() - land.y()));
        assertEquals(land, simulation.creature(id).orElseThrow().position());
    }

    @Test
    void cannotSetVegetationOnWater() {
        Simulation simulation = new Simulation(9L, config(20, 14),
                MapSpec.of(MapPreset.LAKES).withWaterShare(0.5));
        Position water = firstWater(simulation);

        assertThrows(IllegalArgumentException.class,
                () -> simulation.setVegetation(water, 5));
    }

    @Test
    void creaturesNeverEnterWaterDuringManyGenerations() {
        Simulation simulation = new Simulation(21L, config(24, 16),
                MapSpec.of(MapPreset.ISLANDS).withWaterShare(0.45));
        simulation.populateRandom(25, 6);

        for (int i = 0; i < 60; i++) {
            simulation.step();
            for (Creature creature : simulation.creatures()) {
                assertTrue(!simulation.grid().isWater(creature.position()),
                        "существо " + creature.id() + " оказалось в воде " + creature.position());
            }
        }
    }

    @Test
    void populationSpreadsOnlyOverLand() {
        Simulation simulation = new Simulation(31L, config(30, 20),
                MapSpec.of(MapPreset.LAKES).withWaterShare(0.5));
        simulation.populateRandom(40, 10);

        assertEquals(40 + 10, simulation.creatures().size());
        for (Creature creature : simulation.creatures()) {
            assertTrue(simulation.grid().isPassable(creature.position()));
        }
    }

    @Test
    void mapSpecIsExposedAndNullByDefault() {
        MapSpec spec = MapSpec.of(MapPreset.RIVER);
        Simulation generated = new Simulation(1L, config(10, 10), spec);
        Simulation plain = new Simulation(1L, config(10, 10));

        assertEquals(spec, generated.mapSpec());
        assertNull(plain.mapSpec());
    }

    @Test
    void mapSpecRejectsInvalidParameters() {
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
    void presetLookupAcceptsEnglishAndRussianNames() {
        assertEquals(MapPreset.ISLANDS, MapPreset.byName("islands"));
        assertEquals(MapPreset.ISLANDS, MapPreset.byName("ISLANDS"));
        assertEquals(MapPreset.ISLANDS, MapPreset.byName("острова"));
        assertEquals(MapPreset.LAKES, MapPreset.byName("озёра"));
        assertThrows(IllegalArgumentException.class, () -> MapPreset.byName("вулкан"));
    }

    @Test
    void specCopiesKeepOtherParameters() {
        MapSpec base = new MapSpec(MapPreset.PATCHES, 0.4, 0.2, 6);

        assertEquals(new MapSpec(MapPreset.PATCHES, 0.8, 0.2, 6), base.withDensity(0.8));
        assertEquals(new MapSpec(MapPreset.PATCHES, 0.4, 0.5, 6), base.withWaterShare(0.5));
        assertEquals(new MapSpec(MapPreset.PATCHES, 0.4, 0.2, 9), base.withScale(9));
        assertEquals(MapPreset.LAKES, base.withPreset(MapPreset.LAKES).preset());
        assertEquals(0.4, base.withPreset(MapPreset.LAKES).density(), 1e-9);
    }

    private double meanVegetation(Simulation simulation) {
        long sum = 0;
        int count = 0;
        for (int y = 0; y < simulation.config().height(); y++) {
            for (int x = 0; x < simulation.config().width(); x++) {
                Position position = new Position(x, y);
                if (!simulation.grid().isWater(position)) {
                    sum += simulation.grid().vegetationAt(position);
                    count++;
                }
            }
        }
        return count == 0 ? 0 : (double) sum / count;
    }

    private Position firstWater(Simulation simulation) {
        List<Position> water = new ArrayList<>();
        for (int y = 0; y < simulation.config().height(); y++) {
            for (int x = 0; x < simulation.config().width(); x++) {
                Position position = new Position(x, y);
                if (simulation.grid().isWater(position)) {
                    water.add(position);
                }
            }
        }
        assertTrue(!water.isEmpty(), "в карте должна быть вода");
        for (Position position : water) {
            for (Position neighbor : simulation.grid().neighbors(position)) {
                if (simulation.grid().isPassable(neighbor)) {
                    return position;
                }
            }
        }
        return water.get(0);
    }

    private Position firstLandNear(Simulation simulation, Position water) {
        for (Position candidate : simulation.grid().neighbors(water)) {
            if (simulation.grid().isPassable(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("рядом с водой нет суши");
    }
}
