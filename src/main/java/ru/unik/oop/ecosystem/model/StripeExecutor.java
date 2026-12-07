package ru.unik.oop.ecosystem.model;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Один поток или постоянный пул для обработки горизонтальных полос поля. */
public final class StripeExecutor implements AutoCloseable {
    static final StripeExecutor SERIAL = new StripeExecutor(1);
    private final int threads;
    private final ExecutorService pool;

    /** Создаёт исполнитель для указанного числа потоков. */
    public StripeExecutor(int threads) {
        if (threads < 1 || threads > 64) {
            throw new IllegalArgumentException("Число потоков должно быть от 1 до 64");
        }
        this.threads = threads;
        pool = threads == 1 ? null : Executors.newFixedThreadPool(threads);
    }

    interface Rows {
        void run(int first, int end);
    }

    void forRows(int height, Rows operation) {
        if (pool == null) {
            operation.run(0, height);
            return;
        }
        int count = Math.min(threads, height);
        List<CompletableFuture<Void>> jobs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int first = (int) ((long) i * height / count);
            int end = (int) ((long) (i + 1) * height / count);
            jobs.add(CompletableFuture.runAsync(() -> operation.run(first, end), pool));
        }
        CompletableFuture.allOf(jobs.toArray(CompletableFuture[]::new)).join();
    }

    /** Дожидается завершения задач и освобождает потоки. */
    @Override public void close() {
        if (pool != null) {
            pool.close();
        }
    }
}
