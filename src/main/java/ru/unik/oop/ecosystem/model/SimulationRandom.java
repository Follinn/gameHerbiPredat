package ru.unik.oop.ecosystem.model;

import java.util.Random;

/** Алгоритм java.util.Random с доступом к текущему 48-битному состоянию. */
final class SimulationRandom extends Random {
    private static final long MULTIPLIER = 0x5DEECE66DL;
    static final long MASK = (1L << 48) - 1;
    private long state;

    SimulationRandom(long seed) {
        super(0);
        state = (seed ^ MULTIPLIER) & MASK;
    }

    @Override protected int next(int bits) {
        state = (state * MULTIPLIER + 11) & MASK;
        return (int) (state >>> (48 - bits));
    }

    long state() {
        return state;
    }

    void restore(long value) {
        state = value;
    }
}
