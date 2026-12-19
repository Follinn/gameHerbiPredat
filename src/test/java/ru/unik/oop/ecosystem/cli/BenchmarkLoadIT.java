package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/** Отдельный нагрузочный прогон. Запуск: mvn -Dtest=BenchmarkLoadIT -DargLine=-Xmx4g test */
class BenchmarkLoadIT {
    @Test
    void compareTwoMillionCellsOnOneAndEightThreads() throws IOException {
        var config = SimulationConfig.standard(2000, 1000);
        // compare проверяет события каждого поколения и сравнивает итоговые файлы побайтово.
        String report = Benchmark.compare(config, 42, 3);

        System.out.print(report);
        assertTrue(report.contains("2000×1000"));
        assertTrue(report.contains("1 поток:"));
        assertTrue(report.contains("8 потоков:"));
        assertTrue(report.contains("совпадают"));
    }
}
