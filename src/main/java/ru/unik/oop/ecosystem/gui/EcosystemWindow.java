package ru.unik.oop.ecosystem.gui;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import ru.unik.oop.ecosystem.SavePaths;
import ru.unik.oop.ecosystem.cli.Benchmark;
import ru.unik.oop.ecosystem.model.*;
import static ru.unik.oop.ecosystem.gui.Ui.*;

/** Окно симуляции. Все действия используют ту же модель, что и консоль. */
public final class  EcosystemWindow {
    private final JFrame window = new JFrame("Экосистема на решётке");
    private final Meadow meadow = new Meadow();
    private final JLabel generation = label("0", 29, true);
    private final JLabel rabbits = label("0", 20, true);
    private final JLabel foxes = label("0", 20, true);
    private final JLabel grass = label("0", 20, true);
    private final JLabel births = label("0", 16, true);
    private final JLabel deaths = label("0", 16, true);
    private final JPanel changes = panel(new GridLayout(1, 2, 20, 0));
    private final JLabel size = label("", 15, true);
    private final JLabel seed = label("", 15, true);
    private final JLabel status = label("Подготовка поля…", 13, false);
    private final JComboBox<Integer> threads = new JComboBox<>(new Integer[]{1, 2, 4, 8});
    private final JComboBox<String> speed = new JComboBox<>(new String[]{"0,5×", "1×", "2×", "4×", "8×"});
    private final JButton play = button("▶  Старт", true, this::togglePlay);
    private final List<JComponent> controls = new ArrayList<>();
    private final Timer timer = new Timer(500, event -> advance());
    private StripeExecutor executor;
    private Simulation game;
    private boolean playing;
    private boolean busy;
    private int remaining;
    private Path lastFile;

    /** Запуск из IDE с начальным полем 24 × 16. */
    public static void main(String[] args) {
        open(SimulationConfig.standard(24, 16), 42, 1);
    }

    /** Показывает окно на потоке интерфейса Swing. */
    public static void open(SimulationConfig config, long seed, int threads) {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalArgumentException("Для запуска окна нужен графический сеанс");
        }
        if (threads < 1 || threads > 64) {
            throw new IllegalArgumentException("Число потоков должно быть от 1 до 64");
        }
        SwingUtilities.invokeLater(() -> new EcosystemWindow(config, seed, threads));
    }

    private EcosystemWindow(SimulationConfig config, long initialSeed, int threadCount) {
        executor = new StripeExecutor(threadCount);
        for (JComboBox<?> box : List.of(threads, speed)) {
            box.setBackground(Color.WHITE);
            box.setForeground(INK);
            box.setFont(font(14, false));
            box.setFocusable(true);
        }
        timer.setRepeats(false);
        if (threadCount != 1 && threadCount != 2 && threadCount != 4 && threadCount != 8) {
            threads.addItem(threadCount);
        }
        threads.setSelectedItem(threadCount);
        threads.addActionListener(event -> {
            executor.close();
            executor = new StripeExecutor((Integer) threads.getSelectedItem());
        });
        speed.setSelectedIndex(1);
        controls.add(threads);
        JPanel root = new JPanel(new BorderLayout(22, 18));
        root.setBackground(PAPER);
        root.setBorder(new EmptyBorder(20, 26, 14, 26));
        root.add(header(), BorderLayout.NORTH);
        JPanel content = panel(new BorderLayout(20, 0));
        JPanel field = panel(new BorderLayout(0, 14));
        field.add(meadow);
        field.add(playback(), BorderLayout.SOUTH);
        content.add(field);
        content.add(sidebar(), BorderLayout.EAST);
        root.add(content);
        status.setForeground(MUTED);
        root.add(status, BorderLayout.SOUTH);
        window.setContentPane(root);
        window.setIconImage(Meadow.SPROUT);
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                timer.stop();
                playing = false;
                if (!busy) {
                    executor.close();
                }
            }
        });
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setMinimumSize(new Dimension(Math.min(900, screen.width), Math.min(646, screen.height)));
        window.setSize(Math.min(1180, screen.width), Math.min(774, screen.height));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        meadow.setFocusable(true);
        meadow.requestFocusInWindow();
        create(config, initialSeed);
    }

    private JButton control(String text, boolean primary, Runnable action) {
        JButton button = button(text, primary, action);
        controls.add(button);
        return button;
    }

    private JPanel header() {
        JPanel header = panel(new BorderLayout());
        JLabel title = label("Экосистема", 26, true);
        title.setIcon(icon(Meadow.SPROUT, 40));
        title.setIconTextGap(10);
        header.add(title, BorderLayout.WEST);
        JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(control("Открыть", false, () -> chooseFile(false)));
        actions.add(control("Сохранить", false, () -> chooseFile(true)));
        actions.add(control("+  Новая карта", true, this::newMap));
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel playback() {
        JPanel bar = card(new BorderLayout());
        bar.setBorder(new EmptyBorder(13, 12, 13, 18));
        JPanel actions = panel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        play.setPreferredSize(new Dimension(115, 40));
        actions.add(play);
        actions.add(control("Шаг", false, () -> start(1)));
        actions.add(control("Пройти…", false, this::manySteps));
        bar.add(actions, BorderLayout.WEST);
        JPanel rate = panel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        JLabel label = label("Скорость", 14, false);
        label.setLabelFor(speed);
        rate.add(label);
        speed.setPreferredSize(new Dimension(80, 30));
        rate.add(speed);
        bar.add(rate, BorderLayout.EAST);
        return bar;
    }

    private JPanel sidebar() {
        JPanel sidebar = panel(new BorderLayout(0, 14));
        sidebar.setPreferredSize(new Dimension(298, 550));
        JPanel population = card(new BorderLayout(0, 10));
        JPanel heading = panel(new BorderLayout());
        heading.add(label("Поколение", 20, true));
        generation.setForeground(GREEN);
        heading.add(generation, BorderLayout.EAST);
        population.add(heading, BorderLayout.NORTH);
        JPanel metrics = panel(new GridLayout(4, 1, 0, 2));
        metrics.add(metric("Травоядные", rabbits, Meadow.RABBIT));
        metrics.add(metric("Хищники", foxes, Meadow.FOX));
        metrics.add(metric("Трава", grass, Meadow.GRASS));
        changes.add(row("Родилось", births));
        changes.add(row("Погибло", deaths));
        metrics.add(changes);
        population.add(metrics);
        population.add(control("История поколений", false, this::history), BorderLayout.SOUTH);
        sidebar.add(population);

        JPanel settings = card(new BorderLayout(0, 12));
        JLabel title = label("Параметры", 18, true);
        settings.add(title, BorderLayout.NORTH);
        JPanel values = panel(new GridLayout(3, 1, 0, 7));
        values.add(row("Поле", size));
        values.add(row("Зерно", seed));
        threads.setPreferredSize(new Dimension(75, 29));
        values.add(row("Потоки", threads));
        settings.add(values);
        settings.add(control("Сравнить 1 и 8 потоков", false, this::benchmark), BorderLayout.SOUTH);
        sidebar.add(settings, BorderLayout.SOUTH);
        sidebar.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                boolean compact = sidebar.getHeight() < 535;
                title.setVisible(!compact);
                int gap = compact ? 6 : 15;
                settings.setBorder(new EmptyBorder(gap, 20, gap, 20));
                population.setBorder(new EmptyBorder(gap, 20, gap, 20));
            }
        });
        return sidebar;
    }

    private JPanel metric(String name, JLabel value, BufferedImage image) {
        JPanel line = panel(new BorderLayout(10, 0));
        line.add(new JLabel(icon(image, 32)), BorderLayout.WEST);
        line.add(label(name, 15, false));
        line.add(value, BorderLayout.EAST);
        return line;
    }

    private void newMap() {
        JTextField width = new JTextField(String.valueOf(game.grid().width()), 13);
        JTextField height = new JTextField(String.valueOf(game.grid().height()), 13);
        JTextField nextSeed = new JTextField(String.valueOf(game.seed() + 1), 18);
        JPanel form = panel(new GridLayout(3, 2, 14, 10));
        form.add(label("Ширина", 14, false));
        form.add(width);
        form.add(label("Высота", 14, false));
        form.add(height);
        form.add(label("Зерно", 14, false));
        form.add(nextSeed);
        while (confirm(form, "Новая карта", "Создать")) {
            try {
                int w = Integer.parseInt(width.getText().strip());
                int h = Integer.parseInt(height.getText().strip());
                long newSeed = Long.parseLong(nextSeed.getText().strip());
                create(game.config().withSize(w, h), newSeed);
                return;
            } catch (NumberFormatException ex) {
                error("Введите целые числа для размеров и зерна.");
            } catch (IllegalArgumentException ex) {
                error(ex.getMessage());
            }
        }
    }

    private void manySteps() {
        JSpinner count = new JSpinner(new SpinnerNumberModel(10, 1, Integer.MAX_VALUE, 1));
        if (confirm(row("Число шагов", count), "Пройти несколько поколений", "Начать")) {
            try {
                count.commitEdit();
                start((int) count.getValue());
            } catch (java.text.ParseException ex) {
                error("Число шагов должно быть положительным целым.");
            }
        }
    }

    private void chooseFile(boolean save) {
        JFileChooser chooser = new JFileChooser(SavePaths.DIRECTORY.toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Экосистема (*.eco)", "eco"));
        if (lastFile != null) {
            chooser.setSelectedFile(lastFile.toFile());
        } else if (save || Files.isRegularFile(SavePaths.DEFAULT_FILE)) {
            chooser.setSelectedFile(SavePaths.DEFAULT_FILE.toFile());
        }
        int choice = save ? chooser.showSaveDialog(window) : chooser.showOpenDialog(window);
        if (choice != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path path = chooser.getSelectedFile().toPath();
        if (save && !path.getFileName().toString().toLowerCase().endsWith(".eco")) {
            path = path.resolveSibling(path.getFileName() + ".eco");
        }
        Path file = path;
        if (save) {
            if (Files.exists(file) && !confirm("Заменить " + file.getFileName() + "?", "Сохранение", "Заменить")) {
                return;
            }
            work("Сохранение…", () -> {
                game.save(file);
                return file;
            }, saved -> {
                lastFile = saved;
                status.setText("Поколение " + game.generation() + " сохранено в " + saved);
            });
        } else {
            work("Загрузка…", () -> frame(Simulation.load(file)), loaded -> {
                lastFile = file;
                show(loaded);
                status.setText("Открыт файл " + file);
            });
        }
    }

    private void history() {
        List<GenerationStats> entries = game.history();
        if (entries.isEmpty()) {
            message("История поколений", "Сделайте первый шаг, чтобы увидеть статистику.");
            return;
        }
        Object[][] data = new Object[entries.size()][];
        for (int i = 0; i < entries.size(); i++) {
            GenerationStats s = entries.get(i);
            data[i] = new Object[]{s.generation(), s.herbivores(), s.predators(), s.vegetation(), s.births(), s.deaths()};
        }
        String[] columns = {"Поколение", "Травоядные", "Хищники", "Трава", "Родилось", "Погибло"};
        JTable table = new JTable(data, columns);
        table.setDefaultEditor(Object.class, null);
        table.setRowHeight(26);
        table.setPreferredScrollableViewportSize(new Dimension(650, 310));
        table.scrollRectToVisible(table.getCellRect(data.length - 1, 0, true));
        message("История поколений", new JScrollPane(table));
    }

    private void benchmark() {
        if (!confirm("Поле 2000 × 1000, зерно " + game.seed() + ", 3 шага после прогрева.\n"
                + "Сравнение пройдёт на двух отдельных картах.", "Сравнение потоков", "Запустить")) {
            return;
        }
        work("Сравнение на 2 000 000 клеток…",
                () -> Benchmark.compare(SimulationConfig.standard(2000, 1000), game.seed(), 3), result -> {
            status.setText("Сравнение завершено");
            message("Сравнение потоков", result);
        });
    }

    private void togglePlay() {
        if (playing) {
            stop();
            status.setText(busy ? "Пауза после текущего шага…" : "Пауза");
            updateControls();
        } else {
            start(-1);
        }
    }

    private void start(int count) {
        remaining = count;
        playing = true;
        advance();
    }

    private void stop() {
        playing = false;
        timer.stop();
    }

    private void advance() {
        if (!playing || busy) {
            return;
        }
        work("Расчёт поколения…", () -> {
            GenerationStats stats = game.step(executor).stats();
            return new Frame(game, stats, Meadow.render(game));
        }, result -> {
            show(result);
            if (remaining > 0) {
                remaining--;
            }
            if (!playing || remaining == 0) {
                stop();
                status.setText("Пауза");
            } else {
                int[] delays = {2000, 1000, 500, 250, 125};
                timer.setInitialDelay(remaining > 0 ? 0 : delays[speed.getSelectedIndex()]);
                timer.restart();
                status.setText(remaining > 0 ? "Осталось шагов: " + remaining : "Симуляция запущена");
            }
        });
    }

    private void create(SimulationConfig config, long newSeed) {
        work("Создание поля…", () -> frame(Simulation.initialGame(config, newSeed)), result -> {
            show(result);
            status.setText("Поле готово");
        });
    }

    private record Frame(Simulation game, GenerationStats stats, BufferedImage image) {}

    private Frame frame(Simulation simulation) {
        List<GenerationStats> history = simulation.history();
        GenerationStats stats = history.isEmpty() ? simulation.snapshotStats() : history.getLast();
        return new Frame(simulation, stats, Meadow.render(simulation));
    }

    private void show(Frame frame) {
        game = frame.game();
        meadow.showFrame(frame.image());
        GenerationStats s = frame.stats();
        generation.setText(String.valueOf(s.generation()));
        rabbits.setText(String.valueOf(s.herbivores()));
        foxes.setText(String.valueOf(s.predators()));
        grass.setText(String.valueOf(s.vegetation()));
        // Шестизначные счётчики на больших полях требуют отдельной строки.
        int rows = Math.max(s.births(), s.deaths()) >= 10000 ? 2 : 1;
        GridLayout layout = (GridLayout) changes.getLayout();
        if (layout.getRows() != rows) {
            layout.setRows(rows);
            changes.revalidate();
        }
        births.setText(String.valueOf(s.births()));
        deaths.setText(String.valueOf(s.deaths()));
        seed.setText(String.valueOf(game.seed()));
        size.setText(game.grid().width() + " × " + game.grid().height());
    }

    private void updateControls() {
        for (JComponent control : controls) {
            control.setEnabled(!playing && !busy);
        }
        play.setEnabled(playing || !busy);
        play.setText(playing ? "Ⅱ  Пауза" : "▶  Старт");
    }

    /** Пока задача выполняется, пользователь может запросить паузу, но не второй пересчёт. */
    private <T> void work(String progress, Callable<T> task, Consumer<T> onSuccess) {
        busy = true;
        updateControls();
        status.setText(progress);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return task.call();
            }

            @Override protected void done() {
                busy = false;
                if (!window.isDisplayable()) {
                    executor.close();
                    return;
                }
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    stop();
                } catch (ExecutionException ex) {
                    stop();
                    status.setText("Ошибка операции");
                    error(ex.getCause().getMessage());
                    if (game == null) {
                        window.dispose();
                    }
                }
                updateControls();
            }
        }.execute();
    }

    private boolean confirm(Object content, String title, String action) {
        return JOptionPane.showOptionDialog(window, content, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new Object[]{action, "Отмена"}, action) == 0;
    }

    private void error(String text) {
        JOptionPane.showMessageDialog(window, text, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    private void message(String title, Object content) {
        JOptionPane.showMessageDialog(window, content, title, JOptionPane.PLAIN_MESSAGE);
    }
}
