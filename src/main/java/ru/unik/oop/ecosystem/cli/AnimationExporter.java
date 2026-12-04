package ru.unik.oop.ecosystem.cli;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.MapSpec;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Записывает партию в анимированный GIF: один кадр на поколение.
 *
 * <p>Кадры снимаются по ходу пересчёта (слой решётки и статистика), а затем
 * собираются в изображения с общим масштабом полос численности: иначе
 * полосы «прыгали» бы от кадра к кадру. Внешних библиотек не требуется.</p>
 */
public final class AnimationExporter {

    /**
     * Результат экспорта.
     *
     * @param file    путь к файлу
     * @param frames  число кадров
     * @param width   ширина кадра
     * @param height  высота кадра
     * @param seconds длительность анимации в секундах
     */
    public record Result(Path file, int frames, int width, int height, double seconds) {
    }

    private record Frame(byte[] gridLayer, GenerationStats stats) {
    }

    private AnimationExporter() {
    }

    /**
     * Записывает анимацию новой партии в GIF.
     *
     * @param seed         зерно партии
     * @param config       конфигурация
     * @param herbivores   стартовое число травоядных
     * @param predators    стартовое число хищников
     * @param generations  число поколений (кадров)
     * @param cell         размер клетки в пикселях
     * @param delayCentis  задержка кадра в сотых долях секунды
     * @param file         путь к GIF
     * @return параметры записанного файла
     * @throws IOException при ошибке записи
     */
    public static Result export(long seed, SimulationConfig config, int herbivores,
                                int predators, int generations, int cell, int delayCentis,
                                Path file) throws IOException {
        Simulation simulation = new Simulation(seed, config);
        simulation.populateRandom(herbivores, predators);
        return export(simulation, generations, cell, delayCentis, file);
    }

    /**
     * Записывает анимацию новой партии на сгенерированной карте.
     *
     * @param seed         зерно партии
     * @param config       конфигурация
     * @param spec         параметры карты или {@code null} для ровной карты
     * @param herbivores   стартовое число травоядных
     * @param predators    стартовое число хищников
     * @param generations  число поколений (кадров)
     * @param cell         размер клетки в пикселях
     * @param delayCentis  задержка кадра в сотых долях секунды
     * @param file         путь к GIF
     * @return параметры записанного файла
     * @throws IOException при ошибке записи
     */
    public static Result export(long seed, SimulationConfig config, MapSpec spec, int herbivores,
                                int predators, int generations, int cell, int delayCentis,
                                Path file) throws IOException {
        Simulation simulation = new Simulation(seed, config, spec);
        simulation.populateRandom(herbivores, predators);
        return export(simulation, generations, cell, delayCentis, file);
    }

    /**
     * Записывает в GIF ближайшие поколения существующей симуляции.
     *
     * <p>Симуляция при этом продвигается вперёд на указанное число поколений.</p>
     *
     * @param simulation  симуляция
     * @param generations число поколений (кадров)
     * @param cell        размер клетки в пикселях
     * @param delayCentis задержка кадра в сотых долях секунды
     * @param file        путь к GIF
     * @return параметры записанного файла
     * @throws IOException при ошибке записи
     */
    public static Result export(Simulation simulation, int generations, int cell,
                                int delayCentis, Path file) throws IOException {
        if (generations <= 0) {
            throw new IllegalArgumentException("Число поколений должно быть положительным");
        }
        SimulationConfig config = simulation.config();
        FrameRenderer renderer = new FrameRenderer(config, cell, generations);

        List<Frame> frames = new ArrayList<>(generations);
        int maxHerbivores = 1;
        int maxPredators = 1;
        for (int i = 0; i < generations; i++) {
            GenerationStats stats = simulation.step().stats();
            frames.add(new Frame(renderer.renderGridLayer(simulation), stats));
            maxHerbivores = Math.max(maxHerbivores, stats.herbivores());
            maxPredators = Math.max(maxPredators, stats.predators());
        }

        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(file));
             GifWriter writer = new GifWriter(out, renderer.width(), renderer.height(),
                     FrameRenderer.PALETTE, delayCentis, 0)) {
            for (Frame frame : frames) {
                writer.writeFrame(renderer.compose(frame.gridLayer(), frame.stats(),
                        maxHerbivores, maxPredators));
            }
            return new Result(file, writer.frames(), renderer.width(), renderer.height(),
                    writer.frames() * Math.max(2, delayCentis) / 100.0);
        }
    }
}
