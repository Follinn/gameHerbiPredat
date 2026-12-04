package ru.unik.oop.ecosystem.cli;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import ru.unik.oop.ecosystem.model.GenerationStats;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/**
 * Записывает партию в анимированный GIF: один кадр на поколение.
 *
 * <p>Кадры снимаются по ходу пересчёта, а затем собираются в файл с общим
 * масштабом полос численности — иначе полосы «прыгали» бы от кадра к кадру.</p>
 */
public final class AnimationExporter {

    /**
     * Итог записи.
     *
     * @param file    путь к файлу
     * @param frames  число кадров
     * @param width   ширина кадра
     * @param height  высота кадра
     * @param seconds длительность в секундах
     */
    public record Result(Path file, int frames, int width, int height, double seconds) {
    }

    private record Frame(byte[] grid, GenerationStats stats) {
    }

    private AnimationExporter() {
    }

    /**
     * Записывает в GIF ближайшие поколения симуляции; симуляция при этом
     * продвигается вперёд.
     *
     * @param simulation  симуляция
     * @param generations число кадров
     * @param cell        размер клетки в пикселях
     * @param delay       задержка кадра в сотых секунды
     * @param file        путь к GIF
     * @return параметры файла
     * @throws IOException при ошибке записи
     */
    public static Result export(Simulation simulation, int generations, int cell, int delay,
                                Path file) throws IOException {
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
                     FrameRenderer.PALETTE, delay)) {
            for (Frame frame : frames) {
                writer.writeFrame(renderer.compose(frame.grid(), frame.stats(),
                        maxHerbivores, maxPredators));
            }
            return new Result(file, writer.frames(), renderer.width(), renderer.height(),
                    writer.frames() * Math.max(2, delay) / 100.0);
        }
    }
}
