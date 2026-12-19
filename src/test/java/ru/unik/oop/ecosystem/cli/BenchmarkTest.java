package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.SimulationConfig;

class BenchmarkTest {
    private final SimulationConfig config = SimulationConfig.standard(23, 17);

    @Test
    void comparesBothRunOrdersOnAnUnevenField() throws IOException {
        String report = Benchmark.compare(config, -7, 2);

        assertTrue(report.contains("23×17, зерно -7"));
        assertTrue(report.contains("шагов после прогрева: 2"));
        assertTrue(report.contains("совпадают"));
        assertFalse(report.contains("NaN"));
        assertFalse(report.contains("Infinity"));
    }

    @Test
    void rejectsEmptyMeasurements() {
        assertThrows(IllegalArgumentException.class, () -> Benchmark.compare(config, 42, 0));
        assertThrows(IllegalArgumentException.class, () -> Benchmark.compare(config, 42, -1));
    }
}
