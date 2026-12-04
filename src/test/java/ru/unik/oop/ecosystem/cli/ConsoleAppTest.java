package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.MapPreset;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Проверки консольных команд, меняющих карту.
 */
class ConsoleAppTest {

    private static final Pattern PLACED = Pattern.compile(
            "Размещено: травоядных (\\d+), хищников (\\d+)");

    private static String run(String commands, SimulationConfig config, int herbivores,
                              int predators, MapSpec mapSpec) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new ConsoleApp(config, 1, herbivores, predators, mapSpec,
                new ByteArrayInputStream(commands.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(out, true, StandardCharsets.UTF_8), false).run();
        return out.toString(StandardCharsets.UTF_8);
    }

    private static int[] placed(String output) {
        Matcher matcher = PLACED.matcher(output);
        assertTrue(matcher.find(), "в выводе нет строки о размещении:\n" + output);
        return new int[]{Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))};
    }

    @Test
    void mapsizeShrinksPopulationProportionally() {
        SimulationConfig config = SimulationConfig.standard(24, 16);
        String output = run("mapsize 5 5\nquit\n", config, 48, 12, MapSpec.meadow());

        int[] counts = placed(output);
        // 48/384 = 12.5% и 12/384 = 3.1% от 25 клеток
        assertEquals(3, counts[0]);
        assertEquals(1, counts[1]);
        assertTrue(counts[0] + counts[1] <= 25);
    }

    @Test
    void mapsizeGrowsPopulationProportionally() {
        SimulationConfig config = SimulationConfig.standard(10, 10);
        String output = run("mapsize 40 40\nquit\n", config, 13, 4, MapSpec.meadow());

        int[] counts = placed(output);
        // плотности 13% и 4% от 1600 клеток
        assertEquals(208, counts[0]);
        assertEquals(64, counts[1]);
    }

    @Test
    void populationFitsLandCellsOnWaterMap() {
        SimulationConfig config = SimulationConfig.standard(20, 20);
        String output = run("mapsize 10 10\nquit\n", config, 200, 40,
                MapSpec.of(MapPreset.LAKES).withWater(0.5));

        int[] counts = placed(output);
        assertTrue(counts[0] + counts[1] <= 50,
                "существ больше, чем клеток суши: " + counts[0] + "+" + counts[1]);
        assertTrue(counts[1] > 0, "хищники должны остаться");
    }

    @Test
    void mapsizeWithoutArgumentsReportsCurrentSize() {
        String output = run("mapsize\nquit\n",
                SimulationConfig.standard(12, 7), 5, 2, MapSpec.meadow());

        assertTrue(output.contains("12×7"), "нет текущего размера:\n" + output);
    }

    @Test
    void invalidMapsizeKeepsState() {
        String output = run("mapsize 5\nmapsize 0 5\nquit\n",
                SimulationConfig.standard(12, 7), 5, 2, MapSpec.meadow());

        assertTrue(output.contains("Формат: mapsize высота ширина"));
        assertTrue(output.contains("Размеры решётки должны быть положительными"));
        assertEquals(0, output.split("Новый размер решётки", -1).length - 1,
                "размер не должен меняться при ошибке");
    }

    @Test
    void newmapAlsoKeepsDensity() {
        String output = run("newmap islands 0.7 0.3 4\nquit\n",
                SimulationConfig.standard(20, 20), 40, 10, MapSpec.meadow());

        int[] counts = placed(output);
        assertTrue(counts[0] > 0 && counts[1] > 0);
        assertTrue(output.contains("islands"));
    }
}
