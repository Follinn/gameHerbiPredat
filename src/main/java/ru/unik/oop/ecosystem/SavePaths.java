package ru.unik.oop.ecosystem;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Общая папка сохранений для консоли и графического окна. */
public final class SavePaths {
    public static final Path DIRECTORY = findDirectory();
    public static final Path DEFAULT_FILE = DIRECTORY.resolve("world.eco");

    private SavePaths() {}

    private static Path findDirectory() {
        // В IntelliJ и Maven классы и JAR находятся внутри проекта.
        try {
            var location = SavePaths.class.getProtectionDomain().getCodeSource().getLocation();
            Path folder = Path.of(location.toURI());
            while (folder != null) {
                if (Files.isRegularFile(folder.resolve("pom.xml"))
                        && Files.isDirectory(folder.resolve("src/main/java/ru/unik/oop/ecosystem"))) {
                    return folder;
                }
                folder = folder.getParent();
            }
        } catch (URISyntaxException | IllegalArgumentException ignored) {
            // Загрузчик классов может использовать адрес вне файловой системы.
        }

        // Отдельный GUI JAR можно запускать из любой папки.
        Path project = Path.of(System.getProperty("user.home"), "Документы", "unik", "oop", "task2");
        return Files.isDirectory(project) ? project : Path.of("").toAbsolutePath();
    }

    /** Простое имя файла относится к папке проекта, явный путь задаёт пользователь. */
    public static Path resolve(String name) {
        if (name.isBlank()) {
            return DEFAULT_FILE;
        }
        Path path = Path.of(name);
        return path.getParent() == null ? DIRECTORY.resolve(path) : path;
    }
}
