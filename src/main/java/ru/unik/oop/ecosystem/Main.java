package ru.unik.oop.ecosystem;

import ru.unik.oop.ecosystem.cli.ConsoleApp;
import ru.unik.oop.ecosystem.model.SimulationConfig;

/** Запуск симуляции из терминала. */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        int width = 24;
        int height = 16;
        long seed = 42;
        int generations = 0;
        boolean color = System.console() != null && System.getenv("NO_COLOR") == null;
        try {
            for (int i = 0; i < args.length; i++) {
                String option = args[i];
                if (option.equals("--no-color")) {
                    color = false;
                    continue;
                }
                if (i + 1 == args.length) {
                    throw new IllegalArgumentException("Для " + option + " нужно значение");
                }
                String value = args[++i];
                switch (option) {
                    case "--width" -> width = Integer.parseInt(value);
                    case "--height" -> height = Integer.parseInt(value);
                    case "--seed" -> seed = Long.parseLong(value);
                    case "--generations" -> {
                        generations = Integer.parseInt(value);
                        if (generations <= 0) {
                            throw new IllegalArgumentException("Укажите положительное число поколений");
                        }
                    }
                    default -> throw new IllegalArgumentException("Неизвестный параметр " + option);
                }
            }
            ConsoleApp app = new ConsoleApp(SimulationConfig.standard(width, height), seed,
                    System.in, System.out, color);
            if (generations > 0) {
                app.advance(generations);
            } else {
                app.run();
            }
        } catch (IllegalArgumentException ex) {
            System.err.println("Ошибка: " + ex.getMessage());
            System.exit(1);
        }
    }
}
