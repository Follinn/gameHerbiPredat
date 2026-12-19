package ru.unik.oop.ecosystem.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import org.junit.jupiter.api.Test;

class StripeExecutorTest {
    @Test
    void unevenStripesCoverEachRowOnce() {
        checkRows(17, 8);
    }

    @Test
    void fewerRowsThanThreadsProduceNoEmptyStripes() {
        checkRows(3, 8);
    }

    @Test
    void singleThreadProcessesTheEntireField() {
        checkRows(17, 1);
    }

    private void checkRows(int height, int threads) {
        // Потоки увеличивают счётчики независимо. Так заметны и пропуски, и повторы.
        AtomicIntegerArray visits = new AtomicIntegerArray(height);
        AtomicInteger stripes = new AtomicInteger();
        try (var executor = new StripeExecutor(threads)) {
            executor.forRows(height, (first, end) -> {
                assertTrue(first >= 0 && first < end && end <= height);
                stripes.incrementAndGet();
                for (int row = first; row < end; row++) {
                    visits.incrementAndGet(row);
                }
            });
            assertEquals(Math.min(height, threads), stripes.get());
            for (int row = 0; row < height; row++) {
                assertEquals(1, visits.get(row), "Строка " + row);
            }
        }
    }

    @Test
    void rejectsUnsupportedThreadCounts() {
        assertThrows(IllegalArgumentException.class, () -> new StripeExecutor(0));
        assertThrows(IllegalArgumentException.class, () -> new StripeExecutor(65));
    }
}
